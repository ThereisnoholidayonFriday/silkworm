import Foundation

public enum SilkwormConstants {
    public static let appGroupId = "group.com.silkworm.ios"
    public static let tunnelBundleId = "com.silkworm.ios.dns-tunnel"
    /// 虚拟本地 DNS 监听地址（RFC 2544 基准测试网段，不与常规局域网冲突）
    public static let virtualDnsIPv4 = "198.18.0.53"
    public static let virtualTunnelClientIPv4 = "198.18.0.1"
    public static let rulesUpdatedDarwinNotification = "com.silkworm.ios.rulesUpdated"
}

/// 主 App 与 NetworkExtension 之间的 App Groups 共享存储。
public final class AppGroupStore: @unchecked Sendable {

    private let containerURL: URL
    private let settingsURL: URL
    private let logsURL: URL
    public let compiledIndexURL: URL

    public init(appGroupId: String = SilkwormConstants.appGroupId) {
        let base = FileManager.default.containerURL(forSecurityApplicationGroupIdentifier: appGroupId)
            ?? FileManager.default.urls(for: .documentDirectory, in: .userDomainMask).first!
        self.containerURL = base
        self.settingsURL = base.appendingPathComponent("silkworm_dns_settings.json")
        self.logsURL = base.appendingPathComponent("silkworm_dns_logs.json")
        self.compiledIndexURL = base.appendingPathComponent("silkworm_rules.idx")
    }

    public func loadSettings() -> DnsSharedSettings {
        guard let data = try? Data(contentsOf: settingsURL),
              let decoded = try? JSONDecoder().decode(DnsSharedSettings.self, from: data) else {
            return DnsSharedSettings()
        }
        return decoded
    }

    public func saveSettingsAndRecompileIndex(_ settings: DnsSharedSettings) {
        if let encoded = try? JSONEncoder().encode(settings) {
            try? encoded.write(to: settingsURL, options: .atomic)
        }
        let compiled = CompactSuffixMatcher.compileIndexData(
            subscriptions: settings.subscriptions,
            whitelistedDomains: settings.whitelistedDomains
        )
        try? compiled.write(to: compiledIndexURL, options: .atomic)
        postRulesUpdatedNotification()
    }

    public func loadLogs() -> [DnsBlockRecord] {
        guard let data = try? Data(contentsOf: logsURL),
              let decoded = try? JSONDecoder().decode([DnsBlockRecord].self, from: data) else {
            return []
        }
        return decoded
    }

    public func appendBlockedLog(_ record: DnsBlockRecord, maxRecords: Int = 60) {
        var current = loadLogs()
        current.insert(record, at: 0)
        if current.count > maxRecords {
            current = Array(current.prefix(maxRecords))
        }
        if let encoded = try? JSONEncoder().encode(current) {
            try? encoded.write(to: logsURL, options: .atomic)
        }

        var settings = loadSettings()
        settings.totalBlockedCount += 1
        if let encodedSettings = try? JSONEncoder().encode(settings) {
            try? encodedSettings.write(to: settingsURL, options: .atomic)
        }
    }

    public func clearLogs() {
        try? FileManager.default.removeItem(at: logsURL)
    }

    public func resetBlockedCount() {
        var settings = loadSettings()
        settings.totalBlockedCount = 0
        if let encoded = try? JSONEncoder().encode(settings) {
            try? encoded.write(to: settingsURL, options: .atomic)
        }
    }

    private func postRulesUpdatedNotification() {
        let name = CFNotificationName(SilkwormConstants.rulesUpdatedDarwinNotification as CFString)
        CFNotificationCenterPostNotification(
            CFNotificationCenterGetDarwinNotifyCenter(),
            name,
            nil,
            nil,
            true
        )
    }
}
