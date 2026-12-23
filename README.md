# 重科课表 (CQUST Schedule Miuix)

专为重庆科技大学学生打造的跨平台课表应用（Android + iOS），基于 Kotlin Multiplatform (KMP)、Compose Multiplatform 与小米 HyperOS / Miuix 设计风格构建。

## 核心特性

- **教务极速同步**：支持统一身份认证（CAS）与校外 WebVPN 隧道直连，一键同步理论课表、集中实践/实验排课、考试安排与课程成绩（支持多培养项目/微专业合并）；
- **考试与成绩总览**：课程总览页集成考试周次映射、座位号展示、标考/非标标记，以及学期 GPA 汇总与成绩分项；
- **HyperOS / Miuix 设计**：遵循 Miuix 视觉规范，支持自定义壁纸裁剪与暗度调节、16 色课程调色板与卡片不透明度微调；
- **课堂提醒与自动化**：课前横幅通知提醒（Android 精确闹钟 / iOS 7 天滑动窗口本地通知），Android 端支持课中自动静音 / 勿扰模式（DND）与下课恢复；
- **日历、微件与调课**：支持系统独立日历同步、桌面快捷课表微件、课程移动/调换/停课与记录还原，以及校内教学楼地图步行导航；
- **纯净安全**：无广告、无推广，账号凭据经 AndroidKeyStore / iOS Keychain 加密存储于本地设备。

## 技术栈

- **跨平台架构**：Kotlin Multiplatform (`shared` + `app` + `iosApp`)，JDK 21
- **界面架构**：Compose Multiplatform + [Miuix](https://github.com/miuix-kotlin/miuix)
- **数据持久化**：Room KMP (v4) + DataStore Preferences
- **网络与依赖注入**：Ktor (Android / Darwin 引擎) + Koin
- **后台与系统能力**：WorkManager（Android）、`UNUserNotificationCenter`（iOS）
- **目标平台**：Android (`arm64-v8a`，minSdk 31) / iOS (SwiftUI 宿主 + `ComposeApp` Framework)

> **校区适配说明**：目前教室地点解析与楼栋映射已覆盖 **虎溪校区** 及 **金凤校区北区**（`CourseLocationFormatter.kt`）；未匹配到的地点保持教务原始文本，欢迎继续提交 PR 补充。

## 许可协议

本项目源码公开，仅限**个人学习、研究与非商业用途**，禁止任何形式的商业使用、收费分发或闭源转卖。
采用 [PolyForm Noncommercial License 1.0.0](https://polyformproject.org/licenses/noncommercial/1.0.0/)：

```text
Required Notice: Copyright 2026 yuexps (https://github.com/yuexps/cqust-schedule-miuix)
```

## 免责声明

- **非官方声明**：本项目为个人开源学习交流项目，非重庆科技大学官方发布应用，亦不代表学校任何立场。
- **无自建后端**：本项目无任何自建服务器，不收集、不存储、不上传任何学号、密码或课表数据；所有请求均由用户设备直接发往学校官方接口，凭据仅加密保存在用户本地设备，请妥善保管个人统一身份认证账号与密码。
- **数据准确性**：因教务系统页面变更、网络波动或解析误差导致的课表/考试/成绩显示异常，均以学校教务处官方通知为准，因使用本工具产生的漏课、迟到、错过考试等后果由使用者自行承担。
- **合规使用与下架配合**：严禁将本工具用于高频请求、批量爬取、攻击教务系统或任何商业用途。如学校相关部门或权利人认为本项目存在不妥，请通过 GitHub Issues 或交流群联系作者，作者将第一时间配合调整或下架。
