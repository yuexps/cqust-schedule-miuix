# 项目智能体规范 (AGENTS.md)

## 1. Windows 开发环境规则
- **换行符**：Windows 脚本（`.bat`、`.cmd`、`.ps1`、本地自动化脚本）统一使用 **CRLF**；Kotlin、Gradle、资源文件保持跨平台标准换行。
- **编码**：Windows 控制台输出保持 UTF-8（CMD 用 `chcp 65001`；PowerShell 设置输出流编码）；Python 入口配置 `sys.stdout.reconfigure(encoding='utf-8')`。
- **PowerShell**：本环境使用 PowerShell 7，所有命令必须用 `pwsh` 执行，禁止 `powershell.exe`。

## 2. 语言与注释规范
- **语言要求**：所有回复、思考过程、分析文档及任务清单均须使用中文。
- **注释核心准则**：
  - **功能直述**：仅注释代码的核心功能与业务用途，直接说明“这段代码实现什么功能”；
  - **简洁高效**：短小精悍，杜绝长篇大论、解释动机或无意义赘述；
  - **按需添加**：在关键函数、核心逻辑或数据处理处添加简明功能注释即可；
  - **反直觉红线**：仅对平台限制、竞态安全、数据兼容、动效宿主等“不写易改坏”的约束，用极短单句标明，避免使用冗长括号解释。

## 3. 代码规范
- 最小实现，遵循 KISS、YAGNI；只做当前需求。
- 单一职责；函数建议 ≤ 50 行，嵌套 ≤ 3 层，参数 ≤ 4 个。
- 禁止：无意义函数、未使用代码、过度设计、复制粘贴、魔法值、空异常、模糊命名。
- 命名：变量用名词，函数用动词，布尔用 `is/has/can/should`。
- 纯逻辑与 IO、网络、文件、UI 分离；资源必须释放。
- 外部输入必须校验；不硬编码密钥；日志分级且不泄露敏感信息。
- 所有运行时日志必须统一通过 `AppLogger`（`shared/src/commonMain/.../util/AppLogger.kt`）输出，严禁直接调用 `Log.*` 或 `println`（仅平台初始化 `platformPrinter` 桥接除外），且严禁记录学号、密码、Cookie、Token、验证码及 HTML 正文。
- 性能优化必须有依据，优先保证正确、清晰。

## 4. UI 与组件规范 (Miuix / HyperOS)
- 遵循小米 HyperOS / Miuix 设计语言规范；
- 避免卡片多重嵌套（Card 套 Card），优先平铺 Miuix 原生圆角控件；
- 保持表单层次分明、操作按钮与辅助声明主次清晰；
- 可使用miuix技能，如需深入用法可查文档：docs/muix；

## 5. 字符串资源规范 (strings.xml)
- **严禁硬编码文本**：所有面向用户的 UI 文本（页面标题、按钮文字、偏好设置项、弹窗提示、占位文案、Snackbar 等）必须全部定义在 `app/src/main/res/values/strings.xml` 中；
- **引用方式**：Compose 中统一使用 `androidx.compose.ui.res.stringResource(R.string.xxx)` 引用，非 Composable 逻辑中使用 `context.getString(R.string.xxx)`。

## 6. 项目模块与架构导航
- 全模块文件功能简要说明与快速定位索引详见：[docs/PROJECT_STRUCTURE.md](docs/PROJECT_STRUCTURE.md)；
- 新智能体或进行复杂重构时，优先查阅该文件以快速定位核心业务分层与文件职责；
- 模块发生重大变更后，应更新维护 [PROJECT_STRUCTURE.md](docs/PROJECT_STRUCTURE.md) 文件。


