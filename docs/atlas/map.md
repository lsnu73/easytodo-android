# 隐性依赖与模块拓扑

> 只记「改 A 会牵连谁」的认知型依赖；技术栈、目录职责、分层图归 [architecture](architecture.md)。缺信息留空或标 ?，禁编造。

## 模块

### 任务数据模块  `app/src/main/java/com/easytodo/wang/data/`

- 职责：保存任务状态，提供新增、编辑、完成、删除、恢复和查询能力；启用同步时维护持久化发件箱。
- 对外暴露：`TaskRepository.tasks`、挂起操作函数、发件箱信号与发件箱读写/确认函数。
- 关键依赖：界面 → `TaskRepository` → `TaskStorage`；启用同步时 `TaskRepository` 先写 `TaskOutbox` 再写任务表；`TaskQueries` 依赖 `TodoTask` 的完成与删除时间戳。
- 代码索引：见 [本地任务管理](features/本地任务管理/README.md)
- 易错点：修改 `TodoTask` 字段时必须同时检查 JSON 兼容性和查询排序；只改界面状态不经过 Repository 会绕过持久化和发件箱；远端写入不得走本地写路径，否则会形成回声（INV-021、INV-023）。
- 重复删除依赖：滚动实例模型下，仅删本次调用 `skipOccurrence`，仅删未来调用 `stopRecurrence`，全部删除调用 `deleteTask`（INV-028）；界面不能把三种范围都接到整条删除。
- 完成记录依赖：完成重复任务必须同时推进实例并留下完成记录（INV-040），完成记录是普通已完成任务，因此已完成筛选、搜索结果、画布选卡列表和同步发件箱都会多出一条任务；只推进不留记录会让当日纸、“今天”纸已完成分组和过去日期小点漏掉这次完成。见 [重复任务完成另存完成记录](features/本地任务管理/decisions/重复任务完成另存完成记录.md)。

### 任务界面模块  `app/src/main/java/com/easytodo/wang/ui/`

- 职责：展示七纸舞台、任务列表、搜索、回收站和级联编辑纸。
- 对外暴露：`EasyTodoApp`、`PaperPileScreen` 与 `TaskEditorScreen`。
- 关键依赖：Compose 页面 → `TaskViewModel` → `TaskRepository`；`PaperView` 顺序同时影响槽位、筛选映射和数量统计；`SettingsSection` 顺序同时影响设置卷下方槽位、档案号和设置搜索结果顺序；顶栏同步图标 → `SyncViewModel.syncNow()`。
- 代码索引：见 [纸堆舞台与窄屏排列](features/纸堆舞台与窄屏排列/README.md)
- 决策依据：见 [手机端复刻桌面纸张布局](features/纸堆舞台与窄屏排列/decisions/手机端复刻桌面纸张布局.md)
- 易错点：新增纸张时必须同步修改 `PaperView`、ViewModel 数量统计和舞台槽位；编辑纸必须通过 ViewModel 保存，不能直接访问存储；当日纸的时间芯片使用 `timeOnly`，其他视图不得跟着去掉日期。
- 级联依赖：`TaskScreens` 的时间线任务与编辑任务决定 `PaperPileStage` 的纸张数量、左侧让位和返回顺序；新增层级或关闭入口时必须同时更新 `closeTopPaper`、右滑和系统返回。
- 日历依赖：`CalendarPaper` 在 `TaskPaperContent` 中提前返回，不使用普通任务纸的 `TaskPaperHeader`；修改公共标题栏不会改变日历标题。过去日期任务点依赖 `TaskQueries.pastCalendarTasksByDay` 与 `TaskUiState.allTasks`，修改 `tasksOnDate` 或日历传入的任务集合时必须同步检查过去日期小点与当日纸。
- 视觉依赖：`TaskScreens` 与 `TaskEditorScreen` 共用 `PaperVisuals`；修改横格间距时必须同步检查任务行高，修改色板时必须同时检查木桌和纸面控件的对比度。普通任务纸页眉、列表、当日纸与纸面装订线共用 `PaperBindingLineX`，修改装订线位置时必须同步更新 `PaperPunchHoleX` 与上述边距，否则正文与装订线错位。回收站不走 `PaperSheet`，而由 `PaperPileStage` 单独选择 `DamagedPaperSheet`；修改纸面外壳时两处都要检查。回收站页眉与列表共用 `TrashContentStart`，只改其中一处会造成标题与任务行错位。见 [回收站纸面改用破损素纸](features/木纹桌面与活页纸外观/decisions/回收站纸面改用破损素纸.md)。
- 任务芯片依赖：`TaskListPresentation.chips` 输出 `TaskChipKind`，`TaskRow` 负责宽度测量、紧凑切换和底色文字色映射；新增芯片类型时必须同时更新类型枚举、`chips`、`chipBackground`、`chipContentColor` 和紧凑标签映射，否则新芯片会共用默认配色或无法缩写。见 [任务芯片按标题宽度切换紧凑标签](features/手机端任务列表与编辑/decisions/任务芯片按标题宽度切换紧凑标签.md)。
- 输入法依赖：`MainActivity` 在 `AndroidManifest.xml` 配置 `adjustResize`，`PaperPileStage` 只按 IME 与导航栏高度差缩短 `editor-paper`；不要给 Scaffold 根容器或 `TaskEditorScreen` 滚动列补 `imePadding`，否则整页被上挤触动 INV-039。
- 解析依赖：`TaskEditorScreen` 使用 `NaturalTimeParser` 清理标题，并依据 `ParsedSegment` 在标题输入框内高亮识别片段；保存路径必须同时写入 `TodoTask` 的时间、提醒和重复字段，不能只更新界面状态。
- 高亮依赖：`ParsedSegment` 保存的是原始输入下标，`splitParsedText` 按此切片；高亮通过 `VisualTransformation` 实现且输出文本与输入长度一致。若改成插入标记、改写文字或在清理文本上重新查找，必须同时替换 `OffsetMapping`，否则光标与输入法组合会错位。见 [编辑标题就地高亮识别片段](features/中文时间解析/decisions/编辑标题就地高亮识别片段.md)。
- 选项弹窗依赖：提醒和重复选择共用 `PaperOptionDialog`，与 `PaperConfirmDialog` 共用 `PaperDialogAction` 与 `PaperDialogButton`；修改按钮样式会同时影响确认与选项弹窗，新增弹窗类型时先判断能否复用现有纸面结构。见 [编辑纸选项弹窗复用纸面样式](features/手机端任务列表与编辑/decisions/编辑纸选项弹窗复用纸面样式.md)。
- 草稿依赖：`TaskEditorScreen` 必须持续上推 `TaskEditorDraft`，舞台的所有关闭入口统一保存；新增关闭方式时不能绕过 `saveAndDismissEditor`。
- 关闭回调依赖：右滑、空白点击和切纸共用的 `closeTopPaper` 由 `pointerInput(Unit)` 长期持有，其读取的 `editorOpen`、`editorTask`、`timelineTask` 必须是 `rememberUpdatedState` 持有者，`editorDraft`、`selectedDate` 必须无 key；新增关闭路径状态时按 INV-014 检查，否则保存会被静默跳过。
- 时间线依赖：`TaskTimelineScreen` 的行序、父子边和前置边共同决定 `RailLayout` 的车道与交叉计数；时间线必须使用父任务优先的 `timelineFamily`，使用 `stepFamily` 会把父任务排到子步骤之后并让图道退化为单线。修改任一侧时必须同步检查图道和点击命中区域。时间线空白点击与画布模式外层右滑返回也是关联点：空白点击只能消费事件，不能关闭纸张；时间线画布必须停用纸堆外层右滑返回。
- 更新安装依赖：`SettingsScreen` 通过 `ApkUpdateDownloader` 使用 DownloadManager 把安装包下载到应用外部私有目录，再由 FileProvider 交给系统安装器。修改 FileProvider authority、`update_file_paths.xml` 中的 `Download/` 路径或 DownloadManager 的目标目录时，必须同时更新安装 URI 与下载记录，否则系统安装器读取文件失败；删除 `update_download` SharedPreferences、改变文件名规则或清理时机会让取消安装后的直接安装入口失效（INV-034、INV-035）。

### AI 配置与生成模块  `app/src/main/java/com/easytodo/wang/data/ai/`

- 职责：保存厂商配置、加密 API Key、请求模型列表和生成任务。
- 对外暴露：`AiConfigRepository.config` 与 `AiTaskGenerator.generate`。
- 关键依赖：设置页和生成器共用同一份配置；生成结果必须通过 `TaskRepository` 写入，本地降级也不能绕过。
- 代码索引：见 [AI任务生成](features/AI任务生成/README.md)
- 易错点：修改请求字段时必须同步检查传输专属字段保护和 `response_format` 降级；修改密钥存储方式时必须检查明文迁移和跨设备恢复限制；自定义参数必须原样发送（INV-027），多级路径写入不得丢失子字段。
- 提示词依赖：系统提示词与结构化 Schema 以电脑端 PromptBuilder.cs 为基础，两端必须同步修改；否则同一模型在手机和电脑上会返回不同字段结构。见 [AI提示词与电脑端保持一致](features/AI任务生成/decisions/AI提示词与电脑端保持一致.md)。手机端额外增加 `prerequisiteIndexes` 和禁止汇总父任务规则，属于有意分叉，见 [AI顺序任务改用前置链并禁止汇总父任务](features/AI任务生成/decisions/AI顺序任务改用前置链并禁止汇总父任务.md)。
- 提醒依赖：AI 返回的 `reminder` 枚举由 `AiTaskGenerator.toSyncReminder` 映射为 `ReminderRule`，缺省或未知值按“有截止时间则准时、无截止时间则不提醒”回落。修改默认提醒方式时必须同时改 Schema 枚举、提示词第 5 条和解析回落三处，否则模型输出与客户端行为会不一致（INV-038）。见 [AI拆解默认准时提醒](features/AI任务生成/decisions/AI拆解默认准时提醒.md)。

### 画布与任务关系模块  `app/src/main/java/com/easytodo/wang/ui/CanvasPaper.kt`

- 职责：展示任务卡片和关系，持久化画布布局。
- 对外暴露：`CanvasPaper` 的放置、连线、断开和移除回调。
- 关键依赖：画布关系通过 `TaskRelations` 校验后写入 `TaskRepository`；移除卡片只清理关系，不删除任务。
- 代码索引：见 [画布视图](features/画布视图/README.md)
- 易错点：新增关系边时必须同时更新校验、断开逻辑和移除卡片时的清理；布局字段变化需要保持 canvas-layout.json 兼容。
- 增量依赖：前置关系追加和删除必须走 Repository 的单条写路径，不能用旧快照整表覆盖，否则会丢失其他前置边。
- 新建任务依赖：`pendingTasks` 与仓库快照合并后才能立即校验、渲染和计算步骤族；Repository 发布后必须按 ID 清理 pending 状态。
- 步骤族范围：`scopeTaskIds` 决定步骤族画布的任务集合；`layoutStore=null` 表示只保留会话布局，不能误写全局 canvas-layout.json。
- 手势依赖：卡片与空白区域的手势必须分层。父容器消费卡片按下或抬手事件会导致拖拽、双击和空白长按失效；时间线画布的外层右滑返回必须在画布模式停用（INV-029）；修改手势时必须同步检查 INV-010、INV-029 和画布交互测试。

### 通知模块  `app/src/main/java/com/easytodo/wang/data/NotificationRepository.kt` 与 `app/src/main/java/com/easytodo/wang/notifications/`

- 职责：保存近 7 天通知，处理去重、已读状态和任务到期扫描，并通过 AlarmManager 与 WorkManager 发送系统通知；同时承载同步离线与通知被关闭的应用内提醒。
- 对外暴露：`NotificationRepository.notifications` 与发布、已读、清理操作；`ReminderScheduler` 负责任务闹钟重排。
- 关键依赖：`NotificationViewModel` 同时读取 `TaskRepository.tasks` 和 `NotificationRepository.notifications`；任务完成、修改或删除后必须重排闹钟并取消失效系统通知；`SyncService` 在同步停止重连或通知不可用时写入应用内通知。
- 代码索引：见 [通知中心](features/通知中心/README.md)
- 易错点：修改来源键规则时必须同步检查 INV-004；系统通知动作必须遵守 INV-011，清空和补投必须遵守 INV-012；当天到期通知必须等到截止时间才发布（INV-025）；通知小图标必须使用 24dp 单色填充剪影，不能只依赖描边（INV-026）；只改通知列表而不更新铃铛未读统计会造成入口状态不一致；Android 12+ 系统模板固定显示应用名，不能承诺完全隐藏。
- 投递依赖：`SystemNotificationDispatcher` 必须先按 ID 读取仓库最新通知，再检查前台抑制和任务有效性；发布函数返回的对象是旧快照，不能直接用于后续状态判断。
- 状态依赖：`MainActivity.onStart/onStop` 维护 `AppForeground`，前后台分流、前台未读角标和后台补投都依赖该状态；新增 Activity 或进程入口时要检查可见性是否完整。

### 桌面小组件模块  `app/src/main/java/com/easytodo/wang/widget/` 与 `app/src/main/java/com/easytodo/wang/data/widget/`

- 职责：在桌面显示今日与一周待办，支持添加、刷新和勾选完成。
- 对外暴露：`TodayWidgetProvider`、`WeekWidgetProvider`、`WidgetUpdater.updateAll` 与 `WidgetTaskModel` 纯函数。
- 关键依赖：`WidgetUpdater` 通过 `EasyTodoApplication` 单例访问 `TaskRepository`；`WidgetTaskModel` 依赖 `RecurrenceCalculator` 和 `TaskRelations.stepPosition`；`WidgetAddTaskDialog` → `WidgetAddTaskLogic` → `QuickTaskParser`。
- 代码索引：见 [桌面小组件](features/桌面小组件/README.md)
- 决策依据：见 [桌面小组件采用RemoteViews与透明弹窗](features/桌面小组件/decisions/桌面小组件采用RemoteViews与透明弹窗.md)
- 易错点：应用未启动时小组件必须先 `TaskRepository.load()` 再读写，否则会用空列表覆盖 tasks.json；勾选完成必须走 `completeTaskIfDueAt`（INV-011）；RemoteViews 不允许 `<View>` 等任意控件；完成按钮的 PendingIntent requestCode 必须包含任务实例时间，否则不同日期的同一重复任务会互相覆盖 extras。
- 同步依赖：`MainActivity` 收集 `TaskRepository.tasks` 刷新小组件；修改 Repository 的加载方式、写入串行化或状态发布方式时，必须同步检查小组件刷新是否仍然生效。
- 今日日期配色依赖：一周组件的 `widget_today` 同时用于实际列布局、`previewLayout` 和静态预览 PNG；修改今日日期颜色或布局时必须同时更新三处并重新生成两张预览 PNG，否则违反 INV-033。

### 局域网同步模块  `app/src/main/java/com/easytodo/wang/sync/`

- 职责：作为局域网同步客户端，完成发现、配对、SSE 长连接、心跳、发件箱上传与确认、失败重试和连接状态通知。
- 对外暴露：`SyncClientController.runtime` 与连接、配对、同步、发现、断开动作；`SyncService` 提供前台服务、状态通知和离线提醒。
- 关键依赖：控制器从 `TaskRepository` 读取发件箱，通过 `applySyncResponse` 写回权威结果；设置资料卷“待办同步”纸经 `SyncViewModel` 读取状态和触发动作；`SyncService` 同时依赖 `NotificationRepository` 写入离线/通知关闭提醒。
- 代码索引：见 [局域网同步](features/局域网同步/README.md)
- 决策依据：见 [安卓同步改为发件箱确认模型](features/局域网同步/decisions/安卓同步改为发件箱确认模型.md)、[同步前台通知保留常驻并提供状态](features/局域网同步/decisions/同步前台通知保留常驻并提供状态.md)、[桌面快捷方式使用透明跳板连接主机](features/局域网同步/decisions/桌面快捷方式使用透明跳板连接主机.md)
- 易错点：只允许同步 `TodoTask` 字段（INV-017）；应用远端任务必须保留其 `updatedAt`（INV-018）；不得记录 PIN、令牌或任务内容（INV-019）；手动断开后不得自动重连（INV-020）；本地写必须先发件箱后任务表（INV-021）；只能确认本次发送的操作（INV-022）；远端应用不得写发件箱（INV-023）；协议只接受 3（INV-024）；`targetSdk >= 28` 默认拦截明文 HTTP，同步依赖 Manifest 的 `usesCleartextTraffic`。
- 主机列表依赖：待办同步页的主机行由 `syncHostEntries` 合并已配对主机、最近连接过的主机、发现候选和手动添加地址；新增主机展示字段时必须同时更新 `SyncRuntimeState`、`refreshRuntime` 和该合并函数，否则已配对主机、最近主机与扫描结果会显示不一致。
- 最近主机与快捷方式依赖：最近主机列表同时供设置页、运行时状态和桌面快捷方式使用；配对成功与连接成功必须写入，清除配对或删除主机必须删除。主机列表保留最近主机，`hasStoredPairing` 决定该行点击“连接”是否免 PIN 重连；新增快捷方式或列表入口时要同时检查 `SyncRecentHosts` 去重、`SyncShortcuts` 标签、透明跳板与服务连接动作；已连接主机行不显示状态小字，离线或错误时用 `lastError` 或 `message` 替代地址。
- 任务下游依赖：同步写入通过 `TaskRepository` 发布到 `tasks`，界面、通知和桌面小组件仍依赖 `MainActivity` 的收集器刷新；后台应用远端任务后不会立即重排提醒或刷新小组件，这是已知限制。
- 协议依赖：任务 DTO 与 Windows `TodoTask` 契约绑定；协议版本 3 的请求/响应语义见 [interfaces](interfaces.md#局域网同步主机windows)。
- 通知依赖：前台服务通知不可移除；Android 12+ 系统模板的应用名不可由应用关闭，通知只能使用系统默认内容；通知被移除或权限关闭时只能写应用内提醒。最近任务隐藏由权限页设置控制（见 [最近任务隐藏改为可配置](features/设置资料卷/decisions/最近任务隐藏改为可配置.md)）。

### 版本号与发布模块  `scripts/release-version.mjs`、`gradle.properties`、`.github/workflows/release.yml`

- 职责：统一维护 `appVersionName` 与 `appVersionCode`，按需要创建 `v<版本>` 标签，并在推送标签后构建 Release APK。
- 对外暴露：版本脚本的命令行入口；CI 使用的 `--check <tag>` 一致性检查。
- 关键依赖：`gradle.properties` 是版本唯一数据源；Git 标签必须与版本文件一致；`.github/workflows/release.yml` 在构建前运行 `node scripts/release-version.mjs --check "$GITHUB_REF_NAME"`；关于页的检查更新读取 GitHub Releases，最新发布标签也必须遵循 `v<版本>` 命名。
- 代码索引：见 [getting-started](getting-started.md)、[设置资料卷](features/设置资料卷/README.md)、[interfaces](interfaces.md)
- 易错点：手动改 `appVersionName` 或 `appVersionCode` 会造成版本不同步；只打标签不提交版本文件会让 CI 的 `--check` 失败；标签格式必须是 `vX.Y.Z`，发布 APK 的 versionCode 与版本文件不一致时无法覆盖安装。
