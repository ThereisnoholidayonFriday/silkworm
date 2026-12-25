import SwiftUI

@main
struct SilkwormiOSApp: App {
    @StateObject private var tunnel = TunnelManager()
    @Environment(\.scenePhase) private var scenePhase

    var body: some Scene {
        WindowGroup {
            ZStack(alignment: .bottom) {
                TabView {
                    HomeView(tunnel: tunnel)
                        .tabItem {
                            Label("总览", systemImage: "shield")
                        }

                    RulesView(tunnel: tunnel)
                        .tabItem {
                            Label("规则", systemImage: "list.bullet.rectangle")
                        }

                    WhitelistView(tunnel: tunnel)
                        .tabItem {
                            Label("白名单", systemImage: "checkmark.seal")
                        }
                }
                .tint(SilkwormColors.mulberry)

                if let msg = tunnel.bannerMessage {
                    Text(msg)
                        .font(.footnote.weight(.medium))
                        .foregroundStyle(.white)
                        .padding(.horizontal, 16)
                        .padding(.vertical, 10)
                        .background(Capsule().fill(Color.black.opacity(0.82)))
                        .padding(.bottom, 64)
                        .transition(.move(edge: .bottom).combined(with: .opacity))
                        .onTapGesture { tunnel.bannerMessage = nil }
                        .task(id: msg) {
                            try? await Task.sleep(nanoseconds: 2_600_000_000)
                            if tunnel.bannerMessage == msg {
                                tunnel.bannerMessage = nil
                            }
                        }
                }
            }
            .animation(.easeInOut(duration: 0.2), value: tunnel.bannerMessage)
            .onChange(of: scenePhase) { newPhase in
                if newPhase == .active {
                    tunnel.refreshAll()
                }
            }
        }
    }
}
