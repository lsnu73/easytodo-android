# 文件 → 功能 反查表

> 只收有业务含义的源文件；生成物、测试、构建脚本、纯配置不收。一文件一行，主归属第二列，其余第三列。
> 功能目录用中文名、正文固定 README.md、链接与路径一致；单元格内避免半角 |，需要时用全角 ｜。

## 文件 → 功能 反查表

| 文件 | 主归属功能 | 次要归属 | 说明 |
|---|---|---|---|
| `app/src/main/java/com/easytodo/wang/data/TodoTask.kt` | [本地任务管理](features/本地任务管理/README.md) | 分步任务与依赖、通知中心 | 任务字段、提醒、延期、重复、父子与前置关系 |
| `app/src/main/java/com/easytodo/wang/data/TaskRepository.kt` | [本地任务管理](features/本地任务管理/README.md) | 分步任务与依赖、AI任务生成、通知中心、局域网同步 | 串行写入、先发件箱后任务表、启动补写、条件完成/延期、跳过当前实例、终止重复、前置增量更新、关系校验、级联删除/恢复、删除当前及后续步骤、AI 批量写入和同步结果应用 |
| `app/src/main/java/com/easytodo/wang/data/TaskOutbox.kt` | [本地任务管理](features/本地任务管理/README.md) | 局域网同步 | 待发操作的操作 ID、完整任务快照、入队时间与 JSON 原子持久化 |
| `app/src/main/java/com/easytodo/wang/data/TaskRelations.kt` | [分步任务与依赖](features/分步任务与依赖/README.md) | 本地任务管理、画布视图 | 阻塞判断、后续步骤、未完成阻塞项、步骤族、时间线父任务优先行序、循环、连线与修改时间冲突校验 |
| `app/src/main/java/com/easytodo/wang/data/RailLayout.kt` | [分步任务与依赖](features/分步任务与依赖/README.md) | — | 时间线正向边车道分配、交叉计数、3 轨道上限和超限降级 |
| `app/src/main/java/com/easytodo/wang/data/TaskListPresentation.kt` | [本地任务管理](features/本地任务管理/README.md) | 手机端任务列表与编辑、日历视图 | 列表分组、今天未完成/逾期/已完成分组顺序、阻塞过滤、带类型的任务芯片与紧凑标签；当日纸可只显示时间和拆分逾期 |
| `app/src/main/java/com/easytodo/wang/data/AiTaskDraft.kt` | [AI任务生成](features/AI任务生成/README.md) | 本地任务管理 | AI 主任务、一层步骤与前置任务的写入草稿 |
| `app/src/main/java/com/easytodo/wang/data/CanvasLayoutStore.kt` | [画布视图](features/画布视图/README.md) | — | 画布布局模型与 JSON 原子持久化 |
| `app/src/main/java/com/easytodo/wang/data/CanvasLayoutMath.kt` | [画布视图](features/画布视图/README.md) | 分步任务与依赖 | 响应式重置、自动缩放、视口空位查找和不重叠放置 |
| `app/src/main/java/com/easytodo/wang/data/TaskStorage.kt` | [本地任务管理](features/本地任务管理/README.md) | — | JSON 文件持久化与损坏备份 |
| `app/src/main/java/com/easytodo/wang/data/TaskQueries.kt` | [本地任务管理](features/本地任务管理/README.md) | 日历视图 | 筛选、搜索、排序、重复实例展开、逾期任务、当日纸任务合并和过去日历任务集合 |
| `app/src/main/java/com/easytodo/wang/data/RecurrenceCalculator.kt` | [本地任务管理](features/本地任务管理/README.md) | 日历视图 | 下一次发生、指定日匹配和区间展开 |
| `app/src/main/java/com/easytodo/wang/data/TaskCompletion.kt` | [本地任务管理](features/本地任务管理/README.md) | 日历视图、手机端任务列表与编辑 | 完成结果纯函数：普通任务就地写完成时间，重复任务返回推进后的任务与本次完成记录 |
| `app/src/main/java/com/easytodo/wang/data/holiday/HolidayCalendar.kt` | [日历视图](features/日历视图/README.md) | 本地任务管理 | 节假日状态、自动加载、手动刷新、缓存有效期和每日额度 |
| `app/src/main/java/com/easytodo/wang/data/holiday/HolidayApiClient.kt` | [日历视图](features/日历视图/README.md) | — | 节假日 API 请求、10 秒超时和响应解析 |
| `app/src/main/java/com/easytodo/wang/data/holiday/HolidayCache.kt` | [日历视图](features/日历视图/README.md) | — | 节假日缓存 JSON 原子读写与损坏降级 |
| `app/src/main/java/com/easytodo/wang/data/AppSettings.kt` | [设置资料卷](features/设置资料卷/README.md) | — | 即时通知、最近任务隐藏与动画档位 |
| `app/src/main/java/com/easytodo/wang/data/AppNotification.kt` | [通知中心](features/通知中心/README.md) | 局域网同步 | 通知类型（含同步离线）、动作、dismissal、系统投递状态、前台抑制和到期时间字段 |
| `app/src/main/java/com/easytodo/wang/data/NotificationRepository.kt` | [通知中心](features/通知中心/README.md) | — | 去重、已读、7 天清理、dismissal、单条删除、投递状态和前台抑制 |
| `app/src/main/java/com/easytodo/wang/data/NotificationStorage.kt` | [通知中心](features/通知中心/README.md) | — | 通知 JSON 持久化 |
| `app/src/main/java/com/easytodo/wang/notifications/ReminderSchedule.kt` | [通知中心](features/通知中心/README.md) | — | 提醒时间和闹钟计划纯函数 |
| `app/src/main/java/com/easytodo/wang/notifications/ReminderScheduler.kt` | [通知中心](features/通知中心/README.md) | — | 精确/近似闹钟、取消和任务登记 |
| `app/src/main/java/com/easytodo/wang/notifications/ReminderReceiver.kt` | [通知中心](features/通知中心/README.md) | — | 闹钟触发、当前任务校验和提醒发布 |
| `app/src/main/java/com/easytodo/wang/notifications/ReminderWorker.kt` | [通知中心](features/通知中心/README.md) | — | 15 分钟补救扫描和一次性重排 |
| `app/src/main/java/com/easytodo/wang/notifications/ReminderRescheduleReceiver.kt` | [通知中心](features/通知中心/README.md) | — | 开机、时间、时区和应用更新后重排 |
| `app/src/main/java/com/easytodo/wang/notifications/SystemNotificationDispatcher.kt` | [通知中心](features/通知中心/README.md) | — | 最新通知读取、按类型分流、有效性校验、渠道选择和补投 |
| `app/src/main/java/com/easytodo/wang/notifications/NotificationRouting.kt` | [通知中心](features/通知中心/README.md) | — | 判断某类通知是否使用系统弹窗（仅提醒类）的纯函数 |
| `app/src/main/java/com/easytodo/wang/notifications/SystemNotificationPresenter.kt` | [通知中心](features/通知中心/README.md) | — | 系统通知渠道、系统默认提醒内容、合成提示音、应用图标小图标、打开和动作 |
| `app/src/main/java/com/easytodo/wang/notifications/NotificationTone.kt` | [通知中心](features/通知中心/README.md) | — | 用 `ToneGenerator` 合成提醒提示音并控制最短播放间隔 |
| `app/src/main/java/com/easytodo/wang/notifications/NotificationActionReceiver.kt` | [通知中心](features/通知中心/README.md) | 本地任务管理 | 条件完成、条件延期、删除已处理提醒的应用内记录和旧通知取消 |
| `app/src/main/java/com/easytodo/wang/notifications/NotificationValidity.kt` | [通知中心](features/通知中心/README.md) | — | 到期通知类型选择、通知来源键、任务状态、日期有效性和失效任务通知筛选 |
| `app/src/main/java/com/easytodo/wang/data/SettingsRepository.kt` | [设置资料卷](features/设置资料卷/README.md) | — | 设置状态与串行更新 |
| `app/src/main/java/com/easytodo/wang/data/update/UpdateChecker.kt` | [设置资料卷](features/设置资料卷/README.md) | — | 查询 GitHub 最新发布、解析版本标签与 APK 资产、比较当前版本 |
| `app/src/main/java/com/easytodo/wang/data/update/ApkUpdateDownloader.kt` | [设置资料卷](features/设置资料卷/README.md) | — | DownloadManager 下载更新、进度查询、SHA-256 校验、FileProvider 安装与失败清理 |
| `app/src/main/java/com/easytodo/wang/data/update/UpdateDownloadStore.kt` | [设置资料卷](features/设置资料卷/README.md) | — | 持久化更新下载 ID、版本、文件名和校验状态，生成安装包文件名 |
| `app/src/main/java/com/easytodo/wang/data/SettingsStorage.kt` | [设置资料卷](features/设置资料卷/README.md) | — | 设置 JSON 持久化 |
| `app/src/main/java/com/easytodo/wang/data/ai/AiModels.kt` | [AI任务生成](features/AI任务生成/README.md) | — | 厂商、模型、参数、思考阶梯和内置模板 |
| `app/src/main/java/com/easytodo/wang/data/ai/AiConfigRepository.kt` | [AI任务生成](features/AI任务生成/README.md) | 设置资料卷 | 配置状态、明文迁移和串行持久化 |
| `app/src/main/java/com/easytodo/wang/data/ai/AiKeyCipher.kt` | [AI任务生成](features/AI任务生成/README.md) | — | Android Keystore AES-GCM 密钥加解密 |
| `app/src/main/java/com/easytodo/wang/data/ai/AiModelListClient.kt` | [AI任务生成](features/AI任务生成/README.md) | — | 模型列表、连接测试和鉴权 |
| `app/src/main/java/com/easytodo/wang/data/ai/AiRequestBodyComposer.kt` | [AI任务生成](features/AI任务生成/README.md) | — | 请求分层合并、多级参数路径、thinking 结构补齐、传输字段保护、`reminder`、`prerequisiteIndexes` 和禁止汇总父任务提示词 |
| `app/src/main/java/com/easytodo/wang/data/ai/AiTaskGenerator.kt` | [AI任务生成](features/AI任务生成/README.md) | 本地任务管理 | 标题/细节任一输入、生成请求、格式降级、错误摘要、reminder/recurrence 与前置下标解析、本地降级 |
| `app/src/main/java/com/easytodo/wang/EasyTodoApplication.kt` | [通知中心](features/通知中心/README.md) | 本地任务管理、日历视图、AI任务生成、画布视图、设置资料卷、局域网同步 | 装配通知渠道、Worker、调度器、投递器、失效任务通知删除、同步控制器和各 Repository |
| `app/src/main/java/com/easytodo/wang/MainActivity.kt` | [通知中心](features/通知中心/README.md) | 手机端任务列表与编辑、日历视图、AI任务生成、桌面小组件、局域网同步、设置资料卷 | 创建 ViewModel、处理系统通知/添加任务/打开同步设置意图、发布最近主机快捷方式、根页面、前后台状态、最近任务可见性、刷新小组件和启动同步前台服务 |
| `app/src/main/java/com/easytodo/wang/AppForeground.kt` | [通知中心](features/通知中心/README.md) | — | 保存当前进程是否有可见 Activity |
| `app/src/main/java/com/easytodo/wang/widget/WidgetProviders.kt` | [桌面小组件](features/桌面小组件/README.md) | — | 今日与一周 AppWidgetProvider、统一异步刷新 |
| `app/src/main/java/com/easytodo/wang/widget/WidgetUpdater.kt` | [桌面小组件](features/桌面小组件/README.md) | 本地任务管理 | RemoteViews 构建、一周今日日期颜色、PendingIntent 和全局刷新入口 |
| `app/src/main/java/com/easytodo/wang/widget/WidgetActionReceiver.kt` | [桌面小组件](features/桌面小组件/README.md) | 本地任务管理、通知中心 | 刷新、条件完成、日期/时间/时区变化处理 |
| `app/src/main/java/com/easytodo/wang/widget/WidgetAddTaskActivity.kt` | [桌面小组件](features/桌面小组件/README.md) | 本地任务管理 | 透明弹窗宿主、保存任务并重排提醒 |
| `app/src/main/java/com/easytodo/wang/widget/WidgetAddTaskDialog.kt` | [桌面小组件](features/桌面小组件/README.md) | 中文时间解析、本地任务管理 | 标题、细节、时间、提醒和重复表单 |
| `app/src/main/java/com/easytodo/wang/ui/TaskViewModel.kt` | [纸堆舞台与窄屏排列](features/纸堆舞台与窄屏排列/README.md) | 本地任务管理、AI任务生成、分步任务与依赖 | 合并纸张、任务、数量、搜索、AI 生成、重复任务与步骤删除范围和前置增量关系修改状态 |
| `app/src/main/java/com/easytodo/wang/ui/TaskScreens.kt` | [纸堆舞台与窄屏排列](features/纸堆舞台与窄屏排列/README.md) | 手机端任务列表与编辑、日历视图、AI任务生成、画布视图、局域网同步 | 管理纸堆、设置、通知、时间线、编辑纸、重复任务与步骤删除范围、时间冲突、前置增量关系回调、同步资料页接线与首页同步结果 |
| `app/src/main/java/com/easytodo/wang/ui/TaskTimelineScreen.kt` | [分步任务与依赖](features/分步任务与依赖/README.md) | 纸堆舞台与窄屏排列、手机端任务列表与编辑 | 父任务优先的 RailLayout 时间线、素色时间线纸、步骤族画布、断线保留节点、完成前置确认和节点详情入口 |
| `app/src/main/java/com/easytodo/wang/ui/FeedbackSnackbar.kt` | [纸堆舞台与窄屏排列](features/纸堆舞台与窄屏排列/README.md) | 手机端任务列表与编辑、AI任务生成 | 所有 Snackbar 统一定时 3 秒后消失 |
| `app/src/main/java/com/easytodo/wang/ui/PaperView.kt` | [纸堆舞台与窄屏排列](features/纸堆舞台与窄屏排列/README.md) | 木纹桌面与活页纸外观 | 七纸顺序、单字标题和筛选映射 |
| `app/src/main/java/com/easytodo/wang/ui/SettingsViewModel.kt` | [设置资料卷](features/设置资料卷/README.md) | — | 设置加载、更新和发布 |
| `app/src/main/java/com/easytodo/wang/ui/SettingsScreen.kt` | [设置资料卷](features/设置资料卷/README.md) | AI任务生成、通知中心、局域网同步 | 四卷顺序、档案号、槽位、表单、搜索、通知与后台权限、预览标签/四孔、屏幕下方提示浮层（与首页同步结果共用）、模型级联纸、版本检查更新、新版本确认弹窗、下载进度与安装入口 |
| `app/src/main/java/com/easytodo/wang/ui/SettingsAiDocument.kt` | [AI任务生成](features/AI任务生成/README.md) | 设置资料卷 | 厂商卡片、可获取/可用模型两个无边框列表、单行 API Key、高级设置和模型纸内容 |
| `app/src/main/java/com/easytodo/wang/ui/AiSettingsViewModel.kt` | [AI任务生成](features/AI任务生成/README.md) | 设置资料卷 | 配置编辑、连接测试和模型列表状态 |
| `app/src/main/java/com/easytodo/wang/ui/CanvasPaper.kt` | [画布视图](features/画布视图/README.md) | 纸堆舞台与窄屏排列、分步任务与依赖 | 卡片放置、选择、拖动、任意方向框选、关系连线、步骤族链、右下角图标工具组、新建任务即时连线和布局保存 |
| `app/src/main/java/com/easytodo/wang/ui/NotificationViewModel.kt` | [通知中心](features/通知中心/README.md) | 本地任务管理 | 任务变化扫描、每分钟提醒扫描、到期/逾期类型选择、清理同一任务的到期记录、未读统计、完成待办时删除通知和删除通知及其待办 |
| `app/src/main/java/com/easytodo/wang/ui/NotificationCenterScreen.kt` | [通知中心](features/通知中心/README.md) | 局域网同步 | 顶栏搜索、信封卡片列表、展开正文、完成待办/删除、同步离线通知的“同步设置”和清空 |
| `app/src/main/java/com/easytodo/wang/ui/NotificationPresentation.kt` | [通知中心](features/通知中心/README.md) | 局域网同步 | 通知类型到展示码、状态小字和色调的纯映射，信封两位序号 |
| `app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt` | [纸堆舞台与窄屏排列](features/纸堆舞台与窄屏排列/README.md) | 手机端任务列表与编辑、日历视图、画布视图、设置资料卷、木纹桌面与活页纸外观 | 七纸槽位、移动动画、连续搜索、顶栏同步图标与结果提示、任务行与紧凑芯片测量、重复任务与步骤删除范围、普通纸与回收站左移边距、当日纸与逾期分组、草稿保存、三级级联与 88% 当前纸宽度、编辑纸输入法高度、时间线空白点击和时间线画布手势分流 |
| `app/src/main/java/com/easytodo/wang/ui/PaperMotion.kt` | [纸堆舞台与窄屏排列](features/纸堆舞台与窄屏排列/README.md) | 设置资料卷 | 纸张动画时长、缓动曲线和任务/资料共享尺寸 |
| `app/src/main/java/com/easytodo/wang/ui/PaperConfirmDialog.kt` | [分步任务与依赖](features/分步任务与依赖/README.md) | 手机端任务列表与编辑、纸堆舞台与窄屏排列、局域网同步、设置资料卷、画布视图 | 共用确认弹窗与纸面选项弹窗：居中标题与正文、加粗片段、正常/弱化/红色分段色调、按钮按数量并排或堆叠、单选列表；`ConfirmDialogCopy` 提供标题、按钮文案和正文模板 |
| `app/src/main/java/com/easytodo/wang/ui/CalendarPaper.kt` | [日历视图](features/日历视图/README.md) | 纸堆舞台与窄屏排列、木纹桌面与活页纸外观 | 单字标题、台历月视图、非中央台历预览、抬手翻月与滑入滑出动画、日期格、今天与过去日期任务点、WiFi 刷新和节假日角标 |
| `app/src/main/java/com/easytodo/wang/ui/TaskEditorScreen.kt` | [手机端任务列表与编辑](features/手机端任务列表与编辑/README.md) | 中文时间解析、AI任务生成、分步任务与依赖 | 作文纸详情、新建“添”与编辑“详”页眉、标题就地高亮、时间/提醒/重复、纸面选项弹窗、草稿上提、编辑任务时的步骤、AI 隐私确认与等待动画、完成、重复任务与步骤删除范围弹窗 |
| `app/src/main/java/com/easytodo/wang/data/time/NaturalTimeParser.kt` | [中文时间解析](features/中文时间解析/README.md) | 手机端任务列表与编辑 | 中文日期、时刻、提醒和重复词规则，识别片段在原始输入中的位置 |
| `app/src/main/java/com/easytodo/wang/data/time/QuickTaskParser.kt` | [中文时间解析](features/中文时间解析/README.md) | 画布视图 | 包装解析器，画布新建待办输出标题、截止时间、提醒和重复规则 |
| `app/src/main/java/com/easytodo/wang/data/widget/WidgetTaskModel.kt` | [桌面小组件](features/桌面小组件/README.md) | 本地任务管理、分步任务与依赖、中文时间解析 | 今日/一周任务选择、排序、今日列标记、步骤序号、截断计数和时间格式 |
| `app/src/main/java/com/easytodo/wang/data/widget/WidgetAddTaskState.kt` | [桌面小组件](features/桌面小组件/README.md) | 中文时间解析、本地任务管理 | 添加表单状态、中文时间自动填充与手动覆盖 |
| `app/src/main/java/com/easytodo/wang/ui/theme/Theme.kt` | [手机端任务列表与编辑](features/手机端任务列表与编辑/README.md) | 木纹桌面与活页纸外观 | 色板、字体和形状 |
| `app/src/main/java/com/easytodo/wang/ui/theme/PaperVisuals.kt` | [木纹桌面与活页纸外观](features/木纹桌面与活页纸外观/README.md) | 手机端任务列表与编辑 | 程序化木桌、活页纸、装订线与打孔位置常量、破损素纸、紧凑页眉和控件配色 |
| `app/src/main/java/com/easytodo/wang/ui/theme/ArchivePaper.kt` | [设置资料卷](features/设置资料卷/README.md) | 木纹桌面与活页纸外观 | 牛皮纸、四孔、档号、回形针、资料标签、条码、预览四孔和关于页印章 |
| `app/src/main/java/com/easytodo/wang/ui/theme/SettingsVisuals.kt` | [设置资料卷](features/设置资料卷/README.md) | 木纹桌面与活页纸外观 | 红色分块标记、延伸横线、方格表单、满高分隔线操作区和纸片按钮 |
| `app/src/main/java/com/easytodo/wang/sync/SyncClientController.kt` | [局域网同步](features/局域网同步/README.md) | 本地任务管理 | 配对、连接、SSE、心跳、发件箱对账、重试、离线状态、删除主机、结果应用与手动同步结果 |
| `app/src/main/java/com/easytodo/wang/sync/SyncApi.kt` | [局域网同步](features/局域网同步/README.md) | — | 同步端点、Bearer 鉴权、SSE 请求、超时与错误解析 |
| `app/src/main/java/com/easytodo/wang/sync/SyncDiscovery.kt` | [局域网同步](features/局域网同步/README.md) | — | 逐网卡子网 UDP 广播、全局广播、mDNS 扫描、组播锁与候选生成 |
| `app/src/main/java/com/easytodo/wang/sync/SyncCrypto.kt` | [局域网同步](features/局域网同步/README.md) | — | 六位 PIN 的 HMAC-SHA256 配对证明 |
| `app/src/main/java/com/easytodo/wang/sync/SyncModels.kt` | [局域网同步](features/局域网同步/README.md) | 本地任务管理 | 协议 DTO、本地状态、运行时状态（含 `discoveryAttempted`）、任务映射与批次判断 |
| `app/src/main/java/com/easytodo/wang/sync/SyncStateStore.kt` | [局域网同步](features/局域网同步/README.md) | — | 同步状态 JSON 原子读写 |
| `app/src/main/java/com/easytodo/wang/sync/SyncService.kt` | [局域网同步](features/局域网同步/README.md) | 通知中心 | `dataSync` 前台服务、填充式小图标与应用大图标的连接状态通知、取消/重试/设置动作、最近主机连接动作、通知关闭与离线提醒 |
| `app/src/main/java/com/easytodo/wang/sync/SyncRecentHosts.kt` | [局域网同步](features/局域网同步/README.md) | — | 最近主机归一化、去重、排序、截断、删除主机状态清理和快捷方式候选纯函数 |
| `app/src/main/java/com/easytodo/wang/sync/SyncShortcuts.kt` | [局域网同步](features/局域网同步/README.md) | — | 将最近主机发布为“连接主机：主机名”动态快捷方式 |
| `app/src/main/java/com/easytodo/wang/sync/SyncShortcutActivity.kt` | [局域网同步](features/局域网同步/README.md) | — | 快捷方式透明跳板，启动同步服务连接主机后立即结束 |
| `app/src/main/java/com/easytodo/wang/ui/SyncViewModel.kt` | [局域网同步](features/局域网同步/README.md) | — | 同步运行时状态、用户动作与手动同步结果 |
| `app/src/main/java/com/easytodo/wang/ui/SyncSettingsScreen.kt` | [局域网同步](features/局域网同步/README.md) | 设置资料卷 | 扫描按钮文案、主机列表、手动添加三角形指示、PIN 配对弹窗、最近主机免 PIN 重连、按连接状态切换主机按钮、未连接时删除主机、错误图标与弹窗、设备名弹窗、最近同步与“手动同步” |
| `app/src/main/java/com/easytodo/wang/ui/SyncHostList.kt` | [局域网同步](features/局域网同步/README.md) | 设置资料卷 | 当前配对主机置顶、保留最近主机并合并扫描候选去重、`hasStoredPairing` 判定免 PIN 重连、手动 IP 补全协议与端口、`syncScanButtonText` 扫描按钮文案、按在线状态判定主机按钮与错误信息纯函数 |
