<div align="center">

<img src="app/src/main/res/drawable/app_icon.png" alt="上了个学 App Icon" width="112" height="112" style="border-radius: 24px;" />

# 上了个学 · WentToSchool (Android)

**专为广西制造工程职业技术学院打造的原生校园课表与趣智校园第三方客户端**

直连教务自动更新课表 · 桌面课表小组件 · 成绩与考试查询 · 无广告集成「洗刷刷」趣智校园第三方客户端。

[![Platform](https://img.shields.io/badge/Android-10%2B%20(API%2029–36)-3DDC84?style=flat-square&logo=android&logoColor=white)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.3%20%2B%20Compose-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![GitHub Release](https://img.shields.io/github/v/release/TTanDev/went-to-school-android?style=flat-square&label=GitHub&color=2EA043)](https://github.com/TTanDev/went-to-school-android/releases/latest)
[![Gitee 镜像](https://img.shields.io/badge/Gitee-国内镜像-C71D23?style=flat-square&logo=gitee&logoColor=white)](https://gitee.com/TTan-Dev/went-to-school-android)
[![iOS 版](https://img.shields.io/badge/iOS%20版-went--to--school--ios-111111?style=flat-square&logo=apple)](https://github.com/TTanDev/went-to-school-ios)

[为什么做它](#-为什么做它) · [核心功能](#-核心功能) · [架构与源码地图](#-架构与源码地图) · [隐私与数据存储](#-隐私与数据存储) · [安装与构建](#-安装与构建) · [常见问题](#-常见问题) · [致谢与声明](#-致谢与声明)

</div>

> <img src="assets/apple.svg" width="16" height="16" alt="Apple" align="absmiddle" /> **正在使用 iPhone？** 本项目同时提供原生 Swift iOS 版本：[**GitHub**](https://github.com/TTanDev/went-to-school-ios) · [**Gitee（国内镜像）**](https://gitee.com/TTan-Dev/went-to-school-ios)
>
> 🚀 **国内访问慢？** 本仓库同步托管于 Gitee：[**`TTan-Dev/went-to-school-android`**](https://gitee.com/TTan-Dev/went-to-school-android)

---

## 🎯 为什么做它

**上了个学** 聚焦在校每天用得最多的两件事——**看课表**与**洗热水澡**，专门针对 **广西制造工程职业技术学院** 的日常痛点打造：

| 痛点 | 上了个学的解法 |
| :--- | :--- |
| **官方 App 查课表难用，且没有桌面小组件** | 打开即达周视图课表，内置本校作息时间；自带 Jetpack Glance 多尺寸桌面小组件（课表 / 洗刷刷 / 宿舍电费），支持自定义背景与文字颜色，配合 `RTC_WAKEUP` 精确闹钟按上下课时间准点刷新 |
| **第三方课表 App 无法自动更新课表** | 直连本校青果教务（`jwxt.gxzzzy.cn`），支持下拉同步与启动静默刷新，自动对比调课增删变化，告别手动反复导入；同一登录态顺带支持查成绩与考试安排 |
| **趣智校园官方 App 广告多、体验繁琐** | 集成趣智校园第三方客户端「洗刷刷」（基于开源淋浴客户端），全程无广告、不经第三方服务器中转，支持按需蓝牙扫描、双通道开阀、余额账单与消费趋势 |

---

## ✨ 核心功能

### 📅 课表（核心）
- **周视图网格**：打开 App 直达课表，支持左右滑动切周、右上角 5 列网格浮窗直达任意周、12 色相防撞色自动配色与课程详情弹窗。
- **课程自定义**：在「我的 → 详细设置 → 外观与个性化 → 课表」可修改课名备注、按不同教室分别设置备注、自定义课程颜色，课表与桌面小组件同步生效。
- **自动更新与变更对比**：支持启动静默刷新与下拉一键同步（同时更新课表、成绩与考试），自动对比并提示新增/减少的课程时段。
- **第一周周一校准**：按学年学期自动推算开学周一，也支持手动校准与一键恢复自动识别。
- **桌面小组件（Jetpack Glance）**：提供 2×2 小号与 4×2 中号课表小组件（小号支持「智能切换 / 始终下节课 / 精简列表」三种模式），以及洗刷刷、宿舍电费小组件；山峦渐变卡片视觉，23:00 起自动切换并标记「明天」预告次日课表，内置 `RTC_WAKEUP` 精确闹钟按上下课时间准点刷新；小组件设置页提供各 ROM 添加指引与自定义背景图片、文字颜色。

### 🚿 洗刷刷 · 趣智校园第三方客户端（生活页）
- **清爽无广告**：整合开源淋浴客户端能力，直连趣智校园接口，在「生活」页直接查看实时余额、近期消费趋势（7 天 / 本月，柱形图 / 折线图交互切换）与正在用水时的恢复入口。
- **使用设备（二级页）**：按需蓝牙扫描（单纯看课表不触发蓝牙，进入设备页或手动刷新时扫描 7 秒并自动停止、自动解析真实设备名），支持手动收藏常用水表、点击弹出操作菜单防误触开阀、云端 4G 与蓝牙直连双通道开阀及订单恢复。
- **消费账单（二级页）**：查看近期消费明细、单笔详情及未支付账单手动补扣；用水期间结合近 30 天有效账单实时展示预估扣费（`≈¥0.xx`）。
- **前台保活与实时通知**：用水期间启动前台服务常驻通知，内置实时 `Chronometer` 计时与快捷停止按钮（兼容 Android 16 Live Updates）。

### 🎓 学业成绩 & 📝 考试安排（生活 → 学业服务）
- **学业成绩**：一次拉取「入学以来」全部学期有效成绩并本地缓存，直接采信教务「合计」行官方口径（GPA、加权平均、已获学分），支持按学期、课程类别、不及格与关键词筛选。
- **考试安排**：三级联动自动获取已发布考试的学期与轮次，待考课程置顶显示「今天 / 明天 / N 天后」倒计时，自动去重三段考场地点并妥善处理脱敏座位号。

### ⚡ 宿舍电费（生活 → 宿舍电费）
- **登录查询**：直连学校缴费一卡通，输入宿舍号即可查询宿舍剩余电量，支持打开时静默刷新。
- **免登录公共查询**：不想登录一卡通时，可在「缴费一卡通 → 免登录」里直接查询剩余电量（该模式仅支持手动刷新）。
- **电量变化提示**：每次查询成功后与上一次结果对比，在电量右下方显示本次的变化量。
- **近 7 天电量趋势**：可展开查看近 7 天电量变化折线图。

### 👤 账号与设置
- **双账号独立管理**：教务系统与趣智校园账号互不阻塞，均在「我的」页独立登录/退出；支持记住教务密码与星环粒子登录动画。
- **我的页全局搜索**：搜索栏覆盖整个「我的」页，支持历史记录、模糊匹配、蓝色高亮与结果自动滚动跳转。
- **学生等级卡与头像抠图**：按教务信息生成 Lv1–Lv3 3D 金属学生等级卡，支持陀螺仪倾斜与学期进度；可自定义静态/动图头像，并用内置 MobileSAM ONNX 模型在机内完成智能抠图。
- **生日与节日祝福**：生日当天与 8 个节日弹出专属祝福卡片。
- **关于与隐私**：「关于上了个学」内提供功能介绍（历史更新说明）、隐私说明与「为 App 点颗星」。

### 🫧 界面体验与实用工具
- **Mochi 界面与液态玻璃交互**：接入 Mochi Compose 组件体系重做按钮、弹窗、输入框、分段控件与导航样式，并基于 Mochi Compose 的液态玻璃材质实现悬浮液态玻璃胶囊底栏、圆形玻璃导航按钮与自定义玻璃浮窗菜单（Android 10–11 自动平滑降级磨砂玻璃），默认启用设备最高刷新率（支持 120Hz）。
- **应用内更新与脱敏日志**：在「我的 → 关于上了个学」中检测 GitHub Releases / 国内 OSS 双通道新版本，支持直接下载 APK 并调起系统安装；运行日志仅保留当前进程内最近 400 条脱敏记录，支持一键导出 `.wtslog` 分享排查问题，清空日志前二次确认。

---

## 🗺️ 架构与源码地图

```mermaid
flowchart LR
    App["MainActivity\n(MainApp · 3 Tabs)"]
    App --> T1["Tab 1 · 课表\nTimetableScreen"]
    App --> T2["Tab 2 · 生活\nLifeScreen"]
    App --> T3["Tab 3 · 我的\nMineScreens"]

    T2 --> Wash["洗刷刷（趣智校园第三方）\nShowerScreens / SpendingTrendScreen"]
    T2 --> Grades["学业成绩\nAcademicScreens"]
    T2 --> Exams["考试安排\nAcademicScreens"]

    T1 & Grades & Exams --> Academic["academic/\nJwxtClient (共享会话)\nJwxtParser / GradesParser / ExamsParser"]
    Wash --> Shower["shower/\nShowerBleController (按需扫描)\nShowerApiClient · ShowerSession · ForegroundService"]

    Academic -. SharedPreferences + Exact Alarm .-> Widget["widget/\nCourseGlanceWidget + CourseWidgetScheduler"]
```

| 目录 | 职责 |
| :--- | :--- |
| `app/src/main/java/.../academic/` | 本校教务直连客户端 `JwxtClient`（DES+MD5 认证与共享 Cookie 会话）、课表/成绩/考试三大解析器、`PeriodSchedule` 与 `AcademicStore` |
| `app/src/main/java/.../shower/` | 趣智校园第三方客户端业务层：`ShowerSigner`（嵌套 MD5 + AES-128-ECB）、`BleFrame`、`ShowerBleController`、`ShowerApiClient`、`ShowerSession`、`ShowerForegroundService`、`SpendingAnalytics` |
| `app/src/main/java/.../ui/` | Jetpack Compose 界面层：液态玻璃主题与组件（`Theme` / `MainApp`）以及课表、生活、洗刷刷、成绩、考试、我的等页面 |
| `app/src/main/java/.../widget/` | Jetpack Glance 课程表小组件 `CourseGlanceWidget` 与 `RTC_WAKEUP` 精确闹钟调度器 `CourseWidgetScheduler` |
| `app/src/main/java/.../core/` | Android Keystore AES-GCM 加密存储 `SecurePrefs`、进程级脱敏日志 `AppLog`、GitHub Releases 应用内更新 `GitHubUpdater` |
| `app/src/test/java/.../academic/` | 纯 JVM 单元测试（DES 加密、课表/成绩/考试解析器验证） |

---

## 🔒 隐私与数据存储

| 数据类型 | 存储位置 | 说明 |
| :--- | :--- | :--- |
| 教务系统学号/密码、趣智校园凭证 | **Android Keystore（AES-GCM 256）** | 仅加密保存在本机，直连教务与趣智官方接口，不经过任何第三方中转 |
| 课表、学业成绩、考试安排、偏好设置 | **应用私有 SharedPreferences** | 本地缓存，退出对应账号时自动清空 |
| 运行日志 | **进程内存缓冲（上限 400 条）** | 自动脱敏手机号、Token、签名与密码；重启应用即重置，仅在手动导出 `.wtslog` 时生成临时分享文件 |

---

## 📥 安装与构建

### 方式一：下载 Release APK 直接安装（推荐）

1. 前往 [**GitHub Releases**](https://github.com/TTanDev/went-to-school-android/releases/latest) 下载最新的 `WentToSchool-x.x.x.apk` 安装。
2. 后续新版本可直接在 App 内 **「我的 → 版本 → 检查更新」** 一键下载并调起系统覆盖安装。

### 方式二：从源码编译（JDK 17 / Android SDK 36）

```bash
git clone https://github.com/TTanDev/went-to-school-android.git
cd went-to-school-android

# 运行本地单元测试
./gradlew testDebugUnitTest --no-daemon

# 构建 Debug APK
./gradlew assembleDebug --no-daemon

# 构建签名 Release APK（需在根目录配置 keystore.properties 与本地 .jks 证书）
./gradlew assembleRelease --no-daemon
```

---

## ❓ 常见问题

<details>
<summary><strong>为什么桌面小组件有时没有准点刷新？</strong></summary>

应用已内置精确闹钟按上下课时间点刷新；若在部分国产 ROM（如 OriginOS / ColorOS / HyperOS）上被系统休眠拦截，建议在系统设置中允许本应用的**自启动**或关闭**后台省电限制**。

</details>

<details>
<summary><strong>蓝牙水表会不会在后台一直扫描耗电？</strong></summary>

不会。App 启动及查看课表、成绩时完全不触发蓝牙扫描；仅在进入「生活 → 洗刷刷 → 使用设备」或手动点击刷新时扫描 7 秒并自动停止。

</details>

<details>
<summary><strong>应用内检查更新下载后无法安装怎么办？</strong></summary>

首次通过应用内更新安装时，系统会提示开启「允许安装未知来源应用」权限，授权后即可正常覆盖安装。

</details>

---

## 🙏 致谢与声明

- 校园洗浴模块「洗刷刷」（趣智校园第三方客户端）源于并致谢开源项目 [**`yehu-imei/linyu`**](https://github.com/yehu-imei/linyu) 与 [**`yehu-imei/linyu-ios`**](https://github.com/yehu-imei/linyu-ios)（MIT License），衷心感谢上游作者的开源贡献。
- 登录星环粒子动画参考开源项目 [**`ngocdevv/icloud-sign-in-animation`**](https://github.com/ngocdevv/icloud-sign-in-animation)（MIT License）。
- 界面组件与液态玻璃材质基于开源库 [**`feice11/mochi-compose`**](https://github.com/feice11/mochi-compose)（Apache License 2.0）。
- iOS 原生版本：[**GitHub**](https://github.com/TTanDev/went-to-school-ios) · [**Gitee（国内镜像）**](https://gitee.com/TTan-Dev/went-to-school-ios)。
- 内置的「免登录公共查询」使用的是作者自费自建、面向全体同学公开使用的无门槛查询端点，查询额度由全校共享。请不要恶意攻击或高频刷取接口——手下留情，让同学们的生活更便利。
- 本项目为学生自用第三方客户端，与广西制造工程职业技术学院官方及趣智校园官方无任何隶属关系。

<div align="right">

[⬆ 回到顶部](#上了个学--wenttoschool-android)

</div>
