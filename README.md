<div align="center">

<img src="app/src/main/res/drawable/app_icon.png" width="110" alt="上了个学 App Icon" />

# 上了个学（Android）

**专为广西制造工程职业技术学院打造的原生校园一体化客户端**

[![Platform](https://img.shields.io/badge/Android-10%2B%20(API%2029–36)-3DDC84?logo=android&logoColor=white)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.3%20%2B%20Compose-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Release](https://img.shields.io/badge/Release-v1.1.3-007AFF)](https://github.com/TTanDev/went-to-school-android/releases)

[功能特性](#-功能特性) · [架构与技术栈](#-架构与技术栈) · [安装与更新](#-安装与更新) · [本地构建](#-本地构建) · [致谢](#-致谢)

</div>

---

## ✨ 功能特性

### 📅 课表与教务（青果教务）
- **个人课表**：支持左右滑动切换周次、右上角 5 列网格浮窗直达任意周、12 色相×互质步长防撞色算法、自动识别第一周周一并支持手动校准、打开时静默刷新。
- **学业成绩**：同步入学以来各学期全部课程成绩，兼容数字与等级双形态，直接采信学校官方「合计」行绩点与加权平均。
- **考试安排**：三级联动自动获取已发布学期与考试轮次，倒计时、单行时间、三段去重考场地点与座位号一目了然。
- **桌面小组件（Jetpack Glance）**：1:1 复刻山峦渐变风格，支持「智能切换 / 始终下节课 / 精简列表」三种模式，23:00 起提前预告次日课表，内置 `RTC_WAKEUP` 精确闹钟按上下课时间准点刷新。

### 🚿 校园洗浴（洗刷刷 / 趣智校园）
- **实时余额与消费账单**：登录后并行拉取实时余额与近 3 月消费账单，支持点击查看单笔详情及残留账单手动补扣。
- **消费趋势与预估扣费**：支持 7 天 / 本月、柱形 / 折线交互图表，采用 30 天样本过滤 + 近 7 天 ×3 加权算法推算每分钟预估扣费，并在用水页实时显示 `≈¥0.xx`。
- **云端 4G + 蓝牙直连双通道**：按需扫描（7 秒自动停止、自动解析真实设备名）、手动收藏常用水表、点击先弹操作菜单防止误开阀；用水期间通过前台服务常驻通知（含实时 `Chronometer` 计时与快捷停止按钮，兼容 Android 16 Live Updates）保活。

### 🫧 液态玻璃交互与工具
- **iOS 26 风格液态玻璃 UI**：基于 `io.github.kyant0:backdrop` 实现悬浮液态玻璃胶囊底栏、圆形玻璃返回按钮、自定义玻璃浮窗菜单与 120Hz 高刷支持（Android 10–11 自动平滑降级磨砂玻璃）。
- **应用内更新**：在「我的 → 版本」中一键检测 GitHub Releases 新版本，支持直接下载 APK 并调起系统安装。
- **脱敏运行日志**：进程级内存日志（上限 400 条），支持一键导出 `.wtslog` 文件并调起系统分享菜单。

---

## 🛠 架构与技术栈

- **语言与 UI**：Kotlin 2.3 + Jetpack Compose + Material 3 + `io.github.kyant0:backdrop`
- **网络与序列化**：OkHttp 4 + `kotlinx.serialization`
- **小组件与排期**：Jetpack Glance AppWidget + `AlarmManager` 精确闹钟
- **安全存储**：Android Keystore（AES-GCM 256）

---

## 📦 安装与更新

1. 前往 [GitHub Releases](https://github.com/TTanDev/went-to-school-android/releases) 下载最新版 `WentToSchool-x.x.x.apk` 安装。
2. 后续新版本可直接在 App 内 **「我的 → 版本 → 检查更新」** 一键下载并覆盖安装。

---

## 🔨 本地构建

```bash
# 运行单元测试
./gradlew testDebugUnitTest --no-daemon

# 构建 Release APK（需在根目录配置 keystore.properties 与本地 .jks 证书）
./gradlew assembleRelease --no-daemon
```

---

## 🙏 致谢

- 洗刷刷模块协议与思路致谢开源项目 [yehu-imei/linyu](https://github.com/yehu-imei/linyu) 与 [yehu-imei/linyu-ios](https://github.com/yehu-imei/linyu-ios)。
- 液态玻璃视觉效果基于 [Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass)。
- 同源 iOS 原生版：[TTanDev/went-to-school-ios](https://github.com/TTanDev/went-to-school-ios)。
