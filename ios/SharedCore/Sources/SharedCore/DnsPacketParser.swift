import Foundation

public struct ParsedDnsQuery: Equatable, Sendable {
    public let srcIPv4: [UInt8]
    public let dstIPv4: [UInt8]
    public let srcPort: UInt16
    public let dstPort: UInt16
    public let transactionId: UInt16
    public let flags: UInt16
    public let domain: String
    public let qtype: UInt16
    public let qclass: UInt16
    public let questionSection: Data
    public let rawDnsPayload: Data

    public var qtypeLabel: String {
        switch qtype {
        case 1: return "A"
        case 28: return "AAAA"
        case 65: return "HTTPS"
        case 5: return "CNAME"
        default: return "TYPE\(qtype)"
        }
    }
}

/// 纯 Swift RFC 1035 IPv4/UDP/DNS 报文解析与极速拦截响应合成器。
/// 命中的广告域名直接合成 0.0.0.0 / :: / NXDOMAIN 响应回注系统，耗时 < 1ms，避免目标 App 等待超时。
public enum DnsPacketParser {

    public static func parseIPv4UdpDnsQuery(packet: Data) -> ParsedDnsQuery? {
        guard packet.count >= 28 else { return nil }
        let bytes = [UInt8](packet)

        // 1. IPv4 Header
        let version = bytes[0] >> 4
        guard version == 4 else { return nil }
        let ihl = Int(bytes[0] & 0x0F) * 4
        guard ihl >= 20, bytes.count >= ihl + 8 + 12 else { return nil }
        let proto = bytes[9]
        guard proto == 17 else { return nil } // UDP

        let srcIP = Array(bytes[12..<16])
        let dstIP = Array(bytes[16..<20])

        // 2. UDP Header
        let srcPort = readUInt16(bytes, at: ihl)
        let dstPort = readUInt16(bytes, at: ihl + 2)
        guard dstPort == 53 else { return nil }

        let udpLength = Int(readUInt16(bytes, at: ihl + 4))
        let dnsStart = ihl + 8
        let dnsEnd = min(bytes.count, ihl + udpLength)
        guard dnsEnd - dnsStart >= 12 else { return nil }

        let dnsBytes = Array(bytes[dnsStart..<dnsEnd])

        // 3. DNS Header
        let txId = readUInt16(dnsBytes, at: 0)
        let flags = readUInt16(dnsBytes, at: 2)
        let isQuery = (flags & 0x8000) == 0
        let qdCount = readUInt16(dnsBytes, at: 4)
        guard isQuery, qdCount >= 1 else { return nil }

        // 4. Parse QNAME
        var offset = 12
        var labels: [String] = []
        while offset < dnsBytes.count {
            let labelLen = Int(dnsBytes[offset])
            offset += 1
            if labelLen == 0 {
                break
            }
            // 不处理压缩指针出现在标准请求首位
            guard (labelLen & 0xC0) == 0, offset + labelLen <= dnsBytes.count else {
                return nil
            }
            let labelSlice = dnsBytes[offset..<(offset + labelLen)]
            guard let labelStr = String(bytes: labelSlice, encoding: .utf8) else {
                return nil
            }
            labels.append(labelStr)
            offset += labelLen
        }

        guard !labels.isEmpty, offset + 4 <= dnsBytes.count else { return nil }
        let qtype = readUInt16(dnsBytes, at: offset)
        let qclass = readUInt16(dnsBytes, at: offset + 2)
        let questionEnd = offset + 4

        let domain = labels.joined(separator: ".").lowercased()
        let questionSection = Data(dnsBytes[12..<questionEnd])
        let rawDnsPayload = Data(dnsBytes)

        return ParsedDnsQuery(
            srcIPv4: srcIP,
            dstIPv4: dstIP,
            srcPort: srcPort,
            dstPort: dstPort,
            transactionId: txId,
            flags: flags,
            domain: domain,
            qtype: qtype,
            qclass: qclass,
            questionSection: questionSection,
            rawDnsPayload: rawDnsPayload
        )
    }

    /// 构造被拦截域名的完整 IPv4 + UDP + DNS 响应包：
    /// - A 记录返回 0.0.0.0（TTL 60s）
    /// - AAAA 记录返回 ::（TTL 60s）
    /// - 其他记录（如 HTTPS/SVCB）直接返回 NXDOMAIN，避免客户端二次回退重试
    public static func buildBlockedIPv4UdpResponse(for query: ParsedDnsQuery) -> Data {
        let dnsPayload = buildBlockedDnsPayload(for: query)
        return wrapIPv4Udp(
            srcIP: query.dstIPv4,
            dstIP: query.srcIPv4,
            srcPort: query.dstPort,
            dstPort: query.srcPort,
            udpPayload: dnsPayload
        )
    }

    public static func wrapUpstreamDnsResponse(
        dnsResponsePayload: Data,
        matching query: ParsedDnsQuery
    ) -> Data {
        wrapIPv4Udp(
            srcIP: query.dstIPv4,
            dstIP: query.srcIPv4,
            srcPort: query.dstPort,
            dstPort: query.srcPort,
            udpPayload: dnsResponsePayload
        )
    }

    public static func buildBlockedDnsPayload(for query: ParsedDnsQuery) -> Data {
        var out = Data()
        let rdBit = query.flags & 0x0100
        let returnsZeroAddress = (query.qtype == 1 || query.qtype == 28)

        // DNS Header (12 bytes)
        appendUInt16(&out, query.transactionId)
        let responseFlags: UInt16 = returnsZeroAddress
            ? (0x8080 | rdBit)         // QR=1, RA=1, NOERROR
            : (0x8083 | rdBit)         // QR=1, RA=1, NXDOMAIN
        appendUInt16(&out, responseFlags)
        appendUInt16(&out, 1) // QDCOUNT = 1
        appendUInt16(&out, returnsZeroAddress ? 1 : 0) // ANCOUNT
        appendUInt16(&out, 0) // NSCOUNT
        appendUInt16(&out, 0) // ARCOUNT

        // Question Section
        out.append(query.questionSection)

        // Answer Section for A / AAAA
        if query.qtype == 1 {
            appendUInt16(&out, 0xC00C) // Pointer to QNAME at offset 12
            appendUInt16(&out, 1)      // TYPE A
            appendUInt16(&out, 1)      // CLASS IN
            appendUInt32(&out, 60)     // TTL = 60s
            appendUInt16(&out, 4)      // RDLENGTH = 4
            out.append(contentsOf: [0, 0, 0, 0]) // 0.0.0.0
        } else if query.qtype == 28 {
            appendUInt16(&out, 0xC00C)
            appendUInt16(&out, 28)     // TYPE AAAA
            appendUInt16(&out, 1)      // CLASS IN
            appendUInt32(&out, 60)     // TTL = 60s
            appendUInt16(&out, 16)     // RDLENGTH = 16
            out.append(contentsOf: [UInt8](repeating: 0, count: 16)) // ::
        }
        return out
    }

    private static func wrapIPv4Udp(
        srcIP: [UInt8],
        dstIP: [UInt8],
        srcPort: UInt16,
        dstPort: UInt16,
        udpPayload: Data
    ) -> Data {
        let ipHeaderLen = 20
        let udpLen = 8 + udpPayload.count
        let totalLen = ipHeaderLen + udpLen

        var ipHeader = [UInt8](repeating: 0, count: ipHeaderLen)
        ipHeader[0] = 0x45 // IPv4, IHL = 5 (20 bytes)
        ipHeader[1] = 0x00
        ipHeader[2] = UInt8((totalLen >> 8) & 0xFF)
        ipHeader[3] = UInt8(totalLen & 0xFF)
        ipHeader[4] = 0x00
        ipHeader[5] = 0x00
        ipHeader[6] = 0x40 // Don't Fragment
        ipHeader[7] = 0x00
        ipHeader[8] = 64   // TTL
        ipHeader[9] = 17   // Protocol UDP
        // bytes 10..11 checksum computed below
        for i in 0..<4 {
            ipHeader[12 + i] = srcIP[i]
            ipHeader[16 + i] = dstIP[i]
        }

        let checksum = ipv4HeaderChecksum(ipHeader)
        ipHeader[10] = UInt8((checksum >> 8) & 0xFF)
        ipHeader[11] = UInt8(checksum & 0xFF)

        var packet = Data(ipHeader)
        appendUInt16(&packet, srcPort)
        appendUInt16(&packet, dstPort)
        appendUInt16(&packet, UInt16(udpLen))
        appendUInt16(&packet, 0) // UDP checksum optional (0) in IPv4
        packet.append(udpPayload)
        return packet
    }

    private static func ipv4HeaderChecksum(_ header: [UInt8]) -> UInt16 {
        var sum: UInt32 = 0
        var i = 0
        while i + 1 < header.count {
            let word = (UInt32(header[i]) << 8) | UInt32(header[i + 1])
            sum += word
            i += 2
        }
        while (sum >> 16) != 0 {
            sum = (sum & 0xFFFF) + (sum >> 16)
        }
        return ~UInt16(sum & 0xFFFF)
    }

    private static func readUInt16(_ bytes: [UInt8], at index: Int) -> UInt16 {
        (UInt16(bytes[index]) << 8) | UInt16(bytes[index + 1])
    }

    private static func appendUInt16(_ data: inout Data, _ value: UInt16) {
        data.append(UInt8((value >> 8) & 0xFF))
        data.append(UInt8(value & 0xFF))
    }

    private static func appendUInt32(_ data: inout Data, _ value: UInt32) {
        data.append(UInt8((value >> 24) & 0xFF))
        data.append(UInt8((value >> 16) & 0xFF))
        data.append(UInt8((value >> 8) & 0xFF))
        data.append(UInt8(value & 0xFF))
    }
}
