# 技术架构

- 最后校验：2026-12-02

## 技术栈与版本

| 层 | 选型 | 版本 | 备注 |
|---|---|---|---|
| 语言 | Kotlin | 2.4.21 | JVM 目标 21 |
| 界面 | Jetpack Compose、Material 3 | BOM 2026.11.01 | 七纸舞台、桌面槽位、纸张移动动画和级联编辑 |
| 本地存储 | JSON 文件 | kotlinx.serialization 1.13.0 | 临时文件同步后原子替换 |
| 异步 | Kotlin 协程 | 随依赖传递 | Repository 使用 `Mutex` 串行写入；同步控制器使用应用级协程与互斥锁 |
| 数据库 | 空 | — | 当前没有引入 Room |
| 局域网同步 | OkHttp（HTTP/SSE）、NsdManager、WifiManager.MulticastLock | 复用 OkHttp | 明文 HTTP 仅用于可信局域网；v3 协议契约见 interfaces.md |

## 分层与模块

界面层负责展示与输入，`TaskViewModel` 合并当前纸张、任务、数量和搜索状态，`TaskRepository` 负责任务状态和写入顺序（启用同步时先写发件箱再写任务表），`TaskStorage` 负责 JSON 文件读写，`TaskQueries` 负责筛选与排序。局域网同步由 `SyncClientController` 统一负责，只上传发件箱并按主机响应确认；界面只通过 `SyncViewModel` 读取运行时状态并触发连接、配对和同步动作。

## 目录结构

| 目录 | 职责 | 不该放什么 |
|---|---|---|
| `app/src/main/java/com/easytodo/wang/data/` | 任务、发件箱、关系、设置、通知、AI 配置、画布布局、重复计算和节假日日历 | Compose 界面代码 |
| `app/src/main/java/com/easytodo/wang/data/widget/` | 桌面小组件的任务选择、排序、步骤序号和添加表单纯函数 | RemoteViews 或 Compose 界面代码 |
| `app/src/main/java/com/easytodo/wang/widget/` | 桌面小组件 Provider、RemoteViews 构建、刷新/完成广播和添加弹窗 | 直接读写任务、设置或通知文件 |
| `app/src/main/java/com/easytodo/wang/notifications/` | 闹钟调度、后台补救、系统通知投递、通知动作和有效性校验 | 直接读写任务或通知 JSON |
| `app/src/main/java/com/easytodo/wang/sync/` | 局域网同步客户端：发现、配对、HTTP/SSE、心跳、发件箱对账、重试与前台服务 | Compose 界面；直接读写任务文件 |
| `app/src/main/java/com/easytodo/wang/ui/` | ViewModel、纸堆舞台、设置、AI 配置、通知、编辑页面和程序化主题 | 直接读写任务、设置或通知文件 |
| `app/src/main/java/com/easytodo/wang/` | Activity 与应用入口 | 任务业务规则 |
| `app/src/main/res/` | 字符串、主题、图标与备份规则 | 业务数据 |
| `app/src/test/` | 数据层与状态逻辑单元测试 | Android 仪器测试 |
| `app/src/androidTest/` | Compose UI 交互测试 | 需要设备或模拟器 |

## 关键第三方库

| 库 | 用途 | 引入原因（一句话） | 注意事项 |
|---|---|---|---|
| kotlinx.serialization | 任务、设置与通知 JSON 编解码 | 与现有 Kotlin 技术栈一致 | 字段变更需保持旧文件可读 |
| OkHttp | 节假日、AI 模型请求与局域网同步 | 复用项目现有网络依赖 | 节假日 10 秒、模型列表 15 秒、任务生成 30 秒超时；同步 API 20 秒、SSE 不设读超时；契约见 interfaces.md |
| WorkManager | 每 15 分钟补救扫描和重排闹钟 | 复用项目现有后台任务依赖 | 周期间隔受系统后台策略影响，不保证固定时刻 |
| Jetpack Compose | 安卓界面 | 项目基线已启用 | 页面统一使用 Material 3 |
| Material Icons Core | 界面图标 | 提供返回、搜索、添加和删除图标 | 当前只使用核心图标 |
| Compose Canvas | 程序化木纹、纸张、白板点阵和展开图标 | 复刻桌面端规则且无需图片库 | 噪点使用固定种子位图平铺 |
| Hilt | 依赖注入 | 项目基线已启用 | 当前业务尚未接入 |

## 配置与环境变量

| 变量 | 含义 | 默认值 | 必填 |
|---|---|---|---|
| 空 | 当前版本不读取环境变量 | — | 否 |

## 编码约定

- 命名规范：Kotlin 类型使用大驼峰，函数和变量使用小驼峰。
- 分层规则：界面不得直接读写任务文件，必须通过 Repository。
- 错误处理：外部存储损坏时保留损坏文件备份并回到空列表。
- 日志规范：当前没有业务日志；不得记录任务正文等用户数据。
- 测试规范：数据层使用内存存储和临时目录测试；Compose UI 测试覆盖纸张级联、中文输入、设置页、日历翻月、详情提醒/重复选择、画布放置、拖动、选择和展开；通知测试覆盖来源键、 dismissal、条件动作和系统通知展示；桌面小组件使用纯函数测试覆盖今日/一周任务选择、排序、步骤序号、截断计数和中文时间自动填充；同步字段映射使用纯函数测试覆盖任务 DTO、TimeSpan 与 ISO 解析。
- 技术红线：任务写入必须串行执行，启用同步时先写发件箱再写任务表；同步结果必须经 `TaskRepository.applySyncResponse` 写入并保留远端 `updatedAt`；远端应用不得产生发件箱操作。
- 网络边界：任务、设置和通知默认不上传；启用局域网同步后仅待办任务上传到用户自己的 Windows 主机；日历访问节假日 API，用户主动使用 AI 拆解时向配置的服务商发送标题和细节，失败不得绕过 Repository 写路径。

## 与规则、理由、坑点的边界

模块间隐性依赖、历史决策与坑点见 [map](map.md)；硬约束见 [invariants](invariants.md)；功能归属见 [file-map](file-map.md)。
