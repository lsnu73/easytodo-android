# 通知中心

- 最后校验：2026-12-12（@ `main`）
- 状态：开发中（系统弹窗横幅在 stock Android 已验证，MIUI 待设备验证）
- 关联决策：[2026-11-29-Android提醒使用闹钟与后台补救](decisions/Android提醒使用闹钟与后台补救.md)、[2026-11-30-通知按应用前后台分流](decisions/通知按应用前后台分流.md)
- 关联坑点：[2026-11-30-旧通知对象绕过前台抑制](pitfalls/旧通知对象绕过前台抑制.md)

## 1. 业务需求

用户需要从顶部铃铛进入通知中心，查看近 7 天、仅本机保存的通知列表，按“全部 / 未读”筛选、全部已读、清空，并对单条通知直接完成或删除。通知按类型以信封卡片展示，点击展开正文与操作；“完成待办”完成任务后同时删除该通知，“删除”按钮同时删除该通知及其关联待办。所有通知始终写入应用内通知中心，是否再弹系统通知按类型区分：只有“任务提醒”到点才发送系统弹窗，其余类型（到期、逾期、异常、里程碑、同步离线）只保留在应用内；提醒类系统通知即使投递成功也不自动标记已读，用户通过系统通知的“完成任务/推迟15分钟”处理提醒后，该提醒从应用内通知中心移除，仅当用户划掉横幅或未处理时才保留。任务提醒的系统弹窗使用系统默认通知模板：标题为任务名，正文为计划时间，操作为系统默认按钮，不再使用自定义视图，也不显示“任务提醒”标题行、内容图标和自定义分隔线。任务提醒的提示音由应用在通知投递成功后实时合成，不新增音频资源；系统通知渠道本身不播放声音。当天到期的通知在到达截止时间后才发布，新增待办不会立即产生到期通知。提醒规则为“准时”的任务在到达截止时间后只发布“待办逾期”，不发布“待办到期”。任务完成、删除、延期或时间被修改后，其关联通知从应用内通知中心移除。应用在前台时普通通知仍只增加顶栏未读数量、不发送系统通知，也不在进入后台后补投。同步停止自动重连时写入“同步离线”通知，默认展开并提供“同步设置”按钮。任务提醒由 AlarmManager 触发，WorkManager 每 15 分钟补救一次。通知记录不参与同步。

## 2. 入口与调用链

- 入口：纸堆顶栏铃铛 → `PaperPileScreen.onNotifications` → `EasyTodoApp` 打开 `NotificationCenterScreen`。通知页保留顶栏，可搜索通知标题和正文，点击消息图标返回主页面，点击设置图标进入设置层。
- 通知页布局：`NotificationCenterScreen`（`app/src/main/java/com/easytodo/wang/ui/NotificationCenterScreen.kt:NotificationCenterScreen`）用 `Scaffold`+`TopAppBar` 保留顶栏（左侧带边框搜索框、右侧“消息”图标返回、“设置”图标进入设置层）；顶栏下方是米色内容纸（`#F5F2EC`）背景，依次显示金色衬线大标题“通知中心”、副栏（`Subbar`：`近 7 天 · 仅本机 · N 条未读/全部已读` 加右侧 46×8 航空斜纹）、筛选行（`Filters`：左侧“全部 N / 未读 N”两个 `TabButton`，右侧横向并列“全部已读 / 清空通知”两个 `LinkAction`）。`LazyColumn`+`itemsIndexed` 渲染 `app/src/main/java/com/easytodo/wang/ui/NotificationCenterScreen.kt:NotificationEnvelope`，底部 `END OF LIST · N 封` 分隔线收尾。
- 信封卡片：每条通知用 `NotificationEnvelope`（`app/src/main/java/com/easytodo/wang/ui/NotificationCenterScreen.kt:NotificationEnvelope`）呈现，`NotificationPresentation` 的 `notificationPresentation(kind)` 把类型映射为展示码、状态小字和色调；`SYNC_OFFLINE` 映射为 `SYNC_OFFLINE / 已离线` 并使用红色。卡片顶部是 4dp 航空斜纹，左侧 3dp 状态色条；折叠态显示 `色点 + code / 序号 + NEW + 发生时间` 标签行和 `类型大标题 + 状态小字`；点击切换 `AnimatedVisibility(expandVertically)` 展开正文：任务标题用红色底色高亮、正文、`截止/记录 · 状态` 元信息行，以及“完成待办/DONE”（仅 `taskId != null`，主按钮）、“同步设置/SYNC”（仅动作为 `OPEN_SYNC_SETTINGS`）与“删除/DELETE”按钮，右下角 `点击收起 · COLLAPSE` 提示。`SYNC_OFFLINE` 通知默认展开，用户进入通知中心即可看到说明和“同步设置”按钮。大标题取 `kind.label`，高亮的任务名取 `notification.title`。不再显示“来源 本机”。
- 应用启动：`EasyTodoApplication.onCreate`（`app/src/main/java/com/easytodo/wang/EasyTodoApplication.kt:onCreate`）创建“通知”和“静默通知”渠道，注册周期性和一次性补救任务。
- 前台扫描：`NotificationViewModel.init`（`app/src/main/java/com/easytodo/wang/ui/NotificationViewModel.kt:onNotificationPublished`）监听任务列表，并每分钟扫描一次；新通知通过 `onNotificationPublished` 交给系统投递器。
- 扫描规则：`scanTaskNotifications`（`app/src/main/java/com/easytodo/wang/ui/NotificationViewModel.kt:scanTaskNotifications`）生成已到达截止时间的今天到期、逾期和到达提醒时间的通知，并把任务截止时间写入 `dueAtMillis`（逾期、到期、提醒三类）；今天到期但未到截止时间的任务不发布到期通知，超过 24 小时的陈旧提醒不补发。到期类通知的类型由 `dueNotificationKind`（`app/src/main/java/com/easytodo/wang/notifications/NotificationValidity.kt:dueNotificationKind`）决定：提醒规则为“准时”的任务到点后只生成逾期，其他任务在到期当天生成到期、之后生成逾期；生成逾期时会删除同一任务遗留的到期记录。
- 提醒时间：`TodoTask.nextReminderAtMillis` 优先使用延期时间，否则按截止时间减去提醒偏移计算。
- 闹钟重排：任务变化时 `MainActivity` 调用 `ReminderScheduler.rescheduleAll`（`app/src/main/java/com/easytodo/wang/notifications/ReminderScheduler.kt:rescheduleAll`），取消已删除任务的闹钟并登记新任务。
- 闹钟触发：`ReminderReceiver`（`app/src/main/java/com/easytodo/wang/notifications/ReminderReceiver.kt:ReminderReceiver`）校验任务仍活动、提醒时间仍一致且未过期，然后发布提醒。
- 后台补救：`ReminderWorker`（`app/src/main/java/com/easytodo/wang/notifications/ReminderWorker.kt:ReminderWorker`）每 15 分钟重新加载任务、重排闹钟、扫描通知并补投未发送记录。
- 系统重排：开机、时间修改、时区修改和应用更新后，`ReminderRescheduleReceiver`（`app/src/main/java/com/easytodo/wang/notifications/ReminderRescheduleReceiver.kt:ReminderRescheduleReceiver`）重新登记周期性和一次性任务。
- 前后台状态：`MainActivity.onStart/onStop`（`app/src/main/java/com/easytodo/wang/MainActivity.kt:onStart`）更新 `AppForeground`（`app/src/main/java/com/easytodo/wang/AppForeground.kt:AppForeground`）；进程刚启动且 Activity 尚未可见时按后台处理。
- 系统投递：`SystemNotificationDispatcher.display`（`app/src/main/java/com/easytodo/wang/notifications/SystemNotificationDispatcher.kt:display`）先按通知 ID 读取仓库最新记录，再用 `usesSystemPopup(kind)`（`app/src/main/java/com/easytodo/wang/notifications/NotificationRouting.kt:usesSystemPopup`，仅 `REMINDER` 为真）判定是否走系统弹窗。非提醒类且非强制时写入 `systemNotificationSuppressed=true` 后直接返回，只留在应用内；提醒类不受前后台抑制影响（前台抑制分支带 `!reminder` 条件）。待投递查询排除被抑制记录，因此前台扫描、闹钟广播和后台补救对非提醒类一律不补投系统通知。`SystemNotificationPresenter.post`（`app/src/main/java/com/easytodo/wang/notifications/SystemNotificationPresenter.kt:post`）在提醒类通知投递成功后调用 `NotificationTone.playReminder`（`app/src/main/java/com/easytodo/wang/notifications/NotificationTone.kt:playReminder`）播放合成提示音。
- 提醒已读：`display` 里 `instant = force || reminder || 即时设置`；投递成功后 `if (instant && !reminder) markRead`，即提醒类即使弹了系统通知也不自动标记已读，未处理的提醒继续留在应用内通知中心；用户通过系统动作处理后再移除。
- 权限卷：不再提供“发送测试”入口；通知权限、精确提醒、电池优化和自启动改用固定说明与“已允许/去设置”按钮，详见 [设置资料卷](../设置资料卷/README.md)。
- 通知渠道：即时弹出发送使用高优先级“通知”渠道；关闭即时弹出后使用低优先级“静默通知”渠道。即时通知额外设置 `PRIORITY_HIGH`、振动和公开锁屏可见性，避免部分定制系统只读取通知对象参数而忽略渠道默认值。“通知”渠道不设置系统声音，任务提醒的提示音由 `NotificationTone` 在每次投递成功后用 `ToneGenerator` 合成，并在 1.5 秒内合并多次提醒。
- 通知动作：只有“任务提醒”会弹系统通知，其系统通知使用系统默认模板，提供“完成任务”和“推迟15分钟”两个系统默认动作按钮；标题为任务名，正文为“计划时间 HH:mm”（取通知发生时刻）。不再设置自定义内容视图，也不包含“任务提醒”标题行、内容图标和自定义分隔线；小图标使用 24dp 填充式单色剪影 `ic_stat_easytodo`。Android 12+ 的系统模板仍固定绘制应用名，应用无法移除（见 [2026-12-03-Android12自定义通知仍显示应用名和图标](pitfalls/Android12自定义通知仍显示应用名和图标.md)）。应用内信封提供“完成待办”（`completeTask`）、“删除”（`deleteWithTask`）；`SYNC_OFFLINE` 类型额外提供“同步设置”，点击后关闭通知中心并打开待办同步资料页。
- 同步通知：`SyncService` 的常驻通知标题为“待办同步”，正文显示已连接、尝试连接或达到重试上限，按钮为“取消连接/重新尝试”和“同步设置”；SSE 停止自动重连时写入 `SYNC_OFFLINE` 应用内通知，默认展开并带“同步设置”按钮。通知被移除或通知权限/渠道关闭时写入“需要开启通知”的应用内提醒。
- 条件更新：`NotificationActionReceiver`（`app/src/main/java/com/easytodo/wang/notifications/NotificationActionReceiver.kt:NotificationActionReceiver`）携带预期截止时间和提醒时间，分别调用 `completeTaskIfDueAt` 与 `snoozeReminderIfCurrent`，旧通知不会重复完成或延期已变化的任务；处理动作后调用 `notificationRepository.delete(id)` 移除该应用内通知记录（保留七日 dismissal），并取消系统通知、清理失效通知、重排提醒。
- 失效提醒清理：`EasyTodoApplication.cancelStaleTaskNotifications`（`app/src/main/java/com/easytodo/wang/EasyTodoApplication.kt:cancelStaleTaskNotifications`）用 `staleTaskNotifications`（`app/src/main/java/com/easytodo/wang/notifications/NotificationValidity.kt:staleTaskNotifications`）找出任务已完成、已删除、已延期或来源键变化的通知；无论提醒、到期还是逾期类型，都从应用内通知中心删除并取消系统通知。因此通过系统动作、应用内完成、列表完成或桌面小组件完成后，该任务的全部关联通知都不会继续留在通知中心；未处理且来源键仍有效的提醒保留。
- 去重与清理：`NotificationRepository.publish`（`app/src/main/java/com/easytodo/wang/data/NotificationRepository.kt:publish`）按类型和来源键去重，新增 `dueAtMillis` 参数写入记录；`deleteAll` 一次性写入七日 dismissal 记录；`delete(id)`（）只删除单条通知，把该记录转成 dismissal 保留七日，防止后续扫描重新发布同一来源键。投递状态使用 `null/false/true` 三态，`systemNotificationSuppressed` 是独立布尔字段，默认 `false`，旧通知 JSON 缺少该字段时按未抑制读取。
- 已读与动作：点击信封切换展开并调用 `markRead` 标记已读；“完成待办”调用 `completeTask`（`app/src/main/java/com/easytodo/wang/ui/NotificationViewModel.kt:completeTask`）完成关联任务后调用 `notificationRepository.delete(id)` 删除该通知记录，再交给 `onNotificationHandled` 取消系统通知；“删除”调用 `NotificationViewModel.deleteWithTask`（`app/src/main/java/com/easytodo/wang/ui/NotificationViewModel.kt:deleteWithTask`），先 `taskRepository.deleteTask(taskId)` 软删除关联待办、再 `notificationRepository.delete(id)` 删除通知、最后 `onNotificationHandled`，实现“删除该通知及其待办”。
- 失败路径：通知文件损坏时备份并回到空列表；没有通知权限或渠道被关闭时不发送系统通知，应用内记录仍保留。

## 3. 涉及文件

| 文件 | 角色 | 关键符号 | 依赖与备注 |
|---|---|---|
| `app/src/main/java/com/easytodo/wang/data/AppNotification.kt` | 通知模型 | `NotificationKind` | 类型（含 `SYNC_OFFLINE`）、动作（含 `OPEN_SYNC_SETTINGS`）、dismissal、系统投递状态、前台抑制和到期时间字段 |
| `app/src/main/java/com/easytodo/wang/data/NotificationRepository.kt` | 通知状态 | `NotificationRepository` | 去重、已读、7 天清理、dismissal、单条删除、投递状态和前台抑制 |
| `app/src/main/java/com/easytodo/wang/AppForeground.kt` | 前后台状态 | `AppForeground` | 保存当前进程是否有可见 Activity |
| `app/src/main/java/com/easytodo/wang/data/NotificationStorage.kt` | 通知持久化 | `NotificationStorage` | JSON 临时文件原子替换 |
| `app/src/main/java/com/easytodo/wang/data/TodoTask.kt` | 提醒来源 | `ReminderMode` | 提醒规则、延期时间和下一次提醒计算 |
| `app/src/main/java/com/easytodo/wang/data/TaskRepository.kt` | 条件动作 | `TaskRepository` | 按预期时间完成或延期，重复完成时清理延期 |
| `app/src/main/java/com/easytodo/wang/ui/NotificationViewModel.kt` | 前台扫描与动作 | `NotificationUiState` | 每分钟扫描、到期/逾期类型选择、清理同一任务的到期记录、未读统计、完成待办、删除通知及其待办 |
| `app/src/main/java/com/easytodo/wang/ui/NotificationCenterScreen.kt` | 通知中心界面 | `NotificationCenterScreen` | 顶栏搜索、信封卡片列表、展开正文、完成待办/删除、同步离线通知的“同步设置”、全部已读和清空 |
| `app/src/main/java/com/easytodo/wang/ui/NotificationPresentation.kt` | 展示映射纯函数 | `NotificationTone` | 通知类型到展示码、状态小字和色调，以及信封两位序号 |
| `app/src/main/java/com/easytodo/wang/notifications/ReminderScheduler.kt` | 闹钟调度 | `ReminderScheduler` | 精确/近似闹钟、取消和 SharedPreferences 登记 |
| `app/src/main/java/com/easytodo/wang/notifications/ReminderReceiver.kt` | 闹钟接收 | `ReminderReceiver` | 校验当前任务和提醒时间后发布 |
| `app/src/main/java/com/easytodo/wang/notifications/ReminderWorker.kt` | 后台补救 | `ReminderWorker` | 15 分钟周期任务和一次性重排 |
| `app/src/main/java/com/easytodo/wang/notifications/ReminderRescheduleReceiver.kt` | 系统事件重排 | `ReminderRescheduleReceiver` | 开机、时间、时区和应用更新 |
| `app/src/main/java/com/easytodo/wang/notifications/SystemNotificationDispatcher.kt` | 投递编排 | `SystemNotificationDispatcher` | 按类型分流、渠道选择、有效性校验和补投 |
| `app/src/main/java/com/easytodo/wang/notifications/NotificationRouting.kt` | 分流纯函数 | `usesSystemPopup` | 判断某类通知是否使用系统弹窗（仅提醒类） |
| `app/src/main/java/com/easytodo/wang/notifications/SystemNotificationPresenter.kt` | 系统通知 | `SystemNotificationPresenter` | 渠道、系统默认通知内容、合成提示音、应用图标小图标、打开和动作 PendingIntent |
| `app/src/main/java/com/easytodo/wang/notifications/NotificationTone.kt` | 提示音合成 | `NotificationTone` | 用 `ToneGenerator` 生成提醒提示音，控制音量与最小播放间隔 |
| `app/src/main/java/com/easytodo/wang/sync/SyncService.kt` | 同步通知 | `SyncService` | 同步前台状态通知、填充式小图标与应用大图标、取消/重试/设置动作、通知关闭提醒与 `SYNC_OFFLINE` 写入 |
| `app/src/main/res/drawable/ic_stat_easytodo.xml` | 通知小图标 | — | 24dp 白色填充剪影，用于同步前台通知和任务提醒通知 |
| `app/src/main/java/com/easytodo/wang/notifications/NotificationActionReceiver.kt` | 动作接收 | `NotificationActionReceiver` | 条件完成、条件延期、删除已处理提醒的应用内记录和取消旧通知 |
| `app/src/main/java/com/easytodo/wang/notifications/NotificationValidity.kt` | 有效性纯函数 | `dueAtMillis` | 到期通知类型选择、来源键、任务状态和日期校验，以及失效任务通知筛选 |
| `app/src/main/java/com/easytodo/wang/EasyTodoApplication.kt` | 应用装配 | `EasyTodoApplication` | 渠道、Worker、调度器、投递器、失效任务通知删除 |
| `app/src/main/java/com/easytodo/wang/MainActivity.kt` | Activity 入口 | `MainActivity` | 任务变化重排、系统通知点击路由、打开待办同步设置意图 |
| `app/src/main/java/com/easytodo/wang/ui/SettingsScreen.kt` | 权限入口 | `SettingsSection` | 通知权限、精确提醒、电池优化和自启动的“已允许/去设置”控件 |

## 4. 数据流 / 关键流程

1. 应用启动后创建渠道并登记补救任务；任务列表变化时重排全部闹钟。
2. 前台每分钟扫描和后台每 15 分钟补救使用同一扫描函数，来源键防止重复记录，任务截止时间写入通知记录的 `dueAtMillis`。
3. 新记录先写入通知 JSON 和未读角标；`display` 用 `usesSystemPopup(kind)` 判定：非提醒类直接标记 `systemNotificationSuppressed` 后只留在应用内，不弹系统通知。
4. 提醒类不受前台抑制拦截；投递时校验任务有效性并调用 `SystemNotificationPresenter.post`，成功后更新三态投递状态但不自动标记已读，未处理的提醒继续留在通知中心未读，用户通过系统动作处理后才移除。旧记录 `null` 不补投，明确失败的 `false` 才在 24 小时内补投，被抑制的记录始终不补投。
5. 系统通知动作只在预期截止时间或提醒时间仍一致时修改任务，修改后删除该应用内通知记录、重排闹钟并取消失效通知；任务完成、删除或延期导致来源键失效时，`cancelStaleTaskNotifications` 也会把提醒类记录从通知中心移除。
6. 用户在信封上“删除”会先软删除关联待办、再删除通知记录（保留七日 dismissal），防止同来源键重新发布；“清空通知中心”同样取消系统通知并保留七日 dismissal 记录。
7. 用户在信封上“完成待办”会完成关联待办并删除该通知记录（保留七日 dismissal）；已完成的到期、逾期和提醒通知不会继续留在通知中心。

## 5. 对外接口

- HTTP：无。
- 事件：AlarmManager 广播、WorkManager 周期任务、系统通知 PendingIntent。
- 定时任务：前台每分钟扫描；WorkManager 每 15 分钟补救；AlarmManager 按任务提醒时间触发。
- 系统通知：Android NotificationChannel 与 NotificationManagerCompat。
- 页面入口：七纸舞台顶栏铃铛或系统通知点击。

## 6. 配置与依赖

- 环境变量：空。
- 第三方：空；使用 Android AlarmManager、WorkManager 和 NotificationManagerCompat。
- 数据表：空。
- 文件：应用私有目录中的通知 JSON；SharedPreferences `reminder_alarms` 保存已登记任务 ID。
- 系统权限：`POST_NOTIFICATIONS`、`SCHEDULE_EXACT_ALARM`、`RECEIVE_BOOT_COMPLETED`。

## 7. 已知限制与注意事项

- 未授予精确闹钟权限或系统抛出 `SecurityException` 时使用近似闹钟，不承诺准时；`targetSdk` 为 37 且仅声明 `SCHEDULE_EXACT_ALARM` 时默认不授予，闹钟带有系统计算的时间窗口，会被待机分级和省电策略推迟，实测可能延迟 1 分钟以上。
- WorkManager 周期任务受系统省电和后台限制，15 分钟只是请求间隔，不保证固定时刻执行。
- 通知权限或渠道被关闭后只保留应用内通知中心，不发送系统通知。
- 前台轮询不保证秒级触发；超过 24 小时的提醒不补发。
- 系统弹窗只用于“任务提醒”；到期、逾期、异常、里程碑只在应用内通知中心提示，不会弹系统通知。
- 通知中心的“删除”会级联软删除该通知关联的待办（进回收站），不仅删除记录；无关联待办的通知只删除记录本身。
- 前后台状态按 Activity 可见性判断；多窗口、画中画或厂商进程管理可能影响系统投递时机。
- 系统弹窗横幅已在 stock Android 上验证；MIUI 仍需确认渠道横幅开关、应用通知重要性和厂商弹窗权限。判断依据不能只看 `systemNotificationPosted=true`，该值只表示 `notify()` 调用成功，SystemUI 仍可能撤销整条通知。
- 提醒提示音由应用进程在系统通知投递成功后合成，通知渠道本身不播放声音；通知权限或渠道被关闭时不会播放。已安装旧版本可能保留“通知”渠道的旧声音，需要清除应用数据或重新创建渠道后才会完全静默。
- 系统弹窗使用系统默认模板，应用名由系统绘制，应用只控制小图标、标题、正文和动作按钮；不再维护自定义通知布局。
- Android 12 起，targetSdk 31+ 的系统通知模板固定显示应用名，无法由应用移除；任务提醒只调整标题、正文和动作。
- 同步前台服务必须常驻一条通知；通知被用户移除或通知权限/渠道关闭时，只能在应用内通知中心提示，无法强制恢复系统通知。
- 应用主界面默认不出现在最近任务列表，用户只能通过桌面图标或通知返回；该行为由权限页“最近任务”开关控制，关闭后应用会出现在最近任务列表。

## 8. 业务规则

- [INV-004](../../invariants.md) —— 通知只保留近 7 天，同类型同来源键不得重复保存。
- [INV-011](../../invariants.md) —— 系统通知动作必须带预期值，只在当前值一致时执行。
- [INV-012](../../invariants.md) —— 清空保留 dismissal 记录；旧记录不得补投。
- [INV-013](../../invariants.md) —— 前台产生的通知标记为不投递，投递前按 ID 读最新记录。
- [INV-015](../../invariants.md) —— 自定义通知布局只能用 RemoteViews 白名单控件。
- [INV-016](../../invariants.md) —— 任务提醒被处理后必须从通知中心移除。
- [INV-025](../../invariants.md) —— 今天到期的通知必须等截止时间到达后才发布。
- [INV-026](../../invariants.md) —— 系统通知小图标用 24dp 单色填充剪影，不用自适应图标。
- [INV-036](../../invariants.md) —— 准时提醒到点后只保留逾期通知，不再保留到期通知。
- [INV-037](../../invariants.md) —— 任务完成、删除、延期或改时间后删除其全部关联通知。

## 9. 设计理由

- [Android提醒使用闹钟与后台补救](decisions/Android提醒使用闹钟与后台补救.md) —— 精确闹钟为主，WorkManager 周期扫描补救漏发提醒。
- [通知按应用前后台分流](decisions/通知按应用前后台分流.md) —— 前台产生不投系统通知，只有任务提醒走系统弹窗。
- [系统提醒提示音由应用实时合成](decisions/系统提醒提示音由应用实时合成.md) —— 提示音由应用用 `ToneGenerator` 合成，不依赖渠道声音。

## 10. 已知坑点

- [旧通知对象绕过前台抑制](pitfalls/旧通知对象绕过前台抑制.md) —— 投递入口必须按通知 ID 读仓库最新记录，不能用旧对象。
- [自定义通知布局使用非白名单控件导致通知被撤销](pitfalls/自定义通知布局使用非白名单控件导致通知被撤销.md) —— 自定义布局中的裸 `View` 会让 SystemUI 撤销整条通知。
- [Android12自定义通知仍显示应用名和图标](pitfalls/Android12自定义通知仍显示应用名和图标.md) —— Android 12 起系统模板固定显示应用名，不能承诺隐藏。
- [通知小图标显示系统默认图标](pitfalls/通知小图标显示系统默认图标.md) —— 小图标必须是 24dp 单色填充剪影，描边资源会回落默认图标。
