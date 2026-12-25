import Foundation
import Network
import NetworkExtension
import SharedCore

/// Silkworm iOS 轻量本地 DNS 过滤隧道：
/// - 仅将系统 DNS 指向虚拟地址 `198.18.0.53` 并只路由该单 IP，所有普通业务 TCP/UDP/HTTPS 流量完全直连不经过隧道；
/// - 命中广告/追踪域名的查询在内存中 < 1ms 合成 0.0.0.0 / :: / NXDOMAIN 响应；
/// - 未命中域名通过 UDP 转发至上游 DNS（默认 223.5.5.5），支持主 App 修改规则后热重载。
final class PacketTunnelProvider: NEPacketTunnelProvider {

    private let store = AppGroupStore()
    private let matcher = CompactSuffixMatcher()
    private let workQueue = DispatchQueue(label: "com.silkworm.ios.dns.worker", qos: .userInitiated)
    private let logQueue = DispatchQueue(label: "com.silkworm.ios.dns.logger", qos: .utility)

    private var upstreamHost: Network.NWEndpoint.Host = Network.NWEndpoint.Host("223.5.5.5")
    private var isRunning = false

    override func startTunnel(
        options: [String: NSObject]?,
        completionHandler: @escaping (Error?) -> Void
    ) {
        reloadRulesAndSettings()
        registerDarwinReloadObserver()

        let settings = NEPacketTunnelNetworkSettings(
            tunnelRemoteAddress: SilkwormConstants.virtualDnsIPv4
        )
        settings.mtu = 1500

        // 仅接管发往虚拟 DNS 地址 198.18.0.53 的流量，确保普通上网零损耗
        let ipv4 = NEIPv4Settings(
            addresses: [SilkwormConstants.virtualTunnelClientIPv4],
            subnetMasks: ["255.255.255.0"]
        )
        ipv4.includedRoutes = [
            NEIPv4Route(
                destinationAddress: SilkwormConstants.virtualDnsIPv4,
                subnetMask: "255.255.255.255"
            )
        ]
        settings.ipv4Settings = ipv4

        let dns = NEDNSSettings(servers: [SilkwormConstants.virtualDnsIPv4])
        dns.matchDomains = [""]
        settings.dnsSettings = dns

        setTunnelNetworkSettings(settings) { [weak self] error in
            guard let self else {
                completionHandler(error)
                return
            }
            if let error {
                completionHandler(error)
                return
            }
            self.isRunning = true
            completionHandler(nil)
            self.readPacketsLoop()
        }
    }

    override func stopTunnel(
        with reason: NEProviderStopReason,
        completionHandler: @escaping () -> Void
    ) {
        isRunning = false
        unregisterDarwinReloadObserver()
        completionHandler()
    }

    private func reloadRulesAndSettings() {
        let current = store.loadSettings()
        let hostStr = current.upstreamDns.trimmingCharacters(in: .whitespacesAndNewlines)
        upstreamHost = Network.NWEndpoint.Host(hostStr.isEmpty ? "223.5.5.5" : hostStr)

        if FileManager.default.fileExists(atPath: store.compiledIndexURL.path) {
            try? matcher.load(fromFileURL: store.compiledIndexURL)
        } else {
            let compiled = CompactSuffixMatcher.compileIndexData(
                subscriptions: current.subscriptions,
                whitelistedDomains: current.whitelistedDomains
            )
            matcher.load(compiledData: compiled)
        }
    }

    private func readPacketsLoop() {
        packetFlow.readPackets { [weak self] packets, protocols in
            guard let self, self.isRunning else { return }

            for (index, packet) in packets.enumerated() {
                let proto = index < protocols.count ? protocols[index].int32Value : AF_INET
                guard proto == AF_INET else { continue }
                self.handleIPv4Packet(packet)
            }

            if self.isRunning {
                self.readPacketsLoop()
            }
        }
    }

    private func handleIPv4Packet(_ packet: Data) {
        guard let query = DnsPacketParser.parseIPv4UdpDnsQuery(packet: packet) else { return }

        let decision = matcher.evaluate(domain: query.domain)
        if decision.blocked {
            let blockedResponse = DnsPacketParser.buildBlockedIPv4UdpResponse(for: query)
            packetFlow.writePackets([blockedResponse], withProtocols: [NSNumber(value: AF_INET)])

            let matchedRule = decision.matchedRule ?? query.domain
            logQueue.async { [store] in
                store.appendBlockedLog(
                    DnsBlockRecord(
                        domain: query.domain,
                        matchedRule: matchedRule,
                        queryType: query.qtypeLabel
                    )
                )
            }
            return
        }

        forwardToUpstream(query: query)
    }

    private func forwardToUpstream(query: ParsedDnsQuery) {
        let endpoint = Network.NWEndpoint.hostPort(host: upstreamHost, port: 53)
        let connection = Network.NWConnection(to: endpoint, using: .udp)
        var completed = false

        let finish: () -> Void = {
            guard !completed else { return }
            completed = true
            connection.cancel()
        }

        // 防止上游超时堆积连接导致 Extension 内存增长
        workQueue.asyncAfter(deadline: .now() + 4.0) {
            finish()
        }

        connection.stateUpdateHandler = { [weak self] (state: Network.NWConnection.State) in
            guard let self else {
                finish()
                return
            }
            switch state {
            case .ready:
                connection.send(
                    content: query.rawDnsPayload,
                    completion: .contentProcessed { sendErr in
                        if sendErr != nil {
                            finish()
                            return
                        }
                        connection.receiveMessage { data, _, _, _ in
                            if let data, !data.isEmpty, self.isRunning {
                                let wrapped = DnsPacketParser.wrapUpstreamDnsResponse(
                                    dnsResponsePayload: data,
                                    matching: query
                                )
                                self.packetFlow.writePackets(
                                    [wrapped],
                                    withProtocols: [NSNumber(value: AF_INET)]
                                )
                            }
                            finish()
                        }
                    }
                )
            case .failed, .cancelled:
                finish()
            default:
                break
            }
        }

        connection.start(queue: workQueue)
    }

    private func registerDarwinReloadObserver() {
        let center = CFNotificationCenterGetDarwinNotifyCenter()
        let observer = Unmanaged.passUnretained(self).toOpaque()
        let name = CFNotificationName(SilkwormConstants.rulesUpdatedDarwinNotification as CFString)

        CFNotificationCenterAddObserver(
            center,
            observer,
            { _, observer, _, _, _ in
                guard let observer else { return }
                let provider = Unmanaged<PacketTunnelProvider>.fromOpaque(observer).takeUnretainedValue()
                provider.workQueue.async {
                    provider.reloadRulesAndSettings()
                }
            },
            name.rawValue,
            nil,
            .deliverImmediately
        )
    }

    private func unregisterDarwinReloadObserver() {
        let center = CFNotificationCenterGetDarwinNotifyCenter()
        let observer = Unmanaged.passUnretained(self).toOpaque()
        CFNotificationCenterRemoveEveryObserver(center, observer)
    }
}
