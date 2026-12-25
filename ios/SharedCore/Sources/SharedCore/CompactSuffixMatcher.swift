import Foundation

public struct DomainMatchDecision: Equatable, Sendable {
    public let blocked: Bool
    public let matchedRule: String?

    public static let allowed = DomainMatchDecision(blocked: false, matchedRule: nil)
}

/// 面向 iOS NetworkExtension 低内存上限（15MB-50MB Jetsam）设计的紧凑域名匹配器：
/// 1. 主 App 将规则编译为「反转域名排序索引」写入 App Groups 共享只读文件；
/// 2. Extension 通过 mmap（Data.ReadingOptions.mappedIfSafe）零拷贝映射文件并按行偏移做 O(log N) 二分查找；
/// 3. 按点边界精确匹配后缀，避免 `badads.example.com` 误命中 `ads.example.com`，且白名单始终最高优先。
public final class CompactSuffixMatcher: @unchecked Sendable {

    private let lock = NSLock()
    private var mappedData: Data = Data()
    private var lineStarts: [Int] = []
    private var lineLengths: [Int] = []
    private var whitelistExact: Set<String> = []
    private var whitelistSuffixes: Set<String> = []

    public init() {}

    /// 将规则与白名单编译为紧凑只读字节索引（供写入 App Groups 文件）
    public static func compileIndexData(
        subscriptions: [DnsRuleSubscription],
        whitelistedDomains: [String]
    ) -> Data {
        var entries = Set<String>()
        for sub in subscriptions {
            for rule in sub.rules where rule.enabled {
                let normalized = normalizeDomain(rule.domain)
                guard !normalized.isEmpty else { continue }
                let rev = reverseDomainLabels(normalized)
                let tag = rule.match == .suffix ? "S:" : "E:"
                entries.insert(tag + rev)
            }
        }
        for rawAllowed in whitelistedDomains {
            let normalized = normalizeDomain(rawAllowed)
            guard !normalized.isEmpty else { continue }
            entries.insert("W:" + reverseDomainLabels(normalized))
        }

        let sorted = entries.sorted { $0.utf8.lexicographicallyPrecedes($1.utf8) }
        let content = sorted.joined(separator: "\n")
        return Data(content.utf8)
    }

    public func load(fromFileURL url: URL) throws {
        let data = try Data(contentsOf: url, options: .mappedIfSafe)
        load(compiledData: data)
    }

    public func load(compiledData data: Data) {
        var starts: [Int] = []
        var lengths: [Int] = []
        var exactWhite = Set<String>()
        var suffixWhite = Set<String>()

        data.withUnsafeBytes { rawBuffer in
            guard let base = rawBuffer.bindMemory(to: UInt8.self).baseAddress else { return }
            let total = rawBuffer.count
            var lineStart = 0

            func finishLine(end: Int) {
                let len = end - lineStart
                guard len > 2 else { return }
                let b0 = base[lineStart]
                let b1 = base[lineStart + 1]
                if b0 == UInt8(ascii: "W") && b1 == UInt8(ascii: ":") {
                    let slice = Data(bytes: base + lineStart + 2, count: len - 2)
                    if let rev = String(data: slice, encoding: .utf8) {
                        exactWhite.insert(rev)
                        suffixWhite.insert(rev)
                    }
                } else {
                    starts.append(lineStart)
                    lengths.append(len)
                }
            }

            for i in 0..<total {
                if base[i] == UInt8(ascii: "\n") {
                    finishLine(end: i)
                    lineStart = i + 1
                }
            }
            if lineStart < total {
                finishLine(end: total)
            }
        }

        lock.lock()
        self.mappedData = data
        self.lineStarts = starts
        self.lineLengths = lengths
        self.whitelistExact = exactWhite
        self.whitelistSuffixes = suffixWhite
        lock.unlock()
    }

    public func evaluate(domain rawDomain: String) -> DomainMatchDecision {
        let domain = Self.normalizeDomain(rawDomain)
        guard !domain.isEmpty else { return .allowed }

        let reversed = Self.reverseDomainLabels(domain)
        let prefixes = Self.reversedPrefixes(of: reversed)

        lock.lock()
        defer { lock.unlock() }

        // 1. 白名单优先放行（精确或父域名后缀命中均放行）
        if whitelistExact.contains(reversed) {
            return .allowed
        }
        for prefix in prefixes where whitelistSuffixes.contains(prefix) {
            return .allowed
        }

        // 2. 精确拦截匹配（E:<reversed>）
        if binarySearchContains("E:" + reversed) {
            return DomainMatchDecision(blocked: true, matchedRule: "EXACT:\(domain)")
        }

        // 3. 点边界后缀拦截匹配（S:<reversed_prefix>）
        for prefix in prefixes {
            if binarySearchContains("S:" + prefix) {
                let matchedDomain = Self.reverseDomainLabels(prefix)
                return DomainMatchDecision(blocked: true, matchedRule: "SUFFIX:\(matchedDomain)")
            }
        }

        return .allowed
    }

    private func binarySearchContains(_ needle: String) -> Bool {
        let count = lineStarts.count
        guard count > 0 else { return false }
        let targetBytes = Array(needle.utf8)

        return mappedData.withUnsafeBytes { rawBuffer in
            guard let base = rawBuffer.bindMemory(to: UInt8.self).baseAddress else { return false }
            var low = 0
            var high = count - 1
            while low <= high {
                let mid = (low + high) >> 1
                let start = lineStarts[mid]
                let len = lineLengths[mid]
                let cmp = compareBytes(base + start, len, targetBytes)
                if cmp == 0 {
                    return true
                } else if cmp < 0 {
                    low = mid + 1
                } else {
                    high = mid - 1
                }
            }
            return false
        }
    }

    private func compareBytes(_ ptr: UnsafePointer<UInt8>, _ len: Int, _ target: [UInt8]) -> Int {
        let minLen = min(len, target.count)
        for i in 0..<minLen {
            let a = ptr[i]
            let b = target[i]
            if a != b {
                return a < b ? -1 : 1
            }
        }
        if len == target.count { return 0 }
        return len < target.count ? -1 : 1
    }

    public static func normalizeDomain(_ raw: String) -> String {
        var value = raw.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        while value.hasSuffix(".") {
            value.removeLast()
        }
        while value.hasPrefix(".") {
            value.removeFirst()
        }
        return value
    }

    public static func reverseDomainLabels(_ normalizedDomain: String) -> String {
        normalizedDomain.split(separator: ".").reversed().joined(separator: ".")
    }

    /// 例如 `com.example.ads.cdn` -> `["com.example.ads.cdn", "com.example.ads", "com.example", "com"]`
    private static func reversedPrefixes(of reversedDomain: String) -> [String] {
        var results: [String] = [reversedDomain]
        var idx = reversedDomain.endIndex
        while idx > reversedDomain.startIndex {
            idx = reversedDomain.index(before: idx)
            if reversedDomain[idx] == "." {
                results.append(String(reversedDomain[..<idx]))
            }
        }
        return results
    }
}
