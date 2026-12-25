# Silkworm（蚕）

轻量、工具中立的双端开屏广告跳过与拦截辅助工具：
- **Android 主力端（Kotlin + Jetpack Compose）**：基于系统无障碍服务（`AccessibilityService`）实现开屏自动跳过，已完成 MVP 实现、单元测试与 Android 15 模拟器端到端实测（标准开屏实测 **322 ms** 自动跳过）。
- **iOS 辅助端（Swift + SwiftUI + NetworkExtension）**：基于本地轻量 DNS 过滤隧道拦截移动端广告联盟域名请求，支持 `mmap` 低内存索引、规则热重载与代理规则导出。

## 仓库目录结构

```text
silkworm/
├── android/                  # Android 原生工程 (Kotlin + Jetpack Compose)
│   ├── core-rule/            # 纯 Kotlin 规则解析、开屏时间窗、三级匹配引擎与单元测试
│   ├── app/                  # Android 主应用、一键大按钮引导、无障碍服务与手势执行器
│   └── demo-splash-app/      # 开屏广告测试靶场（标准 5s 开屏 + 强对抗手势降级场景）
├── ios/                      # iOS 原生工程 (Swift + SwiftUI + NetworkExtension)
│   ├── project.yml           # XcodeGen 工程描述（macOS 执行 xcodegen generate 即得 .xcodeproj）
│   ├── SharedCore/           # 纯 Swift Package：mmap 反转域名匹配、RFC 1035 DNS 解析/合成与单测
│   ├── DnsTunnelExtension/   # NEPacketTunnelProvider 低内存本地 DNS 过滤进程
│   └── SilkwormApp/          # SwiftUI 一键开关主应用、实时日志放行、规则订阅与导出
├── rules/
│   ├── schema/               # Android & iOS 统一规则 JSON Schema 规范
│   └── examples/             # 合规示例规则订阅文件
└── docs/
    ├── android-keepalive-guide.md  # Android 13-15+ 受限制设置解锁与国产 ROM 保活指南
    └── ios-build-and-test-guide.md # macOS + Xcode 构建、NetworkExtension 签名与真机测试指南
```

## 快速开始

### Android 端（Windows / macOS / Linux）

需要 JDK 17 与 Android SDK（API 35）：

```powershell
cd D:\silkworm\android
# 运行规则引擎单元测试
gradle :core-rule:test

# 编译主应用与测试靶场 Debug APK
gradle :app:assembleDebug :demo-splash-app:assembleDebug
```

产物路径：`android/app/build/outputs/apk/debug/app-debug.apk`。

### iOS 端（macOS + Xcode）

```bash
cd silkworm/ios/SharedCore
swift test

cd ..
xcodegen generate
open Silkworm.xcodeproj
```

详细签名与真机测试说明见 [docs/ios-build-and-test-guide.md](docs/ios-build-and-test-guide.md)。

## 开源合规与免责声明

- 本项目定位为 **通用屏幕自动化辅助点击工具（Android）** 与 **本地网络隐私与 DNS 过滤工具（iOS）**，仅使用系统公开 API，不涉及任何反编译、内存注入、代码 Hook 或修改第三方应用安装包的行为。
- 本仓库 **不内置针对特定商业应用的硬编码去广告规则**；通用匹配与示例规则仅作技术演示，用户可按需自定义或导入社区订阅。
- 请在遵守所在地法律法规及目标软件服务条款的前提下，将本项目仅用于个人学习、研究与辅助操作。
