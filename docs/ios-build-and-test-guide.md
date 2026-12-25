# Silkworm iOS 端构建、签名与真机测试指南

## 1. 能力边界说明

受 iOS 系统沙盒机制限制，非越狱设备无法跨 App 读取或自动点击其他应用的界面按钮。Silkworm iOS 端采用 **「本地轻量 DNS 过滤（`NEPacketTunnelProvider`）」** 架构：

- **只接管 DNS 查询**：隧道仅路由虚拟 DNS 地址 `198.18.0.53/32`，普通网页、视频和下载流量完全直连，不解密 HTTPS、几乎零耗电。
- **低内存红线保障**：主 App 将订阅编译为反转域名排序索引写入 App Groups，Extension 通过 `mmap` 零拷贝映射文件并做 `O(log N)` 二分查找，常驻内存远低于 iOS NetworkExtension 15MB–50MB 的 Jetsam 限制。
- **多代理共存**：iOS 同时只能运行一个 VPN 通道；如果你平时已开启 Shadowrocket / Loon / Surge，可直接在「规则」页一键复制导出的兼容规则。

## 2. 构建环境要求

- **macOS** + **Xcode 15.4 或更高版本**
- **XcodeGen**（推荐，一键从 `ios/project.yml` 生成 `.xcodeproj`）：
  ```bash
  brew install xcodegen
  ```
- **Apple Developer 账号提醒**：
  - `NetworkExtension`（`packet-tunnel-provider`）与 `App Groups` 属于受限 Capability，**付费 Apple Developer 账号（$99/年）**可直接真机签名运行；
  - 免费个人 Apple ID 无法真机签署 `NetworkExtension` 权限，但可以在 macOS 上运行 `SharedCore` 的全部 Swift 单元测试，或在模拟器上预览 SwiftUI 界面。

## 3. 生成 Xcode 工程并运行测试

```bash
# 1. 运行纯 Swift 核心匹配引擎与 DNS 报文解析单元测试
cd /path/to/silkworm/ios/SharedCore
swift test

# 2. 生成 Xcode 工程
cd /path/to/silkworm/ios
xcodegen generate
open Silkworm.xcodeproj
```

## 4. 真机签名配置步骤

1. 在 Xcode 中选中 `Silkworm` 工程，分别检查 **`SilkwormApp`** 和 **`DnsTunnelExtension`** 两个 Target：
   - 在 **Signing & Capabilities** 选择你的 Team，并把 Bundle Identifier 改成你账号下唯一的前缀（例如 `com.yourname.silkworm` 与 `com.yourname.silkworm.dns-tunnel`）。
   - 若修改了 Bundle ID 或 App Group ID，请同步更新 `SharedCore/Sources/SharedCore/AppGroupStore.swift` 中的 `SilkwormConstants.appGroupId` 和 `SilkwormConstants.tunnelBundleId`。
2. 连接 iPhone 真机，选中 `SilkwormApp` Scheme 点击 Run（⌘R）。
3. 打开手机上的 Silkworm：
   - 先在 **「规则」** 页导入域名订阅（或点「粘贴 JSON -> 填入示例规则」测试）；
   - 回到 **「总览」** 页点击中间的 **一键大开关按钮**，在系统弹窗点击 **「允许」** 并验证面容/密码，即可立即生效。
