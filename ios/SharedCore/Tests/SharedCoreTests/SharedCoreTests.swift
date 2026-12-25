import XCTest
@testable import SharedCore

final class SharedCoreTests: XCTestCase {

    func testSuffixAndExactMatchingWithBoundarySafety() {
        let sub = DnsRuleSubscription(
            id: "test-sub",
            name: "Test",
            rules: [
                DnsDomainRule(domain: "ads.example.com", match: .suffix),
                DnsDomainRule(domain: "splash.only.net", match: .exact)
            ]
        )

        let compiled = CompactSuffixMatcher.compileIndexData(
            subscriptions: [sub],
            whitelistedDomains: ["safe.ads.example.com"]
        )
        let matcher = CompactSuffixMatcher()
        matcher.load(compiledData: compiled)

        // 后缀匹配命中根域名与子域名
        XCTAssertTrue(matcher.evaluate(domain: "ads.example.com").blocked)
        XCTAssertTrue(matcher.evaluate(domain: "cdn.v2.ads.example.com").blocked)

        // 点边界安全：不应误拦截前缀拼接的无关域名
        XCTAssertFalse(matcher.evaluate(domain: "myads.example.com").blocked)

        // 精确匹配仅命中完全一致域名
        XCTAssertTrue(matcher.evaluate(domain: "splash.only.net").blocked)
        XCTAssertFalse(matcher.evaluate(domain: "sub.splash.only.net").blocked)

        // 白名单最高优先级
        XCTAssertFalse(matcher.evaluate(domain: "safe.ads.example.com").blocked)
        XCTAssertFalse(matcher.evaluate(domain: "img.safe.ads.example.com").blocked)
    }

    func testParseAndSynthesizeBlockedDnsPacket() {
        let queryPacket = buildSampleIPv4UdpDnsQuery(domain: "cdn.ads.example.com", qtype: 1)
        let parsed = DnsPacketParser.parseIPv4UdpDnsQuery(packet: queryPacket)

        XCTAssertNotNil(parsed)
        XCTAssertEqual(parsed?.domain, "cdn.ads.example.com")
        XCTAssertEqual(parsed?.qtype, 1)
        XCTAssertEqual(parsed?.dstPort, 53)

        let response = DnsPacketParser.buildBlockedIPv4UdpResponse(for: parsed!)
        XCTAssertGreaterThan(response.count, queryPacket.count)

        // 响应包应交换源/目标 IPv4 与端口，且 DNS QR=1
        let bytes = [UInt8](response)
        XCTAssertEqual(Array(bytes[12..<16]), [198, 18, 0, 53])
        XCTAssertEqual(Array(bytes[16..<20]), [198, 18, 0, 1])
        let dnsFlags = (UInt16(bytes[30]) << 8) | UInt16(bytes[31])
        XCTAssertEqual(dnsFlags & 0x8000, 0x8000)
    }

    private func buildSampleIPv4UdpDnsQuery(domain: String, qtype: UInt16) -> Data {
        var dns = Data([
            0x12, 0x34, // TxID
            0x01, 0x00, // Standard query, RD=1
            0x00, 0x01, // QDCOUNT=1
            0x00, 0x00, 0x00, 0x00, 0x00, 0x00
        ])
        for label in domain.split(separator: ".") {
            let utf8 = Array(label.utf8)
            dns.append(UInt8(utf8.count))
            dns.append(contentsOf: utf8)
        }
        dns.append(0x00)
        dns.append(UInt8((qtype >> 8) & 0xFF))
        dns.append(UInt8(qtype & 0xFF))
        dns.append(contentsOf: [0x00, 0x01]) // IN

        let udpLen = 8 + dns.count
        let totalLen = 20 + udpLen
        var ip: [UInt8] = [
            0x45, 0x00,
            UInt8((totalLen >> 8) & 0xFF), UInt8(totalLen & 0xFF),
            0x00, 0x00, 0x40, 0x00, 64, 17, 0x00, 0x00,
            198, 18, 0, 1,
            198, 18, 0, 53
        ]
        var packet = Data(ip)
        packet.append(contentsOf: [0xC0, 0x01, 0x00, 53])
        packet.append(UInt8((udpLen >> 8) & 0xFF))
        packet.append(UInt8(udpLen & 0xFF))
        packet.append(contentsOf: [0x00, 0x00])
        packet.append(dns)
        return packet
    }
}
