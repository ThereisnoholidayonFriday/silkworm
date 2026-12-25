# Android 权限授权与保活指南

## 1. Android 13 / 14 / 15「受限制的设置」解锁步骤

当直接通过 APK 侧载安装 Silkworm 时，系统可能会在无障碍页面将开关置灰并提示「出于安全考虑，此设置目前不可用」。解决方法：

1. 在 Silkworm 首页点击 **「应用详情（解锁受限制设置）」**（或进入系统设置 -> 应用管理 -> Silkworm）。
2. 点击页面右上角的 **三个点菜单（⋮）**。
3. 选择 **「允许受限制的设置」** 并通过锁屏密码/指纹验证。
4. 返回系统 **无障碍 -> 已下载的应用 -> Silkworm**，即可正常开启无障碍服务。

## 2. 国产 ROM 防杀后台建议

为了避免锁屏或清理最近任务后系统自动关闭无障碍服务，建议完成以下三步：

- **忽略电池优化**：在 Silkworm 首页点击「关闭电池优化」，选择「无限制 / 不优化」。
- **锁定最近任务**：在多任务卡片页下拉或长按 Silkworm 卡片，点击小锁图标锁定后台。
- **允许自启动与后台运行**：
  - **小米 HyperOS / MIUI**：应用信息 -> 省电策略选「无限制」，开启「自启动」。
  - **OPPO ColorOS / 一加**：应用详情 -> 耗电管理 -> 允许完全后台行为 + 允许自启动。
  - **vivo OriginOS**：应用信息 -> 耗电 -> 允许后台高耗电，并在 i 管家开启自启动。
  - **华为 HarmonyOS / 荣耀 MagicOS**：应用启动管理 -> 关闭「自动管理」，手动勾选允许自启动、允许后台活动。

## 3. ADB 一键开启无障碍（开发者可选）

若已开启 USB 调试，可直接通过电脑端 ADB 授权无障碍服务，跳过系统受限制拦截：

```bash
adb shell settings put secure enabled_accessibility_services com.silkworm.app/com.silkworm.app.service.SilkwormAccessibilityService
adb shell settings put secure accessibility_enabled 1
```
