import Foundation
import NetworkExtension
import SharedCore
import UIKit

@MainActor
final class TunnelManager: ObservableObject {

    @Published private(set) var vpnStatus: NEVPNStatus = .disconnected
    @Published private(set) var settings: DnsSharedSettings
    @Published private(set) var logs: [DnsBlockRecord]
    @Published var bannerMessage: String?
    @Published var isImporting: Bool = false

    private let store = AppGroupStore()
    private var manager: NETunnelProviderManager?
    private var statusObserver: NSObjectProtocol?

    var isConnected: Bool { vpnStatus == .connected }
    var isBusy: Bool { vpnStatus == .connecting || vpnStatus == .disconnecting || vpnStatus == .reasserting }

    init() {
        self.settings = store.loadSettings()
        self.logs = store.loadLogs()
        observeStatusChanges()
        Task {
            await loadManager()
        }
    }

    deinit {
        if let statusObserver {
            NotificationCenter.default.removeObserver(statusObserver)
        }
    }

    func refreshAll() {
        settings = store.loadSettings()
        logs = store.loadLogs()
        Task {
            await loadManager()
        }
    }

    /// 首页唯一大按钮入口：首次点击自动引导 iOS 授权本地 VPN 配置，授权后永久一键开关。
    func toggleProtection() {
        Task {
            if isConnected || vpnStatus == .connecting {
                manager?.connection.stopVPNTunnel()
                return
            }

            do {
                let targetManager = try await ensureConfiguredManager()
                // 启动前确保编译后的 mmap 索引存在
                store.saveSettingsAndRecompileIndex(settings)
                try targetManager.connection.startVPNTunnel()
            } catch {
                bannerMessage = "启动失败：\(error.localizedDescription)"
            }
        }
    }

    func updateUpstreamDns(_ dns: String) {
        settings.upstreamDns = dns.trimmingCharacters(in: .whitespacesAndNewlines)
        store.saveSettingsAndRecompileIndex(settings)
        bannerMessage = "上游 DNS 已切换为 \(settings.upstreamDns)"
    }

    func importSubscriptionJson(_ rawJson: String) {
        guard let data = rawJson.data(using: .utf8) else {
            bannerMessage = "无效的文本编码"
            return
        }
        do {
            let parsed = try SilkwormRuleParser.parseSubscription(data: data)
            settings.subscriptions.removeAll { $0.id == parsed.id }
            settings.subscriptions.append(parsed)
            store.saveSettingsAndRecompileIndex(settings)
            bannerMessage = "已导入「\(parsed.name)」（\(parsed.rules.count) 条域名规则）"
        } catch {
            bannerMessage = "规则解析失败：\(error.localizedDescription)"
        }
    }

    func importSubscriptionUrl(_ urlString: String) {
        let trimmed = urlString.trimmingCharacters(in: .whitespacesAndNewlines)
        guard let url = URL(string: trimmed),
              url.scheme == "https" || url.scheme == "http" else {
            bannerMessage = "请输入有效的 https:// 订阅地址"
            return
        }

        Task {
            isImporting = true
            defer { isImporting = false }
            do {
                let (data, response) = try await URLSession.shared.data(from: url)
                if let http = response as? HTTPURLResponse, !(200...299).contains(http.statusCode) {
                    bannerMessage = "拉取失败（HTTP \(http.statusCode)）"
                    return
                }
                if let text = String(data: data, encoding: .utf8) {
                    importSubscriptionJson(text)
                }
            } catch {
                bannerMessage = "拉取订阅失败：\(error.localizedDescription)"
            }
        }
    }

    func removeSubscription(id: String) {
        settings.subscriptions.removeAll { $0.id == id }
        store.saveSettingsAndRecompileIndex(settings)
        bannerMessage = "已移除规则订阅"
    }

    func addWhitelistDomain(_ rawDomain: String) {
        let normalized = CompactSuffixMatcher.normalizeDomain(rawDomain)
        guard !normalized.isEmpty else { return }
        if !settings.whitelistedDomains.contains(normalized) {
            settings.whitelistedDomains.insert(normalized, at: 0)
            store.saveSettingsAndRecompileIndex(settings)
            bannerMessage = "已放行 \(normalized)（已实时生效）"
        }
    }

    func removeWhitelistDomain(_ domain: String) {
        settings.whitelistedDomains.removeAll { $0 == domain }
        store.saveSettingsAndRecompileIndex(settings)
    }

    func clearLogs() {
        store.clearLogs()
        logs = []
        bannerMessage = "已清空拦截日志"
    }

    func resetStats() {
        store.resetBlockedCount()
        settings = store.loadSettings()
        bannerMessage = "已重置累计统计"
    }

    func copyExportedProxyRulesToClipboard() {
        let exported = SilkwormRuleParser.exportSurgeLoonFormat(subscriptions: settings.subscriptions)
        UIPasteboard.general.string = exported
        bannerMessage = "已复制规则（兼容 Shadowrocket / Loon / Surge）"
    }

    private func loadManager() async {
        let managers = (try? await NETunnelProviderManager.loadAllFromPreferences()) ?? []
        if let existing = managers.first(where: {
            ($0.protocolConfiguration as? NETunnelProviderProtocol)?.providerBundleIdentifier == SilkwormConstants.tunnelBundleId
        }) ?? managers.first {
            self.manager = existing
            self.vpnStatus = existing.connection.status
        } else {
            self.manager = nil
            self.vpnStatus = .disconnected
        }
    }

    private func ensureConfiguredManager() async throws -> NETunnelProviderManager {
        if let existing = manager {
            if !existing.isEnabled {
                existing.isEnabled = true
                try await existing.saveToPreferences()
                try await existing.loadFromPreferences()
            }
            return existing
        }

        let created = NETunnelProviderManager()
        let proto = NETunnelProviderProtocol()
        proto.providerBundleIdentifier = SilkwormConstants.tunnelBundleId
        proto.serverAddress = SilkwormConstants.virtualDnsIPv4
        created.protocolConfiguration = proto
        created.localizedDescription = "Silkworm 本地 DNS 过滤"
        created.isEnabled = true

        try await created.saveToPreferences()
        try await created.loadFromPreferences()
        self.manager = created
        self.vpnStatus = created.connection.status
        return created
    }

    private func observeStatusChanges() {
        statusObserver = NotificationCenter.default.addObserver(
            forName: .NEVPNStatusDidChange,
            object: nil,
            queue: .main
        ) { [weak self] notification in
            guard let self,
                  let connection = notification.object as? NEVPNConnection else { return }
            Task { @MainActor in
                self.vpnStatus = connection.status
                self.logs = self.store.loadLogs()
                self.settings = self.store.loadSettings()
            }
        }
    }
}
