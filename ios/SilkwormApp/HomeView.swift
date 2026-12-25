import SharedCore
import SwiftUI

struct HomeView: View {
    @ObservedObject var tunnel: TunnelManager

    private let timeFormatter: DateFormatter = {
        let f = DateFormatter()
        f.dateFormat = "HH:mm:ss"
        return f
    }()

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 14) {
                    oneTapPowerCard
                    metricsRow
                    iosCapabilityNote
                    logsSection
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 12)
            }
            .background(SilkwormColors.silkBackground.ignoresSafeArea())
            .navigationTitle("Silkworm")
            .refreshable {
                tunnel.refreshAll()
            }
        }
    }

    private var oneTapPowerCard: some View {
        VStack(spacing: 16) {
            Button(action: { tunnel.toggleProtection() }) {
                ZStack {
                    Circle()
                        .fill(tunnel.isConnected ? SilkwormColors.mulberry : Color.gray.opacity(0.14))
                        .frame(width: 112, height: 112)
                        .overlay(
                            Circle()
                                .stroke(
                                    SilkwormColors.mulberry.opacity(tunnel.isConnected ? 0.30 : 0.35),
                                    lineWidth: tunnel.isConnected ? 6 : 2
                                )
                        )

                    if tunnel.isBusy {
                        ProgressView()
                            .tint(tunnel.isConnected ? .white : SilkwormColors.mulberry)
                    } else {
                        Image(systemName: "power")
                            .font(.system(size: 44, weight: .semibold))
                            .foregroundStyle(tunnel.isConnected ? .white : SilkwormColors.mulberry)
                    }
                }
            }
            .buttonStyle(.plain)

            VStack(spacing: 6) {
                Text(statusTitle)
                    .font(.title3.bold())
                Text(statusSubtitle)
                    .font(.footnote)
                    .foregroundStyle(.secondary)
                    .multilineTextAlignment(.center)
            }
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 26)
        .padding(.horizontal, 20)
        .background(
            RoundedRectangle(cornerRadius: 26, style: .continuous)
                .fill(tunnel.isConnected ? SilkwormColors.mulberrySoft.opacity(0.55) : SilkwormColors.cardBackground)
        )
    }

    private var metricsRow: some View {
        HStack(spacing: 12) {
            metricTile(
                title: "累计拦截请求",
                value: "\(tunnel.settings.totalBlockedCount)",
                subtitle: "本地 DNS 实时统计"
            )
            metricTile(
                title: "生效域名规则",
                value: "\(tunnel.settings.activeRuleCount)",
                subtitle: "mmap 低内存索引"
            )
        }
    }

    private func metricTile(title: String, value: String, subtitle: String) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(title)
                .font(.caption)
                .foregroundStyle(.secondary)
            Text(value)
                .font(.title2.bold())
                .foregroundStyle(SilkwormColors.mulberry)
            Text(subtitle)
                .font(.caption2)
                .foregroundStyle(.secondary)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(16)
        .background(
            RoundedRectangle(cornerRadius: 18, style: .continuous)
                .fill(SilkwormColors.cardBackground)
        )
    }

    private var iosCapabilityNote: some View {
        HStack(alignment: .top, spacing: 10) {
            Image(systemName: "shield.lefthalf.filled")
                .foregroundStyle(SilkwormColors.mulberry)
                .padding(.top, 2)
            Text("iOS 端仅拦截广告联盟域名请求（不截流普通业务、不解密 HTTPS）。已缓存在 App 本地的旧广告或同域名广告可能无法仅靠 DNS 清除。")
                .font(.caption)
                .foregroundStyle(.secondary)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(14)
        .background(
            RoundedRectangle(cornerRadius: 16, style: .continuous)
                .fill(SilkwormColors.cardBackground.opacity(0.85))
        )
    }

    private var logsSection: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                Text("最近拦截记录（\(tunnel.logs.count)）")
                    .font(.headline)
                Spacer()
                if tunnel.settings.totalBlockedCount > 0 {
                    Button("重置计数") { tunnel.resetStats() }
                        .font(.caption)
                }
                if !tunnel.logs.isEmpty {
                    Button("清空") { tunnel.clearLogs() }
                        .font(.caption)
                        .foregroundStyle(.red)
                }
            }

            if tunnel.logs.isEmpty {
                VStack(spacing: 6) {
                    Text("暂无拦截记录")
                        .font(.subheadline.weight(.medium))
                    Text("先在「规则」页导入域名订阅，然后点击上方大按钮开启本地 DNS 过滤。")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                        .multilineTextAlignment(.center)
                }
                .frame(maxWidth: .infinity)
                .padding(20)
                .background(
                    RoundedRectangle(cornerRadius: 16, style: .continuous)
                        .fill(SilkwormColors.cardBackground)
                )
            } else {
                ForEach(tunnel.logs.prefix(25)) { record in
                    HStack(spacing: 10) {
                        VStack(alignment: .leading, spacing: 3) {
                            Text(record.domain)
                                .font(.subheadline.weight(.medium))
                                .lineLimit(1)
                            Text("\(record.queryType) · \(record.matchedRule) · \(timeFormatter.string(from: Date(timeIntervalSince1970: record.timestamp)))")
                                .font(.caption2)
                                .foregroundStyle(.secondary)
                                .lineLimit(1)
                        }
                        Spacer()
                        Button("放行") {
                            tunnel.addWhitelistDomain(record.domain)
                        }
                        .font(.caption.weight(.medium))
                        .buttonStyle(.bordered)
                    }
                    .padding(12)
                    .background(
                        RoundedRectangle(cornerRadius: 14, style: .continuous)
                            .fill(SilkwormColors.cardBackground)
                    )
                }
            }
        }
    }

    private var statusTitle: String {
        switch tunnel.vpnStatus {
        case .connected: return "广告请求拦截已开启"
        case .connecting, .reasserting: return "正在启动本地 DNS 过滤..."
        case .disconnecting: return "正在停止..."
        default: return "点击开启广告请求拦截"
        }
    }

    private var statusSubtitle: String {
        if tunnel.isConnected {
            return "本地 DNS 过滤运行中 · 再次点击可随时暂停"
        }
        return "首次开启仅需在系统弹窗点一次「允许」，全程纯本地处理"
    }
}
