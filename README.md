# Silkworm（蚕）— 开屏广告自动跳过 & 广告屏蔽工具

轻量、开源、工具中立的双端 **开屏广告跳过 / 自动跳过启动页 / 本地广告屏蔽** 工具（Android 无障碍自动跳过 + iOS 本地 DNS 广告拦截）：
- **Android 主力端（Kotlin + Jetpack Compose）**：基于系统无障碍服务（`AccessibilityService`）在应用启动时间窗内自动识别并点击“跳过”，无需 Root，支持自定义 JSON 规则、防误触过滤与应用白名单，实测标准 5 秒开屏广告 **~320 ms 秒跳**。
- **iOS 辅助端（Swift + SwiftUI + NetworkExtension）**：基于本地轻量 DNS 过滤隧道拦截移动端广告联盟域名请求，支持 `mmap` 低内存索引、规则热重载与代理规则导出。

> **Keywords / 关键词**：开屏广告跳过、自动跳过开屏广告、开屏广告屏蔽、安卓去广告、无障碍自动点击跳过、iOS 广告拦截、DNS 广告过滤、Android Splash Ad Skipper、Auto Skip Ads、AccessibilityService、NetworkExtension、Ad Blocker。

---

## 🎬 效果演示视频

- 在线查看（GitHub 预览）：[docs/assets/silkworm-demo.mp4](docs/assets/silkworm-demo.mp4)
- 直接播放 / 下载：[silkworm-demo.mp4（Release v0.1.0）](https://github.com/ThereisnoholidayonFriday/silkworm/releases/download/v0.1.0/silkworm-demo.mp4)

---

## 📦 下载安装（Android & iOS 安装包）

前往右侧 **[Releases（v0.1.0）](https://github.com/ThereisnoholidayonFriday/silkworm/releases/tag/v0.1.0)** 直接下载安装包：

| 安装包 | 说明 | 适用系统 |
| :--- | :--- | :--- |
| **[`Silkworm-v0.1.0-android.apk`](https://github.com/ThereisnoholidayonFriday/silkworm/releases/download/v0.1.0/Silkworm-v0.1.0-android.apk)** | **Android 主程序**（一键大按钮 + 通用启发式跳过 + 自定义 JSON 规则 + 白名单） | Android 8.0 及以上（已适配 Android 15 / 16） |
| **[`Silkworm-v0.1.0-demo-splash-test.apk`](https://github.com/ThereisnoholidayonFriday/silkworm/releases/download/v0.1.0/Silkworm-v0.1.0-demo-splash-test.apk)** | **Android 开屏广告测试靶场（可选）**，包含标准 5s 开屏与强对抗手势降级测试页，安装后可立刻验证跳过效果 | Android 8.0 及以上 |
| **[`Silkworm-v0.1.0-ios-unsigned.ipa`](https://github.com/ThereisnoholidayonFriday/silkworm/releases/download/v0.1.0/Silkworm-v0.1.0-ios-unsigned.ipa)** | **iOS 未签名安装包（GitHub macOS Xcode 云端实编）**，内含主 App 与 `DnsTunnelExtension` | iOS 16.0+（需使用付费开发者证书重签，或通过巨魔商店 TrollStore 安装） |

> **iOS 签名提示**：由于使用了 `NetworkExtension` 本地 DNS 隧道权限，免费个人 Apple ID 无法签出该权限；如需普通 iPhone 直接安装，请使用付费 Apple Developer 账号重签 / TestFlight，或使用支持该权限的巨魔商店（TrollStore）。

---

## 🤖 Android 使用方法与权限设置

### 1. 三步快速上手（一键开启）

1. **安装应用**：下载 `Silkworm-v0.1.0-android.apk` 并在手机上完成安装。
2. **点击首页大电源开关**：打开 Silkworm，点击顶部居中的 **「点击开启广告屏蔽」** 大按钮，在弹出的引导框中点击 **「立即前往开启」**。
   - 系统会自动跳转至「无障碍」页面，并 **高亮定位到「Silkworm 自动跳过辅助」**。
3. **开启权限即永久生效**：点进「Silkworm 自动跳过辅助」，打开开关并点击 **「允许」**。
   - 授权完成后返回首页，大按钮会自动变成绿色 **「广告屏蔽已开启」**。
   - 之后日常只需点击首页大按钮（或下拉状态栏添加 **「Silkworm 跳过」快捷磁贴**）即可一键暂停/恢复，**不再需要进入系统设置**。

---

### 2. Android 13 / 14 / 15 / 16「受限制的设置（开关是灰色的）」解锁教程

Android 13 及以上（尤其是 **Android 15 / 16**）对浏览器、微信或文件管理器直接安装的 APK 启用了安全限制，首次打开无障碍开关时会看到开关呈**灰色且提示「出于安全考虑，此设置目前不可用」**。按以下 3 步 10 秒即可解锁（仅首次需要）：

1. **先点一次灰掉的开关**（关键！Android 15+ 必须先触发一次系统拦截提示，应用详情里才会显示解锁入口）。
2. 返回 Silkworm 授权弹窗，点击 **「开关是灰色的？点此去应用详情解锁」**（或手动进入 `系统设置 -> 应用管理 -> Silkworm`）。
3. 点击页面右上角的 **三个点菜单（`⋮`）**（部分机型在页面最底部）-> 选择 **「允许受限制的设置」** 并验证指纹/锁屏密码。
4. 重新回到 Silkworm 点击 **「立即前往开启」**，即可正常打开无障碍开关！

> **极客免解锁捷径（USB 连电脑）**：若手机已开启 USB 调试，用数据线连接电脑执行下面两条命令，可免去「受限制的设置」拦截并一步激活权限：
> ```bash
> adb install -r Silkworm-v0.1.0-android.apk
> adb shell settings put secure enabled_accessibility_services com.silkworm.app.debug/com.silkworm.app.service.SilkwormAccessibilityService
> adb shell settings put secure accessibility_enabled 1
> ```

---

### 3. 防杀后台保活设置（强烈建议，避免锁屏后失效）

国产系统默认会在锁屏或清理后台时回收无障碍服务。建议花 20 秒完成以下设置（详见 [docs/android-keepalive-guide.md](docs/android-keepalive-guide.md)）：

1. **关闭电池优化**：点击 Silkworm 首页的 **「防锁屏失效 -> 一键设置」**，选择 **「无限制 / 不优化」**。
2. **锁定最近任务**：打开手机多任务界面，下拉或长按 Silkworm 卡片，点击 **小锁图标** 锁定。
3. **各品牌手机自启动与后台权限**：

| 手机系统 | 建议设置路径 |
| :--- | :--- |
| **小米 HyperOS / MIUI** | 应用信息 -> 省电策略选 **无限制**；开启 **自启动** |
| **OPPO ColorOS / 一加 / 真我** | 应用详情 -> 耗电管理 -> 开启 **允许完全后台行为** 与 **允许自启动** |
| **vivo OriginOS** | 应用信息 -> 耗电 -> 开启 **允许后台高耗电**；在 i 管家开启 **自启动** |
| **华为 HarmonyOS / 荣耀 MagicOS** | 设置 -> 应用 -> 应用启动管理 -> 关闭 Silkworm 的 **自动管理**，手动全部勾选允许 |
| **三星 One UI** | 应用信息 -> 电池 -> 选 **不受限制** |

---

### 4. 进阶功能使用说明

- **通用跳过 vs 自定义规则（`规则` 页）**：
  - 默认已开启 **「L2 通用启发式识别」**，仅在切换应用后的 **5 秒开屏活跃窗口** 内扫描，并内置四重防误触过滤（字数上限、屏幕边缘区域、最大面积占比、排除桌面/系统界面），开箱即可覆盖大多数常见「跳过 / Skip」开屏按钮。
  - 若需针对特定 App 精准提速或处理自绘页面，可在「规则」页通过 **远程 URL** 或 **粘贴 JSON** 导入订阅（规则格式见 [rules/schema/android-rules.schema.json](rules/schema/android-rules.schema.json)，示例见 [rules/examples/sample-subscription.json](rules/examples/sample-subscription.json)）。
  - 首次体验可临时打开 **「跳过成功时弹出轻提示」**，方便观察自动跳过是否触发。
- **应用白名单（`白名单` 页）**：
  - 银行、无障碍敏感工具或任意不希望被检测的应用，在「白名单」页搜索并打开开关即可彻底排除。

---

## 🍎 iOS 使用方法、权限设置与构建指南

### 1. 能力边界说明

受 iOS 系统沙盒限制，非越狱设备无法像 Android 一样跨应用点击其他 App 内的「跳过」按钮。Silkworm iOS 端采用 **本地轻量 DNS 过滤（`NEPacketTunnelProvider`）**：
- 仅将系统 DNS 指向虚拟地址 `198.18.0.53/32`，普通网页、视频和下载流量**完全直连不经过隧道**，不解密 HTTPS、几乎零耗电；
- 通过 `mmap` 低内存索引在 `< 1 ms` 内拦截广告联盟域名请求，让目标 App 拉取不到广告素材从而直接进入主页或缩短等待；
- **注意**：已缓存在本地的旧开屏物料或与业务同域名的广告，无法仅靠 DNS 过滤清除。

### 2. iOS 权限开启与使用步骤

1. 打开 Silkworm iOS App，先进入 **「规则」** 页通过 URL 或粘贴 JSON 导入域名规则（格式见 [rules/schema/ios-dns-rules.schema.json](rules/schema/ios-dns-rules.schema.json)）。
2. 回到 **「总览」** 页，点击中间的 **一键大电源按钮**。
3. 首次开启时，iOS 会弹出 **「“Silkworm”想添加 VPN 配置」**，点击 **「允许」** 并通过面容 ID / 密码验证，系统状态栏出现 `VPN` 标识即已生效（之后再点大按钮即可纯一键开/关）。
4. 如遇到正常接口被误拦截，可在首页「最近拦截记录」右侧直接点 **「放行」** 加入白名单，规则实时热重载。
5. **与 Shadowrocket / Loon / Surge 共存**：由于 iOS 同时只允许运行一个 VPN 通道，若你平时已开启其他代理工具，可在「规则」页点击 **「复制规则供 Shadowrocket / Loon / Surge 使用」** 直接导出兼容规则。

### 3. macOS + Xcode 编译与签名安装

详见 [docs/ios-build-and-test-guide.md](docs/ios-build-and-test-guide.md)（真机签署 `NetworkExtension` 权限需付费 Apple Developer 账号）：

```bash
# 运行纯 Swift 规则匹配与 DNS 解析单元测试
cd ios/SharedCore && swift test

# 使用 XcodeGen 生成 Xcode 工程
cd .. && xcodegen generate && open Silkworm.xcodeproj
```

---

## ❓ 常见问题（FAQ）

- **Q：Silkworm 会收集或上传我的屏幕内容、隐私数据吗？**
  - **完全不会**。所有界面识别（Android）与 DNS 匹配（iOS）均在手机本地完成，网络权限仅用于你主动点击「拉取远程规则订阅 URL」。
- **Q：为什么没有预置某大厂 App 的专用跳过规则？**
  - 本项目坚持**工具中立与合规开源原则**，客户端不内置针对特定商业 App 的硬编码规则；Android 端默认依靠通用启发式识别工作，用户可按需自行编写或导入个人规则订阅。
- **Q：如何自己本地编译 Android APK？**
  ```powershell
  cd android
  gradle :core-rule:test
  gradle :app:assembleDebug :demo-splash-app:assembleDebug
  ```

---

## 仓库目录结构

```text
silkworm/
├── android/                  # Android 原生工程 (Kotlin + Jetpack Compose)
│   ├── core-rule/            # 纯 Kotlin 规则解析、开屏时间窗、三级匹配引擎与单元测试
│   ├── app/                  # Android 主应用、一键大按钮引导、无障碍服务与手势执行器
│   └── demo-splash-app/      # 开屏广告测试靶场（标准 5s 开屏 + 强对抗手势降级场景）
├── ios/                      # iOS 原生工程 (Swift + SwiftUI + NetworkExtension)
│   ├── project.yml           # XcodeGen 工程描述
│   ├── SharedCore/           # 纯 Swift Package：mmap 反转域名匹配、RFC 1035 DNS 解析/合成与单测
│   ├── DnsTunnelExtension/   # NEPacketTunnelProvider 低内存本地 DNS 过滤进程
│   └── SilkwormApp/          # SwiftUI 一键开关主应用、实时日志放行、规则订阅与导出
├── rules/
│   ├── schema/               # Android & iOS 统一规则 JSON Schema 规范
│   └── examples/             # 合规示例规则订阅文件
└── docs/
    ├── android-keepalive-guide.md  # Android 13-16 受限制设置解锁与国产 ROM 保活指南
    └── ios-build-and-test-guide.md # macOS + Xcode 构建、NetworkExtension 签名与真机测试指南
```

## 开源协议与免责声明

本项目采用 [MIT License](LICENSE) 开源，定位为通用屏幕自动化辅助点击工具（Android）与本地网络 DNS 过滤工具（iOS），不涉及反编译、内存注入、代码 Hook 或修改任何第三方应用安装包。请仅在遵守所在地法律法规与软件服务条款的前提下用于个人学习、研究与辅助操作。
