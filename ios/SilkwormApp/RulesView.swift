import SharedCore
import SwiftUI

struct RulesView: View {
    @ObservedObject var tunnel: TunnelManager

    @State private var urlInput: String = ""
    @State private var showJsonSheet: Bool = false
    @State private var jsonInput: String = ""

    private let dnsPresets: [(name: String, ip: String)] = [
        ("阿里 DNS", "223.5.5.5"),
        ("腾讯 DNSPod", "119.29.29.29"),
        ("Cloudflare", "1.1.1.1")
    ]

    var body: some View {
        NavigationStack {
            List {
                Section("上游 DNS 解析器") {
                    ForEach(dnsPresets, id: \.ip) { preset in
                        Button {
                            tunnel.updateUpstreamDns(preset.ip)
                        } label: {
                            HStack {
                                VStack(alignment: .leading) {
                                    Text(preset.name)
                                        .foregroundStyle(.primary)
                                    Text(preset.ip)
                                        .font(.caption)
                                        .foregroundStyle(.secondary)
                                }
                                Spacer()
                                if tunnel.settings.upstreamDns == preset.ip {
                                    Image(systemName: "checkmark.circle.fill")
                                        .foregroundStyle(SilkwormColors.mulberry)
                                }
                            }
                        }
                    }
                }

                Section("导入域名规则订阅") {
                    TextField("https://.../ios-dns-rules.json", text: $urlInput)
                        .textInputAutocapitalization(.never)
                        .autocorrectionDisabled()

                    HStack(spacing: 12) {
                        Button {
                            tunnel.importSubscriptionUrl(urlInput)
                            urlInput = ""
                        } label: {
                            if tunnel.isImporting {
                                ProgressView()
                            } else {
                                Label("拉取 URL", systemImage: "icloud.and.arrow.down")
                            }
                        }
                        .buttonStyle(.borderedProminent)
                        .tint(SilkwormColors.mulberry)
                        .disabled(urlInput.trimmingCharacters(in: .whitespaces).isEmpty || tunnel.isImporting)

                        Button {
                            showJsonSheet = true
                        } label: {
                            Label("粘贴 JSON", systemImage: "doc.on.clipboard")
                        }
                        .buttonStyle(.bordered)
                    }
                }

                Section("已加载订阅（\(tunnel.settings.subscriptions.count)）") {
                    if tunnel.settings.subscriptions.isEmpty {
                        Text("尚未导入域名订阅。客户端保持工具中立，可点击「粘贴 JSON」载入示例或自定义订阅。")
                            .font(.footnote)
                            .foregroundStyle(.secondary)
                    } else {
                        ForEach(tunnel.settings.subscriptions) { sub in
                            HStack {
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(sub.name)
                                        .font(.body.weight(.medium))
                                    Text("v\(sub.version) · \(sub.rules.count) 条域名规则")
                                        .font(.caption)
                                        .foregroundStyle(.secondary)
                                }
                                Spacer()
                                Button(role: .destructive) {
                                    tunnel.removeSubscription(id: sub.id)
                                } label: {
                                    Image(systemName: "trash")
                                }
                                .buttonStyle(.borderless)
                            }
                        }
                    }
                }

                Section("多代理共存方案") {
                    Button {
                        tunnel.copyExportedProxyRulesToClipboard()
                    } label: {
                        Label("复制规则供 Shadowrocket / Loon / Surge 使用", systemImage: "square.and.arrow.up")
                    }
                    .disabled(tunnel.settings.activeRuleCount == 0)
                    Text("iOS 同时只能运行一个 VPN 通道。若你日常开启其他代理工具，可直接导出规则复用。")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
            }
            .navigationTitle("规则与订阅")
            .sheet(isPresented: $showJsonSheet) {
                NavigationStack {
                    VStack(alignment: .leading, spacing: 12) {
                        Text("遵循 rules/schema/ios-dns-rules.schema.json 规范")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                        TextEditor(text: $jsonInput)
                            .font(.system(.footnote, design: .monospaced))
                            .overlay(
                                RoundedRectangle(cornerRadius: 10)
                                    .stroke(Color.gray.opacity(0.3))
                            )
                    }
                    .padding()
                    .navigationTitle("粘贴域名规则 JSON")
                    .toolbar {
                        ToolbarItem(placement: .cancellationAction) {
                            Button("取消") { showJsonSheet = false }
                        }
                        ToolbarItem(placement: .bottomBar) {
                            Button("填入示例规则") {
                                jsonInput = sampleIosDnsJson
                            }
                        }
                        ToolbarItem(placement: .confirmationAction) {
                            Button("导入") {
                                tunnel.importSubscriptionJson(jsonInput)
                                jsonInput = ""
                                showJsonSheet = false
                            }
                            .disabled(jsonInput.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                        }
                    }
                }
            }
        }
    }

    private let sampleIosDnsJson = """
    {
      "id": "silkworm-ios-sample-dns",
      "name": "Silkworm 示例域名规则集",
      "version": 1,
      "author": "Silkworm",
      "rules": [
        { "domain": "ads.example.com", "match": "SUFFIX", "category": "demo", "enabled": true },
        { "domain": "splash-ad.example.net", "match": "EXACT", "category": "demo", "enabled": true }
      ]
    }
    """
}
