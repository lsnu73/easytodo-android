# 不可违反的硬约束

> 一条约束 = 一行带唯一编号断言 + 违反代价 + 强制点；编号全局唯一、只增不复用。改动原因写在条目的「修订缘由」，不建变更记录。

- **INV-001** 任务标题去除首尾空格后不可为空。
  - 违反代价：产生无法辨认的空白任务，列表和搜索结果失去意义。
  - 强制点：`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:addTask`；`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:updateTask`。
  - 代码索引：见 [features/本地任务管理/README.md](features/本地任务管理/README.md)
  - 修订缘由：空 —— 未修订。

- **INV-002** 所有任务修改必须串行执行，并且持久化成功后才能更新对外状态。
  - 违反代价：并发写入可能互相覆盖，或出现界面显示成功但重启后数据丢失。
  - 强制点：`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:mutate`，先写发件箱与任务表再更新 `mutableTasks`。
  - 代码索引：见 [features/本地任务管理/README.md](features/本地任务管理/README.md)
  - 修订缘由：空 —— 未修订。

- **INV-003** 普通删除只能软删除；只有清空回收站可以永久移除任务。
  - 违反代价：误删无法恢复，违背电脑端回收站交互。
  - 强制点：`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:deleteTask`、`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:restoreTask`、`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:emptyTrash`。
  - 代码索引：见 [features/本地任务管理/README.md](features/本地任务管理/README.md)
  - 修订缘由：空 —— 未修订。

- **INV-004** 本地通知只保留近 7 天，同一通知类型和来源键不得重复保存。
  - 违反代价：过期通知不断累积，重复扫描产生多条相同提醒，未读角标失真。
  - 强制点：`app/src/main/java/com/easytodo/wang/data/NotificationRepository.kt:publish` 的来源键去重；`app/src/main/java/com/easytodo/wang/data/NotificationRepository.kt:pendingSystemNotifications` 的 7 天清理。
  - 代码索引：见 [features/通知中心/README.md](features/通知中心/README.md)
  - 修订缘由：空 —— 未修订。

- **INV-005** 七张纸必须保持相同尺寸并遵循桌面槽位；中央纸宽度为舞台宽度的 94%，切纸必须动画交换位置、旋转和缩放，不得用内容淡入淡出代替。中央纸页眉与正文必须保持竖向布局。
  - 违反代价：非中央纸变回短矩形，切纸动画与电脑端不一致，页眉和正文可能重叠。
  - 强制点：`app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt:paperPose`；`app/src/main/java/com/easytodo/wang/ui/PaperMotion.kt` 的动画曲线与时长；`PaperPileStage` 的七纸布局。
  - 代码索引：见 [features/纸堆舞台与窄屏排列/README.md](features/纸堆舞台与窄屏排列/README.md)
  - 修订缘由：空 —— 未修订。

- **INV-006** 纸面级联关闭必须区分交互子控件：中央纸空白关闭全部右侧纸，当日纸空白关闭详情纸；任务行、日期格和按钮必须由自身处理点击，不能触发父纸关闭。
  - 违反代价：滚动容器吞掉空白点击导致无法收纸，或点击任务、日期时刚打开的纸被立即关闭。
  - 强制点：`app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt:onBlankPaperTap` 在 `PointerEventPass.Final` 检查抬手事件是否已被消费；`selectTask` 和 `selectDate` 处理任务与日期点击。
  - 代码索引：见 [features/纸堆舞台与窄屏排列/README.md](features/纸堆舞台与窄屏排列/README.md)
  - 修订缘由：空 —— 未修订。

- **INV-007** 写入前置或父子关系前必须拒绝自引用、不存在或已删除任务以及循环依赖；批量设置前置时重复项必须拒绝，单条追加已有前置时必须幂等去重，不得覆盖其他前置。
  - 违反代价：任务永久无法执行，或删除任务后留下指向不存在任务的依赖；整表覆盖还可能丢失并发追加的前置边。
  - 强制点：`app/src/main/java/com/easytodo/wang/data/TaskRelations.kt:validatePrerequisites`；`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:addPrerequisite`、`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:setPrerequisites` 和 `app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:setParent`。
  - 代码索引：见 [features/分步任务与依赖/README.md](features/分步任务与依赖/README.md)
  - 修订缘由：空 —— 未修订。

- **INV-008** API Key 不得以明文持久化；用户参数不得覆盖 AI 请求的传输专属字段。
  - 违反代价：配置文件泄露会暴露密钥，用户参数可能破坏消息、模型或结构化输出格式。
  - 强制点：`app/src/main/java/com/easytodo/wang/data/ai/AiKeyCipher.kt:encrypt` 的加密实现；`app/src/main/java/com/easytodo/wang/data/ai/AiConfigRepository.kt:saveProvider` 保存前清空明文字段；`app/src/main/java/com/easytodo/wang/data/ai/AiRequestBodyComposer.kt:protectedKeys` 的受保护字段集合。
  - 代码索引：见 [features/AI任务生成/README.md](features/AI任务生成/README.md)
  - 修订缘由：空 —— 未修订。

- **INV-009** AI 成功结果和本地降级结果都必须通过 `TaskRepository` 写入，不得绕过串行持久化直接更新界面。
  - 违反代价：生成任务可能丢失或与其他写入互相覆盖，失败降级也会破坏原有任务保存流程。
  - 强制点：`app/src/main/java/com/easytodo/wang/data/ai/AiTaskGenerator.kt:generate` 的生成入口和的本地降级；`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:TaskRepository` 的批量写入。
  - 代码索引：见 [features/AI任务生成/README.md](features/AI任务生成/README.md)
  - 修订缘由：空 —— 未修订。

- **INV-010** 画布交互必须保持以下分工：单击卡片只选择，双击卡片打开详情；空白短按清空选择，空白长按选择全部；删除入口放在工具栏，展开与收起使用右下角箭头图标。
  - 违反代价：用户无法准确区分选择、打开和删除，误触会删除卡片或打开不需要的详情。
  - 强制点：`app/src/main/java/com/easytodo/wang/ui/CanvasPaper.kt:toWorld` 的卡片点击、的空白长按判断、的工具栏删除按钮、 与  的展开/收起按钮。
  - 代码索引：见 [features/画布视图/README.md](features/画布视图/README.md)
  - 修订缘由：空 —— 未修订。

- **INV-011** 系统通知的完成和延期动作必须携带预期截止时间或预期提醒时间，并只在任务当前值仍一致时执行条件更新。
  - 违反代价：旧 PendingIntent 可能重复完成任务，或把已经变化的重复任务延期到错误时间。
  - 强制点：`app/src/main/java/com/easytodo/wang/notifications/SystemNotificationPresenter.kt:contentIntent` 写入预期值；`app/src/main/java/com/easytodo/wang/notifications/NotificationActionReceiver.kt:NotificationActionReceiver` 分发动作；`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:completeTaskIfDueAt` 和 `app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:snoozeReminderIfCurrent`。
  - 代码索引：见 [features/通知中心/README.md](features/通知中心/README.md)
  - 修订缘由：空 —— 未修订。

- **INV-012** 清空通知必须保留七日 dismissal 记录；系统投递状态必须区分未记录、明确失败和已发送，旧记录的 `null` 不得补投。
  - 违反代价：清空后的通知会被下一次扫描重新发布，或旧通知在恢复投递时重复出现在系统通知栏。
  - 强制点：`app/src/main/java/com/easytodo/wang/data/AppNotification.kt:sourceKey` 的字段定义；`app/src/main/java/com/easytodo/wang/data/NotificationRepository.kt:publish` 的发布去重、的发送标记、的清空和的七日清理。
  - 代码索引：见 [features/通知中心/README.md](features/通知中心/README.md)
  - 修订缘由：空 —— 未修订。

- **INV-013** 除用户主动发送测试通知外，应用在前台产生通知时必须持久标记为不再投递系统通知；投递前必须按通知 ID 读取仓库最新记录，不能使用调用方传入的旧对象判断抑制状态。测试通知允许显式跳过前台抑制并强制使用高优先级渠道。
  - 违反代价：用户离开应用后收到已经错过的提醒，或前台抑制状态被旧对象绕过。
  - 强制点：`app/src/main/java/com/easytodo/wang/notifications/SystemNotificationDispatcher.kt:display` 的最新记录读取与前台分流；`app/src/main/java/com/easytodo/wang/data/NotificationRepository.kt:markSystemNotificationPosted` 的抑制标记和的待投递过滤；`app/src/main/java/com/easytodo/wang/EasyTodoApplication.kt:cancelStaleTaskNotifications` 的测试入口。
  - 代码索引：见 [features/通知中心/README.md](features/通知中心/README.md)
  - 修订缘由：空 —— 未修订。

- **INV-014** 供长期存活手势回调读取的关闭路径状态必须身份稳定：参数用 `rememberUpdatedState` 持有，状态用不带 key 的 `remember`；不得用 `rememberUpdatedState` 包装函数引用来代替捕获修正。
  - 违反代价：手势关闭读到首次组合时的旧值，纸正常收起但草稿被静默跳过，用户误以为已经保存。
  - 强制点：`app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt:currentEditorOpen`、`currentEditorTask`、`currentTimelineTask` 持有者； 无 key 的 `editorDraft`； 无 key 的 `selectedDate`；`app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt:closeTopPaper` 只读持有者。
  - 代码索引：见 [features/纸堆舞台与窄屏排列/README.md](features/纸堆舞台与窄屏排列/README.md)
  - 修订缘由：空 —— 未修订。

- **INV-015** 若使用自定义通知布局，只能使用 RemoteViews 允许的控件（`LinearLayout`、`TextView`、`ImageView` 等），不得使用裸 `View` 等非白名单控件；当前任务提醒和同步前台通知已改用系统默认模板，不再维护自定义布局。
  - 违反代价：SystemUI inflate 自定义视图失败并撤销整条通知，`systemNotificationPosted=true` 但桌面横幅和通知栏都不显示。
  - 强制点：`app/src/main/java/com/easytodo/wang/notifications/SystemNotificationPresenter.kt:post` 只构建系统默认内容；仓库内没有自定义通知布局文件。
  - 代码索引：见 [features/通知中心/README.md](features/通知中心/README.md)
  - 修订缘由：空 —— 未修订。

- **INV-016** 任务提醒通知被用户处理后必须从应用内通知中心移除；仅划掉系统横幅或未处理时保留。
  - 违反代价：已处理的提醒继续留在通知中心造成重复提示，或未处理/被划掉的提醒被误删，用户无法回看错过的提醒。
  - 强制点：`app/src/main/java/com/easytodo/wang/notifications/NotificationActionReceiver.kt:onReceive` 的动作后删除；`app/src/main/java/com/easytodo/wang/EasyTodoApplication.kt:refreshNotificationsAndReminders` 的失效提醒清理；`app/src/main/java/com/easytodo/wang/notifications/NotificationValidity.kt:isTaskNotificationCurrent` 的失效判定。
  - 代码索引：见 [features/通知中心/README.md](features/通知中心/README.md)
  - 修订缘由：空 —— 未修订。

- **INV-017** 局域网同步只允许传输待办任务数据；设置、画布布局、AI 配置、凭据、通知状态和桌面小组件状态不得进入同步请求或响应处理。
  - 违反代价：用户本机配置、密钥或通知状态被上传到局域网主机，突破同步白名单与隐私边界。
  - 强制点：`app/src/main/java/com/easytodo/wang/sync/SyncClientController.kt:reconcile` 只从发件箱组装变更；`app/src/main/java/com/easytodo/wang/sync/SyncModels.kt:toSyncDto` 只包含 `TodoTask` 字段。
  - 代码索引：见 [features/局域网同步/README.md](features/局域网同步/README.md)
  - 修订缘由：空 —— 未修订。

- **INV-018** 同步主机是任务唯一权威；客户端不得在本地改写冲突结果，应用远端任务时必须保留其 `updatedAtMillis` 和墓碑，不得用本地时间重新标注。
  - 违反代价：本地时间覆盖远端时间会让 LWW 无法收敛，已删除任务可能复活或两端长期不一致。
  - 强制点：`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:applySyncResponse` 直接写入传入记录；`app/src/main/java/com/easytodo/wang/sync/SyncClientController.kt:applyResponse` 按 `resetRequired` 整体替换或按 `updatedAt` 合并。
  - 代码索引：见 [features/局域网同步/README.md](features/局域网同步/README.md)
  - 修订缘由：空 —— 未修订。

- **INV-019** 六位 PIN、配对证明、设备令牌、任务标题和任务正文不得写入日志或错误消息；同步模块不得调用日志输出这些内容。
  - 违反代价：局域网内明文 HTTP 与日志读取者可以获得长期令牌或任务内容，形成隐私泄露。
  - 强制点：`app/src/main/java/com/easytodo/wang/sync/` 下各文件不调用 `Log`；`app/src/main/java/com/easytodo/wang/sync/SyncClientController.kt:SyncClientController` 的错误文案只包含状态码和稳定说明。
  - 代码索引：见 [features/局域网同步/README.md](features/局域网同步/README.md)
  - 修订缘由：空 —— 未修订。

- **INV-020** 用户手动断开同步后，客户端不得自动重连；只有用户再次点击连接或重新配对才恢复。
  - 违反代价：用户明确断开后仍在后台建立连接和上传任务，违背用户控制。
  - 强制点：`app/src/main/java/com/easytodo/wang/sync/SyncClientController.kt:disconnect` 持久化 `enabled=false`；`app/src/main/java/com/easytodo/wang/sync/SyncClientController.kt:startConnection` 与本地变更监听在 `enabled=false` 时不发起连接或对账。
  - 代码索引：见 [features/局域网同步/README.md](features/局域网同步/README.md)
  - 修订缘由：空 —— 未修订。

- **INV-021** 启用局域网同步时，任务变化必须先写入发件箱，再写任务表；启动加载时必须用发件箱补写任务表缺失的操作。
  - 违反代价：先写任务表后崩溃会留下无法确认的本地修改；只写任务表会绕过同步，连接后另一台设备看不到这次修改。
  - 强制点：`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:mutate`、`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:enqueueLocalChanges` 和 `app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:loadOutboxLocked`。
  - 代码索引：见 [features/本地任务管理/README.md](features/本地任务管理/README.md)
  - 修订缘由：空 —— 未修订。

- **INV-022** 同步成功响应后只能确认本次实际发送的操作 ID；请求期间新增的操作和超过单次上限的剩余操作必须继续保留并进入下一轮。
  - 违反代价：整表确认会删除请求期间的新编辑，导致用户修改永远无法上传。
  - 强制点：`app/src/main/java/com/easytodo/wang/sync/SyncClientController.kt:reconcile` 记录本次发送集合；`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:acknowledgeOperations` 只删除传入 ID。
  - 代码索引：见 [features/局域网同步/README.md](features/局域网同步/README.md)
  - 修订缘由：空 —— 未修订。

- **INV-023** 应用远端同步结果必须走远端写入路径，不得产生新的发件箱操作，也不得触发行同步上传。
  - 违反代价：把刚拉回的主机数据再次上传，形成回声请求；主机按 LWW 拒绝后仍会反复触发。
  - 强制点：`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:applySyncResponse` 不调用 `enqueueLocalChanges`；`app/src/main/java/com/easytodo/wang/sync/SyncClientController.kt:observeOutbox` 只监听发件箱信号。
  - 代码索引：见 [features/局域网同步/README.md](features/局域网同步/README.md)
  - 修订缘由：空 —— 未修订。

- **INV-024** 健康检查、配对挑战/确认和发现结果只接受协议版本 3；不得接受或继续使用 v2。
  - 违反代价：v2 客户端语义会重新引入快照差异上传与漏编辑问题，双端确认规则不一致。
  - 强制点：`app/src/main/java/com/easytodo/wang/sync/SyncModels.kt:PROTOCOL_VERSION` 的 `PROTOCOL_VERSION = 3`；`SyncClientController.pair` 与 `startConnection` 的版本校验；`SyncDiscovery` 的候选过滤。
  - 代码索引：见 [features/局域网同步/README.md](features/局域网同步/README.md)
  - 修订缘由：空 —— 未修订。

- **INV-025** 今天到期的通知只能在任务截止时间到达后发布；未到截止时间的任务不得仅因日期为今天而生成到期通知。
  - 违反代价：用户新增或查看当天稍后到期的任务后立即收到“今天到期”提示，误以为任务已经到期。
  - 强制点：`app/src/main/java/com/easytodo/wang/ui/NotificationViewModel.kt:scanTaskNotifications` 对 `dueDate == today` 同时要求 `dueAt <= now`；`app/src/test/java/com/easytodo/wang/ui/NotificationViewModelTest.kt` 的到期时机用例。
  - 代码索引：见 [features/通知中心/README.md](features/通知中心/README.md)
  - 修订缘由：空 —— 未修订。

- **INV-026** 系统通知小图标必须使用 24dp 单色填充剪影资源，不得只依赖描边路径，不得引用自适应图标、彩色启动图标或其他非通知专用资源；前台通知可另设应用启动图标作为大图标。
  - 违反代价：部分设备无法渲染该资源，状态栏和通知栏回退到安卓默认机器人图标，用户无法识别通知来源。
  - 强制点：`app/src/main/res/drawable/ic_stat_easytodo.xml` 使用填充路径；`app/src/main/java/com/easytodo/wang/sync/SyncService.kt:buildNotification` 的 `setSmallIcon` 与  的 `setLargeIcon`；`app/src/main/java/com/easytodo/wang/notifications/SystemNotificationPresenter.kt:post` 的 `setSmallIcon`。
  - 代码索引：见 [features/通知中心/README.md](features/通知中心/README.md)
  - 修订缘由：空 —— 未修订。

- **INV-027** 用户配置的 AI 自定义参数必须原样发送，不得因厂商兼容性删除用户参数；厂商要求结构化字段时只能补齐必填子字段（如 `thinking.type`）。
  - 违反代价：思考强度、预算等配置被静默丢弃，手机端生成结果与电脑端不一致，用户无法从界面判断参数是否生效。
  - 强制点：`app/src/main/java/com/easytodo/wang/data/ai/AiRequestBodyComposer.kt:applyAtPath` 与 `app/src/main/java/com/easytodo/wang/data/ai/AiRequestBodyComposer.kt:setAtPath` 逐层写入多级路径，`app/src/main/java/com/easytodo/wang/data/ai/AiRequestBodyComposer.kt:completeThinkingShape` 补齐 `thinking.type`；`app/src/main/java/com/easytodo/wang/data/ai/AiTaskGenerator.kt:generate` 不删除请求字段。
  - 代码索引：见 [features/AI任务生成/README.md](features/AI任务生成/README.md)
  - 修订缘由：空 —— 未修订。

- **INV-028** 未完成的重复任务删除必须先选择范围：仅删本次、仅删未来、全部删除；已完成任务直接删除。仅删本次保留重复规则并推进截止时间，仅删未来保留当前任务并清除重复规则，全部删除软删除整条任务。
  - 违反代价：用户无法区分删除单次和终止系列，可能误删未来待办，或删掉当前条后仍继续收到重复提醒。
  - 强制点：`app/src/main/java/com/easytodo/wang/ui/TaskEditorScreen.kt:RecurrenceDeleteScope` 与 `app/src/main/java/com/easytodo/wang/ui/TaskEditorScreen.kt:RecurringDeleteDialog`；`app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt:requestRowDelete`；`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:skipOccurrence`、`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:stopRecurrence` 和 `app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:deleteTask`。
  - 代码索引：见 [features/本地任务管理/README.md](features/本地任务管理/README.md)
  - 修订缘由：空 —— 未修订。

- **INV-029** 时间线画布模式不得同时启用纸堆外层的右滑返回；画布框选矩形必须归一化为左上、右下坐标；卡片拖动位移必须按拖动开始时的起点计算，不得在可能过期的当前坐标上叠加增量。
  - 违反代价：外层手势会消费拖动事件，卡片拖动在中途停止；负宽高矩形使从右下、左下等方向开始的框选失效；使用过期坐标会丢失连续拖动位移。
  - 强制点：`app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt:selectDate` 的右滑返回条件排除时间线画布；`app/src/main/java/com/easytodo/wang/ui/CanvasPaper.kt:marqueeRect` 的拖动起点累计与 `app/src/main/java/com/easytodo/wang/ui/CanvasPaper.kt:marqueeRect`。
  - 代码索引：见 [features/画布视图/README.md](features/画布视图/README.md)
  - 修订缘由：空 —— 未修订。

- **INV-030** 删除任务时，如果同父级存在后续子步骤或沿前置链可达后置任务，必须先让用户选择仅删除当前任务或删除当前及之后步骤；不得静默删除，也不得静默保留后续步骤。
  - 违反代价：用户无法区分删除范围，可能误删后续安排，或留下本应一起删除的后续步骤。
  - 强制点：`app/src/main/java/com/easytodo/wang/data/TaskRelations.kt:followingSteps`；`app/src/main/java/com/easytodo/wang/ui/TaskEditorScreen.kt:StepDeleteDialog` 的详情删除分支与 `app/src/main/java/com/easytodo/wang/ui/TaskEditorScreen.kt:StepDeleteDialog`；`app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt:requestRowDelete` 与  的列表删除弹窗；`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:deleteTaskWithFollowingSteps`。
  - 代码索引：见 [features/分步任务与依赖/README.md](features/分步任务与依赖/README.md)
  - 修订缘由：空 —— 未修订。

- **INV-031** 步骤族画布断开父子或前置连线时只能删除关系，不得自动移除或隐藏任务卡片；会话内的任务范围只增不减，卡片显示与隐藏只能由用户移除操作决定。
  - 违反代价：断线导致后置任务意外消失，用户丢失画布上的安排，无法继续在同一视图中调整任务。
  - 强制点：`app/src/main/java/com/easytodo/wang/ui/TaskTimelineScreen.kt:scopeTaskIds` 的会话内冻结 `scopeTaskIds`；`app/src/main/java/com/easytodo/wang/ui/CanvasPaper.kt:canvasTasks` 的画布任务过滤与  的任务变化清理。
  - 代码索引：见 [features/画布视图/README.md](features/画布视图/README.md)
  - 修订缘由：空 —— 未修订。

- **INV-032** 完成存在未完成前置或未完成父任务的任务前必须经用户确认；确认选项至少包含取消、强制完成当前任务、一键完成当前任务与全部未完成前置和父任务。
  - 违反代价：完成操作静默跳过依赖顺序，后续任务的排队和解锁状态与实际执行顺序不一致。
  - 强制点：`app/src/main/java/com/easytodo/wang/ui/TaskTimelineScreen.kt:requestToggle` 与  的确认框；`app/src/main/java/com/easytodo/wang/data/TaskRelations.kt:incompleteBlockers`。
  - 代码索引：见 [features/分步任务与依赖/README.md](features/分步任务与依赖/README.md)
  - 修订缘由：空 —— 未修订。

- **INV-033** 两个桌面小组件必须使用应用纸张色，组件选择器预览必须与实际组件样式一致；修改组件样式时必须同时更新实际布局、`previewLayout` 和静态预览图。
  - 违反代价：用户添加组件后看到与预览不同的样式，预览失去参考价值，界面风格与应用内纸张不一致。
  - 强制点：`app/src/main/res/drawable/widget_background.xml` 的纸张渐变与边框；`app/src/main/res/layout/widget_week_column.xml` 的任务项底色；`app/src/main/res/xml/today_widget_info.xml` 与 `week_widget_info.xml` 的 `previewLayout`；`app/src/main/res/layout/widget_today_preview_layout.xml`、`widget_week_preview_layout.xml`；`app/src/main/res/drawable-xxhdpi/widget_today_preview.png` 与 `widget_week_preview.png` 的静态预览图。
  - 代码索引：见 [features/桌面小组件/README.md](features/桌面小组件/README.md)
  - 修订缘由：原手绘骨架矢量图与实际布局在按钮尺寸和文字上不一致，静态预览图改为按实际布局渲染的 PNG，强制点路径同步改为 PNG。

- **INV-034** 更新安装包只能从 HTTPS 地址下载；Release 提供 SHA-256 时必须校验一致后才能交给系统安装器，校验失败必须删除安装包并拒绝安装。
  - 违反代价：被替换或传输损坏的安装包进入安装流程，可能导致安装失败或安装非预期内容。
  - 强制点：`app/src/main/java/com/easytodo/wang/data/update/UpdateChecker.kt:parseLatestRelease` 只接受 HTTPS 的 APK 资产地址；`app/src/main/java/com/easytodo/wang/data/update/ApkUpdateDownloader.kt:verify`；`app/src/main/java/com/easytodo/wang/ui/SettingsScreen.kt:installSaved` 的校验与失败清理。
  - 代码索引：见 [features/设置资料卷/README.md](features/设置资料卷/README.md)
  - 修订缘由：空 —— 未修订。

- **INV-035** 用户在系统安装确认页取消安装后，应用必须保留已下载的安装包和下载记录；只要安装包版本高于当前版本，关于页必须提供直接安装入口，不得因取消而删除文件或要求重新下载。
  - 违反代价：用户取消一次后需要重新下载安装包，更新流程增加等待和流量消耗，直接安装入口失效。
  - 强制点：`app/src/main/java/com/easytodo/wang/data/update/UpdateDownloadStore.kt:save` 的下载记录持久化；`app/src/main/java/com/easytodo/wang/ui/SettingsScreen.kt:installSaved` 的启动恢复、的状态查询与  的“安装 vX”按钮；`app/src/main/java/com/easytodo/wang/data/update/ApkUpdateDownloader.kt:discard` 只在文件丢失、校验失败、版本落后或开始新下载时调用，用户取消安装不会触发清理。
  - 代码索引：见 [features/设置资料卷/README.md](features/设置资料卷/README.md)
  - 修订缘由：空 —— 未修订。

- **INV-036** 提醒规则为“准时”的任务到达截止时间后，只能保留“待办逾期”通知，不得同时生成或保留“待办到期”通知。
  - 违反代价：同一任务在通知中心出现到期和逾期两条提示，用户会重复处理同一件事，未读数量也会虚高。
  - 强制点：`app/src/main/java/com/easytodo/wang/notifications/NotificationValidity.kt:dueNotificationKind`；`app/src/main/java/com/easytodo/wang/ui/NotificationViewModel.kt:scanTaskNotifications` 生成逾期时删除同任务的到期记录；`NotificationViewModelTest` 与 `NotificationValidityTest` 覆盖该规则。
  - 代码索引：见 [features/通知中心/README.md](features/通知中心/README.md)
  - 修订缘由：空 —— 未修订。

- **INV-037** 任务完成、删除、延期或截止时间变化后，必须删除该任务的全部关联应用内通知，包括提醒、到期和逾期，不得只取消系统通知而保留记录。
  - 违反代价：已完成的逾期任务继续留在通知中心，用户点击通知会看到已完成的任务，通知中心无法反映当前任务状态。
  - 强制点：`app/src/main/java/com/easytodo/wang/EasyTodoApplication.kt:cancelStaleTaskNotifications` 对失效任务通知统一调用 `delete`；`app/src/main/java/com/easytodo/wang/notifications/NotificationValidity.kt:staleTaskNotifications` 提供失效集合。
  - 代码索引：见 [features/通知中心/README.md](features/通知中心/README.md)
  - 修订缘由：空 —— 未修订。

- **INV-038** AI 拆解生成任务时，只要任务有截止时间，用户未明确说明提醒方式就必须使用“准时”；只有用户明确表示不需要提醒时才使用“不提醒”；没有截止时间的任务不得设置提醒。
  - 违反代价：AI 生成的任务静默缺少提醒，用户按“默认准时”的预期等待却不会收到提示；或给无时间任务写入无法触发的提醒，造成通知中心与任务状态不一致。
  - 强制点：`app/src/main/java/com/easytodo/wang/data/ai/AiRequestBodyComposer.kt:structuredOutputSchema` 的 `reminder` Schema 枚举与  的提示词第 5 条；`app/src/main/java/com/easytodo/wang/data/ai/AiTaskGenerator.kt:localFallback` 的 `toSyncReminder` 对缺省、未知和空时间回落；`AiTaskGeneratorTest` 的 `defaultsReminderToOnTimeWhenNotSpecified`、`parsesExplicitReminderModesAndRespectsNone` 与 `AiRequestBodyComposerTest` 的 `promptDeclaresReminderFieldWithOnTimeDefault` 覆盖该规则。
  - 代码索引：见 [features/AI任务生成/README.md](features/AI任务生成/README.md)
  - 修订缘由：空 —— 未修订。

- **INV-039** 输入法弹出时编辑纸必须只缩短自身高度让出键盘区域，舞台、纸张位置和木纹背景不得整体上移或压缩；不得在页面根容器或编辑正文外层使用 `imePadding`。
  - 违反代价：整个页面被往上挤，舞台和木纹背景被压缩，编辑纸下方露出纯色遮挡，用户看不到页面完整结构。
  - 强制点：`app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt:PaperPileStage` 用 `WindowInsets.ime.getBottom` 减去 `WindowInsets.navigationBars.getBottom` 计算 `editorHeight`，只作用于 `editor-paper`；`AndroidManifest.xml` 的 `MainActivity` 设置 `windowSoftInputMode="adjustResize"`；`app/src/main/java/com/easytodo/wang/ui/TaskEditorScreen.kt:TaskEditorScreen` 不调用 `imePadding`。
  - 代码索引：见 [features/纸堆舞台与窄屏排列/README.md](features/纸堆舞台与窄屏排列/README.md)
  - 修订缘由：空 —— 未修订。

- **INV-040** 完成带重复规则的任务时必须同时留下一条已完成记录，记录保留本次实例的截止时间和完成时间，并清除重复规则、提醒、延期提醒和前置关系；只推进原任务的截止时间视为未完成。
  - 违反代价：滚动实例模型会把完成痕迹一起改写成下一实例，当日纸、“今天”纸的已完成分组和过去日期小点都看不到这次完成，用户无法确认自己完成过。
  - 强制点：`app/src/main/java/com/easytodo/wang/data/TaskCompletion.kt:TaskCompletion.complete` 生成推进任务与完成记录两条结果；`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:completeTask` 只在 `RecurrenceCalculator.nextOccurrence` 有结果时调用该函数。
  - 代码索引：见 [features/本地任务管理/README.md](features/本地任务管理/README.md)
  - 修订缘由：空 —— 未修订。
