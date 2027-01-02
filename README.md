# 重科课表 (CQUST Schedule Miuix)

专为重庆科技大学学生打造的跨平台课表应用（Android + iOS），基于 Kotlin Multiplatform (KMP)、Compose Multiplatform 与 Miuix 构建，并采用荣耀 MagicOS 风格的晨雾蓝主题。

## 核心特性

- **教务极速同步**：支持统一身份认证（CAS、含图形验证码弹窗）与校外 WebVPN 隧道直连，并行化同步理论课表、集中实践/实验排课、考试安排与课程成绩（支持多培养项目/微专业合并）；
- **考试、成绩与搜索**：课程总览页集成课程搜索、考试周次映射、座位号展示、标考/非标标记，以及学期 GPA 汇总与成绩分项；
- **MagicOS 风格主题**：以荣耀蓝为强调色，提供晨雾蓝 / 深空墨蓝双主题；统一的雾面渐变画布、24–28dp 圆角卡片、悬浮胶囊顶栏、半透明圆形操作按钮与胶囊主按钮；课表采用当日蓝色日期胶囊、粉彩课程卡片与彩色顶边，设置页采用账号渐变卡与彩色图标徽章。可在「个性化设置 → 主题风格」中切换 **MagicOS 晨雾** 与 **HyperOS 经典**：新主题从下方约 19dp 处上移到位并由半透明淡入（约 420ms），字体与卡片排版自然过渡；快速连续切换会从当前进度继续收拢，不叠加多层界面，最后一次选择自动保存；经典风格恢复原生 Miuix 配色、玻璃顶栏、纯色课程卡片与经典设置卡片。基于 Miuix 保留玻璃 / 纯色两档材质、全屏课表外观编辑器（草稿实时预览、网格虚线开关）、自定义壁纸库（最多 5 张）、原创校园涂鸦预置壁纸、16 色课程调色板与卡片不透明度微调；
- **双端桌面小组件**：Android 提供今日课程（4×2）、今明课程（4×2）极简柔白小组件，iOS 提供 `CourseWidget` Extension，同节次课程合并展示；
- **课堂提醒与自动化**：课前横幅通知提醒（Android 精确闹钟 / iOS 7 天滑动窗口本地通知与前台通知展示），Android 端支持课中自动静音 / 勿扰模式（DND）与下课恢复；
- **日历、调课与导航**：支持系统独立日历同步、课程移动/调换/停课与记录还原、校内教学楼地图步行导航，以及统一诊断日志查看/分享；
- **纯净安全**：无广告、无推广，账号凭据经 AndroidKeyStore / iOS Keychain 加密存储于本地设备。

## MagicOS 主题预览

| 课表 · 浅色 | 课表 · 深色 |
| --- | --- |
| ![MagicOS 课表浅色主题](docs/screenshots/magic-os-schedule-light.png) | ![MagicOS 课表深色主题](docs/screenshots/magic-os-schedule-dark.png) |
| 设置 · 浅色 | 课程总览 · 浅色 |
| ![MagicOS 设置页](docs/screenshots/magic-os-settings-light.png) | ![MagicOS 课程总览页](docs/screenshots/magic-os-overview-light.png) |
| 教务登录 · 浅色 | 个性化 · 浅色 |
| ![MagicOS 登录页](docs/screenshots/magic-os-login-light.png) | ![MagicOS 个性化页](docs/screenshots/magic-os-personalization-light.png) |

## 技术栈

- **跨平台架构**：Kotlin Multiplatform (`shared` + `app` + `iosApp`)，JDK 21
- **界面架构**：Compose Multiplatform + [Miuix](https://github.com/miuix-kotlin/miuix)（`miuix-glass` / `miuix-material` / `miuix-icons-symbol`）
- **数据持久化**：Room KMP (v4) + DataStore Preferences
- **网络与依赖注入**：Ktor (Android / Darwin 引擎) + Koin
- **后台与系统能力**：WorkManager（Android）、`UNUserNotificationCenter` / WidgetKit（iOS）
- **目标平台**：Android (`minSdk 33` / Android 13+，提供 `arm64-v8a` / `x86_64` 双包) / iOS (SwiftUI 宿主 + `ComposeApp` Framework，提供纯净自签版与含小组件版双 IPA)

> **校区适配说明**：目前教室地点解析与楼栋映射已覆盖 **虎溪校区** 及 **金凤校区北区**（`CourseLocationFormatter.kt`）；未匹配到的地点保持教务原始文本，欢迎继续提交 PR 补充。

## 下载与官网

- **项目官网**：<https://cqust.msfxp.top/>
- **发布渠道**：[GitHub Releases](https://github.com/yuexps/cqust-schedule-miuix/releases/latest) · [Gitee 镜像](https://gitee.com/yuexps/cqust-schedule-miuix/releases/latest)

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
