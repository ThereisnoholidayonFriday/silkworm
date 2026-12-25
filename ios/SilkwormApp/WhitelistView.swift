import SwiftUI

struct WhitelistView: View {
    @ObservedObject var tunnel: TunnelManager
    @State private var domainInput: String = ""

    var body: some View {
        NavigationStack {
            List {
                Section("添加放行域名") {
                    HStack {
                        TextField("例如：example.com", text: $domainInput)
                            .textInputAutocapitalization(.never)
                            .autocorrectionDisabled()
                        Button("添加") {
                            tunnel.addWhitelistDomain(domainInput)
                            domainInput = ""
                        }
                        .buttonStyle(.borderedProminent)
                        .tint(SilkwormColors.mulberry)
                        .disabled(domainInput.trimmingCharacters(in: .whitespaces).isEmpty)
                    }
                    Text("加入白名单的域名及其子域名将始终放行，不受任何订阅规则拦截。")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }

                Section("已放行域名（\(tunnel.settings.whitelistedDomains.count)）") {
                    if tunnel.settings.whitelistedDomains.isEmpty {
                        Text("暂无白名单域名")
                            .foregroundStyle(.secondary)
                    } else {
                        ForEach(tunnel.settings.whitelistedDomains, id: \.self) { domain in
                            HStack {
                                Text(domain)
                                Spacer()
                                Button(role: .destructive) {
                                    tunnel.removeWhitelistDomain(domain)
                                } label: {
                                    Image(systemName: "trash")
                                }
                                .buttonStyle(.borderless)
                            }
                        }
                    }
                }
            }
            .navigationTitle("域名白名单")
        }
    }
}
