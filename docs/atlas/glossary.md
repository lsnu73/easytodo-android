# 术语表

- 最后校验：2026-12-26

| 标准术语 | 用户说法（别名） | 代码锚点 | 一句话含义 | 易混淆项 |
|---|---|---|---|---|
| 任务 | 「待办」「那条事项」 | `app/src/main/java/com/easytodo/wang/data/TodoTask.kt:TodoTask` | 本地保存的一条待办记录 | 步骤是任务的一种，不单独出现在普通列表 |
| 回收站 | 「已删除」「删掉的任务」 | `app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:deleteTask` | 保存软删除任务、可恢复的视图 | 清空回收站会永久移除 |
| 未定时任务 | 「没设时间的任务」 | `app/src/main/java/com/easytodo/wang/data/TaskQueries.kt:TaskQueries` | 没有截止时间的活动任务 | 已完成任务 |
| 活页纸 | 「纸张资料」「带横格的纸」 | `app/src/main/java/com/easytodo/wang/ui/theme/PaperVisuals.kt:paperBackground` | 带横格、装订线和打孔的任务纸面 | 木纹桌面；破损纸 |
| 破损纸 | 「已删除的纸」「回收站的纸」 | `app/src/main/java/com/easytodo/wang/ui/theme/PaperVisuals.kt:DamagedPaperSheet` | 去掉打孔与横线、边缘呈不规则破损的纸面，用于回收站 | 活页纸 |
| 纸堆舞台 | 「纸堆」「七张纸」 | `app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt:PaperPileStage` | 七张纸按固定槽位排列的页面导航区域 | 底部导航栏 |
| 中央纸 | 「当前纸」「中间纸」 | `app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt:PaperPileStage` | 当前显示完整内容并位于舞台中央的纸 | 非中央纸 |
| 非中央纸 | 「预览纸」「侧纸」 | `app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt:PaperPreview` | 按槽位缩放、旋转并显示名称的完整纸面 | 中央纸 |
| 当日纸 | 「日历右边的纸」「显示当天任务的纸」 | `app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt:DayPaper` | 点击日历日期后抽出的任务列表纸 | 任务编辑纸 |
| 级联关闭 | 「点空白收回」「聚焦后收右侧」 | `app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt:onBlankPaperTap` | 点击某张纸空白处，收回它右侧的纸 | 单张纸的关闭按钮 |
| 右滑返回 | 「向右滑动关闭」「滑动返回」「右滑关闭当前层级」 | `app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt:onHorizontalSwipeBack` | 窄屏级联中向右拖动，按详情、时间线、当日纸顺序关闭一层 | 空白点击关闭；画布内部的右滑手势 |
| 中文时间解析 | 「日期词语解析」「自然语言时间」 | `app/src/main/java/com/easytodo/wang/data/time/NaturalTimeParser.kt:NaturalTimeParser.parse` | 从标题中识别中文日期、时刻、提醒和重复词 | 手动日期时间选择 |
| 识别片段 | 「高亮的词」「颜色不一样的词」 | `app/src/main/java/com/easytodo/wang/data/time/NaturalTimeParser.kt:ParsedSegment` | 原始标题中被识别为时间、提醒或重复词的字符区间，编辑纸据此就地高亮 | 清理后的标题 |
| 节假日日历 | 「WiFi 图标」「节假日刷新」「假/班角标」 | `app/src/main/java/com/easytodo/wang/data/holiday/HolidayCalendar.kt:HolidayCalendar` | 官方放假/调休数据、缓存、刷新额度与日格角标 | 普通月历；WiFi 按钮不是装饰 |
| 提醒规则 | 「提醒」「提前 5 分钟」「自定义提醒」 | `app/src/main/java/com/easytodo/wang/data/TodoTask.kt:ReminderRule` | 任务截止时间前的提醒偏移配置 | 延期提醒使用独立时间字段 |
| 重复规则 | 「重复」「每天/每周」「只工作日/只节假日」 | `app/src/main/java/com/easytodo/wang/data/TodoTask.kt:RecurrenceRule` | 任务完成滚动到下一实例的规则 | 日历未来虚拟实例不落库 |
| 重复任务删除范围 | 「仅删本次」「仅删未来」「全部删除」「删除该条/未来所有/已完成全部」 | `app/src/main/java/com/easytodo/wang/ui/TaskEditorScreen.kt:RecurrenceDeleteScope` | 未完成重复任务删除时的三种范围：跳过当前实例、终止重复、整条删除 | 普通任务删除；回收站恢复 |
| 步骤删除范围 | 「删除当前步骤」「删除当前及之后步骤」「只删当前」「连后面一起删」 | `app/src/main/java/com/easytodo/wang/ui/TaskEditorScreen.kt:StepDeleteDialog` | 删除存在后续步骤的任务时的两种范围：只删除当前任务，或同时删除当前任务和后续步骤 | 重复任务删除范围；清空回收站 |
| 确认弹窗 | 「模态弹窗」「弹窗」「确认框」 | `app/src/main/java/com/easytodo/wang/ui/PaperConfirmDialog.kt:PaperConfirmDialog` | 居中标题与正文、整宽按钮的确认对话框；正文支持加粗和正常/弱化/红色三种色调，两个按钮并排、三个及以上纵向堆叠 | 设置页级联纸；系统通知弹窗；表单与选项弹窗 |
| 选项弹窗 | 「选提醒的弹窗」「选重复的弹窗」 | `app/src/main/java/com/easytodo/wang/ui/PaperConfirmDialog.kt:PaperOptionDialog` | 与确认弹窗同纸面样式的单选列表弹窗，用于提醒和重复选择 | 确认弹窗；系统默认模态弹窗 |
| 设置资料卷 | 「设置页」「设置窗口」 | `app/src/main/java/com/easytodo/wang/ui/SettingsScreen.kt:SettingsScreen` | 关于、权限、AI 任务生成、待办同步四卷完整档案纸组成的应用内设置层 | 已删除快捷键与桌面组件卷 |
| 最近任务开关 | 「隐藏最近任务」「最近任务隐藏」 | `app/src/main/java/com/easytodo/wang/data/AppSettings.kt:hideFromRecents` | 控制主界面是否出现在系统最近任务列表的设置项，默认开启 | 电池优化、自启动 |
| 关系画布 | 「画布」「白板」「连线」 | `app/src/main/java/com/easytodo/wang/ui/CanvasPaper.kt:CanvasPaper` | 可放置、拖动、缩放和连接任务关系的持久化画布 | 普通任务列表、步骤族画布 |
| 任务卡片 | 「画布里的待办项」「画布卡片」 | `app/src/main/java/com/easytodo/wang/ui/CanvasPaper.kt:toWorld` | 画布上代表一条待办的可拖动卡片 | 列表中的任务行 |
| 框选 | 「长按空白多选」「拖框选择」 | `app/src/main/java/com/easytodo/wang/ui/CanvasPaper.kt:CanvasBoard` | 在画布空白区域拖动矩形，选择相交的卡片 | 单击选择单张卡片 |
| 分步任务 | 「步骤」「子任务」「分布任务」 | `app/src/main/java/com/easytodo/wang/data/TodoTask.kt:TaskKind` | 通过 `parentId` 归属于主任务的一层子任务；也常指由前置依赖组成的步骤族 | 独立主任务 |
| 分步时间线 | 「时间线」「步骤列表」 | `app/src/main/java/com/easytodo/wang/ui/TaskTimelineScreen.kt:TaskTimelineScreen` | 按步骤族展示节点、时间、完成状态和依赖关系的纸页 | 全局关系画布 |
| 步骤族画布 | 「时间线切换的画布」「分步画布」 | `app/src/main/java/com/easytodo/wang/ui/CanvasPaper.kt:CanvasPaper` （`scopeTaskIds` 模式） | 当前步骤族的会话内画布，可放置、连线、断开和移除，不写入全局布局 | 可持久化的全局关系画布 |
| 前置任务 | 「前置」「先后关系」「依赖」 | `app/src/main/java/com/easytodo/wang/data/TaskRelations.kt:TaskRelations` | 必须先完成才能执行当前任务的关系 | 父子步骤 |
| 后置任务 | 「后续步骤」「之后步骤」「后置待办」 | `app/src/main/java/com/easytodo/wang/data/TaskRelations.kt:followingSteps` | 沿前置链排在当前任务之后的全部任务，以及同父级下排在当前子步骤之后的步骤 | 前置任务；父任务直接步骤 |
| AI 厂商配置 | 「AI 厂商」「模型厂商」「API 配置」 | `app/src/main/java/com/easytodo/wang/data/ai/AiConfigRepository.kt:AiConfigRepository` | 厂商端点、鉴权、模型、参数和密钥密文的集合 | 单个模型配置 |
| 思考档位 | 「思考强度」「思考阶梯」 | `app/src/main/java/com/easytodo/wang/data/ai/AiModels.kt:AiThinkingLadder` | 一组可切换的模型思考参数 | 普通自定义参数 |
| 级联模型编辑纸 | 「修改模型页」「模型设置页」 | `app/src/main/java/com/easytodo/wang/ui/SettingsScreen.kt:cascadeModel` | 从 AI 主纸右侧展开、可反向动画关闭的模型编辑纸 | 独立弹窗 |
| 标题搜索 | 「搜索框」「顶部搜索」「搜设置」 | `app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt:buildSearchResults` | 顶栏常驻的双模式搜索，普通模式搜任务，设置模式搜设置项 | 当前纸的关键词筛选 |
| 应用前台 | 「软件页面内」「应用打开时」 | `app/src/main/java/com/easytodo/wang/AppForeground.kt:AppForeground` | 当前进程是否有可见 Activity 的状态，用于通知前后台分流 | 通知中心页面是否打开 |
| 编辑草稿 | 「还没保存的内容」「自动保存」 | `app/src/main/java/com/easytodo/wang/ui/TaskEditorScreen.kt:TaskEditorDraft` | 编辑纸当前字段的快照，关闭入口统一保存 | 已持久化任务 |
| 系统通知 | 「系统通知栏」「通知横幅」 | `app/src/main/java/com/easytodo/wang/notifications/SystemNotificationPresenter.kt:SystemNotificationPresenter` | Android 系统通知栏中的任务提醒和通知动作，使用系统默认模板 | 应用内通知中心 |
| 通知信封卡片 | 「通知卡片」「信封」「展开通知」 | `app/src/main/java/com/easytodo/wang/ui/NotificationCenterScreen.kt:NotificationEnvelope` | 通知中心里代表一条通知、可点击展开正文和操作的卡片 | 任务列表行、画布卡片 |
| 展示映射 | 「通知颜色」「状态小字」 | `app/src/main/java/com/easytodo/wang/ui/NotificationPresentation.kt:notificationPresentation` | 通知类型到展示码、状态文案和色调的纯函数 | 通知类型 `NotificationKind` |
| 系统弹窗分流 | 「只有提醒才弹通知」「哪些走系统通知」 | `app/src/main/java/com/easytodo/wang/notifications/NotificationRouting.kt:usesSystemPopup` | 判断某类通知是否发系统弹窗（仅“任务提醒”为真） | 应用前台抑制、通知渠道选择 |
| 画布快捷新建 | 「画布里直接输入待办」 | `app/src/main/java/com/easytodo/wang/data/time/QuickTaskParser.kt:QuickTaskParser` | 画布新建待办时把中文时间词解析成截止/提醒/重复 | 编辑纸标题解析 |
| 精确提醒 | 「准时提醒」「精确闹钟」 | `app/src/main/java/com/easytodo/wang/notifications/ReminderScheduler.kt:ReminderScheduler` | 使用 AlarmManager 在指定时间触发，无权限时降级近似闹钟 | WorkManager 周期补救 |
| 桌面小组件 | 「手机桌面小组件」「桌面组件」「小组件」 | `app/src/main/java/com/easytodo/wang/widget/WidgetUpdater.kt:WidgetUpdater.updateAll` | 安装到手机桌面、显示待办并支持快捷添加任务的系统组件 | 应用内通知 |
| 今日待办小组件 | 「今日小组件」「今天的待办组件」 | `app/src/main/java/com/easytodo/wang/widget/WidgetProviders.kt:TodayWidgetProvider` | 标题为“今天”、按时间列出当天待办的小组件 | 一周待办小组件 |
| 一周待办小组件 | 「周待办小组件」「一周组件」 | `app/src/main/java/com/easytodo/wang/widget/WidgetProviders.kt:WeekWidgetProvider` | 周一到周日七列、按天列出待办的小组件 | 今日待办小组件 |
| 同步主机 | 「主机」「电脑端主机」「Windows 主机」 | `app/src/main/java/com/easytodo/wang/sync/SyncClientController.kt:SyncClientController` | 同一局域网内作为权威待办数据源的 Windows 电脑 | 安卓客户端；应用内通知中心 |
| 配对码 | 「六位 PIN」「PIN 码」「配对数字」 | `app/src/main/java/com/easytodo/wang/sync/SyncCrypto.kt:pairProof` | 主机显示的一次性六位数字，用于换取设备令牌 | 设备令牌 |
| 设备令牌 | 「令牌」「Token」 | `app/src/main/java/com/easytodo/wang/sync/SyncModels.kt:SyncState.token` | 配对成功后主机签发的长期凭据，随请求头发送 | 配对码 |
| 同步资料页 | 「待办同步」「同步设置」「同步那页」 | `app/src/main/java/com/easytodo/wang/ui/SyncSettingsScreen.kt:SyncSettingsDocument` | 设置资料卷中资料 04 的“待办同步”纸 | 权限页、通知中心 |
| 主机列表 | 「扫到的主机」「手动添加的主机」 | `app/src/main/java/com/easytodo/wang/ui/SyncHostList.kt:syncHostEntries` | 待办同步页中已配对主机、最近连接过的主机和扫描候选的合并列表，按地址去重 | 同步主机、配对码 |
| 最近主机 | 「最近使用过的主机」「之前连接过的主机」 | `app/src/main/java/com/easytodo/wang/sync/SyncRecentHosts.kt:mergeRecentSyncHost` | 成功配对或连接过的主机记录，保存地址、名称、令牌和最近使用时间；同时保留在主机列表中并支持免 PIN 重连 | 配对主机、主机列表 |
| 连接主机快捷方式 | 「桌面长按连接主机」「长按图标的连接菜单」 | `app/src/main/java/com/easytodo/wang/sync/SyncShortcuts.kt:SyncShortcuts.publish` | 桌面长按应用图标显示最近主机，点击后启动同步服务连接而不打开主界面 | 同步资料页、同步前台通知 |
| 发件箱 | 「待发操作」「未确认操作」「操作队列」 | `app/src/main/java/com/easytodo/wang/data/TaskOutbox.kt:TaskOutboxOperation` | 本地任务变化先写入的操作队列，记录完整任务快照，主机确认后删除 | 任务表、同步快照 |
| 同步前台通知 | 「常驻通知」「同步那一栏通知」 | `app/src/main/java/com/easytodo/wang/sync/SyncService.kt:buildNotification` | 前台服务必须保留的常驻通知，显示连接状态并提供取消/重试/设置入口 | 任务提醒系统弹窗 |
| 同步离线通知 | 「同步断了的通知」「离线提醒」 | `app/src/main/java/com/easytodo/wang/sync/SyncService.kt:publishOfflineNotice` | SSE 停止自动重连后写入应用内通知中心的提醒，带同步设置入口 | 同步前台通知 |
| 更新安装包 | 「安装包」「下载的更新」「直接安装」 | `app/src/main/java/com/easytodo/wang/data/update/ApkUpdateDownloader.kt:install` | 检查更新后通过 DownloadManager 下载到本机、校验后可交给系统安装器安装的 APK | 发布页；系统安装确认页 |
| 通知提示音 | 「音效」「提示音」 | `app/src/main/java/com/easytodo/wang/notifications/NotificationTone.kt:playReminder` | 系统提醒投递成功后由应用用 `ToneGenerator` 实时合成的短提示音 | 通知渠道声音、系统通知声音 |
| 逾期分组 | 「逾期分类」「逾期的待办」 | `app/src/main/java/com/easytodo/wang/data/TaskListPresentation.kt:build` | 把已过截止时间且未完成的任务集中展示的分组 | 待办逾期通知、过期任务 |
| 删除主机 | 「移除主机」 | `app/src/main/java/com/easytodo/wang/sync/SyncClientController.kt:deleteHost` | 从最近主机和扫描结果中移除主机并清空配对信息 | 删除配对、断开连接 |
| 任务芯片 | 「时间芯片」「提醒芯片」「重复芯片」「小标签」 | `app/src/main/java/com/easytodo/wang/data/TaskListPresentation.kt:TaskChip` | 任务行右侧显示时间、提醒、重复、步骤和关系的彩色标签，不显示图标 | 分组标题；通知状态小字 |
| 紧凑标签 | 「宽度不足时的短标签」「缩写标签」 | `app/src/main/java/com/easytodo/wang/data/TaskListPresentation.kt:compactChips` | 任务标题空间不足时替换任务芯片显示的短字标签，准时变准，每天、每周、每年、只工作日、只节假日分别变天、周、年、公、假 | 完整任务芯片；标题截断 |
| 历史任务点 | 「过去日期小点」「日历上的小点」 | `app/src/main/java/com/easytodo/wang/data/TaskQueries.kt:pastCalendarTasksByDay` | 日历中过去日期格下方的小点，数量表示当天任务数，包含已完成任务和重复实例，最多 8 个 | 今天与未来日期的活动任务点 |
| 完成记录 | 「完成过的重复待办」「今天完成的待办」「已完成的那条」 | `app/src/main/java/com/easytodo/wang/data/TaskCompletion.kt:TaskCompletion.complete` | 重复任务完成时另存的一条已完成任务，沿用本次截止时间并写入完成时间，供当日纸、“今天”纸已完成分组和日历历史小点按日期显示 | 推进到下一实例的原任务；日历未来虚拟实例 |
