# 局域网同步

- 最后校验：2026-12-29（@ `main`）
- 状态：开发中（安卓客户端按 v3 协议实现发件箱上传与确认；Windows 主机为 v3）
- 关联坑点：[2026-12-02-客户端回传远端结果形成回声同步](pitfalls/客户端回传远端结果形成回声同步.md)、[2026-12-03-连接成功但同步前台服务未启动](pitfalls/连接成功但同步前台服务未启动.md)、[手机热点下扫描不到主机](pitfalls/手机热点下扫描不到主机.md)、[2026-12-03-Android12自定义通知仍显示应用名和图标](../通知中心/pitfalls/Android12自定义通知仍显示应用名和图标.md)、[2026-12-03-通知小图标显示系统默认图标](../通知中心/pitfalls/通知小图标显示系统默认图标.md)
- 协议版本：3。端点与 JSON 字段形状不变；配对 HMAC 原文前缀仍为 `easytodo-pair-v2`。

## 1. 业务需求

同一局域网内，一台 Windows 电脑作为唯一同步主机，安卓手机作为客户端，只同步 `TodoTask` 待办数据；不传设置、画布布局、AI 配置、通知状态或凭据。客户端通过“扫描主机”按钮执行 mDNS 与 UDP 广播发现，找到的主机以列表展示主机名和地址；扫描过程中按钮显示“正在扫描局域网…”，不显示辅助说明文字；扫描完成且没有主机时按钮显示“未发现主机，点击重新扫描”。也可展开“手动添加”只输入 IP，端口固定为 58080。点击主机行的“连接”弹出六位 PIN 输入框，配对成功后同一行的按钮变为“断开连接”和“删除配对”，断开需要连续点击两次；未连接的主机行同时提供“删除主机”，点击后移除该主机及其配对信息，下次连接需重新输入 PIN 配对。连接新主机不会删除之前连接过的主机，待办同步页的主机列表保留最近连接过的主机并在其后列出扫描发现的主机；最近连接过的主机点击“连接”直接使用已保存的设备令牌重连，不再弹出 PIN 输入框。获得长期设备令牌后建立由手机主动发起的 SSE 长连接。本地每次新增、修改、删除先写入持久化发件箱，再写任务表；同步只上传发件箱中的任务快照，主机确认后才删除对应操作。连接主机后，发件箱中的本地操作与主机变更按记录级 LWW 自动合并，不再询问首次连接偏好。单次最多上传 1000 条，剩余操作继续下一轮；网络或保存失败保留发件箱并稍后重试。SSE 由前台服务保持，通知显示连接状态；停止自动重连后在应用内通知中心提示离线。任务裁决仍在主机，手机只应用权威结果。

连接成功且运行时状态为在线后，主机行只显示主机名和地址，不再显示“已连接”“已同步”等状态小字，按钮为“断开连接”和“删除配对”；已配对主机离线或出错时，主机名右侧显示错误图标，点击弹出“连接错误”对话框查看错误原因：主机名加粗，地址用弱化色，错误信息用红色，底部只有一个金色的“关闭”按钮；按钮恢复为“连接”，并在“连接”旁显示“删除主机”；点击“连接”后到真正在线之前只显示禁用态的“连接中”，不提前显示断开、删除配对与删除主机。“手动添加”折叠区标题左侧用实心三角形指示状态：收起时指向右，展开时指向下。Android 桌面长按应用图标时，动态快捷方式列出最近使用过的主机，菜单文字为“连接主机：主机名”；点击后由透明跳板启动同步前台服务并直接连接，不打开主界面。

## 2. 入口与调用链

- 设置入口：设置资料卷“资料 03 · 待办同步”纸（`SettingsSection.SYNC`）→ `SyncSettingsDocument`（`app/src/main/java/com/easytodo/wang/ui/SyncSettingsScreen.kt:SyncSettingsDocument`）→ `SyncViewModel` → `SyncClientController`。页面以“扫描主机”按钮开始，下方是主机列表（已配对主机置顶，其后保留最近连接过的主机，再接扫描候选）与“手动添加”折叠区；按钮文案由 `syncScanButtonText`（`app/src/main/java/com/easytodo/wang/ui/SyncHostList.kt:syncScanButtonText`）决定：扫描中显示“正在扫描局域网…”，扫描完成且无主机时显示“未发现主机，点击重新扫描”，其余情况显示“扫描主机”，按钮下方不显示发现辅助说明；从未连接过的主机点击“连接”弹出六位下划线 PIN 输入框，确认后调用 `pair`；最近连接过的主机由 `hasStoredPairing`（`app/src/main/java/com/easytodo/wang/ui/SyncHostList.kt:hasStoredPairing`）判定，点击“连接”调用 `connectToRecentHost` 使用已保存令牌直接重连。主机行按钮由 `syncHostAction`（`app/src/main/java/com/easytodo/wang/ui/SyncHostList.kt:syncHostAction`）按运行时状态决定：未配对或已配对但离线/出错时为“连接”并附带“删除主机”；在线时为“断开连接”和“删除配对”，断开需要两次点击（3 秒内第二次点击才执行）；连接过程中为禁用态“连接中”。删除主机调用 `SyncClientController.deleteHost`（`app/src/main/java/com/easytodo/wang/sync/SyncClientController.kt:deleteHost`）：移除最近主机与扫描结果，删除当前主机时还会断开连接并清空令牌，下次连接重新走 PIN 配对。已配对主机离线或出错时，`app/src/main/java/com/easytodo/wang/ui/SyncHostList.kt:syncHostError` 给出错误文本，主机名右侧显示错误图标，点击后弹出共用确认弹窗 `PaperConfirmDialog` 显示原因（标题「连接错误」，正文由 `ConfirmDialogCopy.connectionErrorMessage` 生成），地址行保持正常显示。“手动添加”标题左侧用实心三角形指示展开状态。页面还提供最近同步、手动同步按钮、设备名弹窗修改与设备 ID。
- 首页同步：纸堆顶栏同步按钮 → `PaperPileScreen.onSyncNow` → `EasyTodoApp`（`app/src/main/java/com/easytodo/wang/ui/TaskScreens.kt:EasyTodoApp`）调用 `SyncViewModel.syncNow`（`app/src/main/java/com/easytodo/wang/ui/SyncViewModel.kt:syncNow`）→ `SyncClientController.syncNow`（`app/src/main/java/com/easytodo/wang/sync/SyncClientController.kt:syncNow`）；返回 `null` 时显示“同步成功”，否则显示“同步失败：原因”。未启用、未配对或没有主机地址时直接返回“请先在设置中配对并连接主机”。结果用首页与设置页共用的 `SettingsToast`（`app/src/main/java/com/easytodo/wang/ui/SettingsScreen.kt:SettingsToast`）在顶栏下方显示 3 秒，随后自动清除（`app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt:searchResults`）。
- 应用装配：`EasyTodoApplication.syncController`（`app/src/main/java/com/easytodo/wang/EasyTodoApplication.kt:syncController`）以应用私有目录的 sync-state.json 创建控制器，并注入带 sync-outbox.json 的 `TaskRepository`；`MainActivity` 创建 `SyncViewModel`（`app/src/main/java/com/easytodo/wang/MainActivity.kt:MainActivity`），并收集 `runtime.recentHosts` 发布桌面快捷方式。
- 初始化：`SyncClientController.initialize`（`app/src/main/java/com/easytodo/wang/sync/SyncClientController.kt:initialize`）读取并补全设备 ID/设备名，确保任务仓库完成发件箱恢复，注册发件箱监听和默认网络回调；已启用且已配对时尝试连接。首次升级后 `recentHosts` 为空且已有配对时，用当前主机补登记一条最近主机。
- 最近主机：`SyncState.recentHosts`（`app/src/main/java/com/easytodo/wang/sync/SyncModels.kt:recentHosts`）保存主机地址、主机名、设备令牌、`storeId` 与最近使用时间；`mergeRecentSyncHost`（`app/src/main/java/com/easytodo/wang/sync/SyncRecentHosts.kt:mergeRecentSyncHost`）按地址去重、刷新凭证并按时间倒序截断到 5 条。配对成功与每次连接成功都写入最近主机；最近主机同时显示在待办同步页的主机列表中，连接新主机时保留旧主机记录，清除配对或删除主机时才移除对应记录。
- 桌面快捷方式：`SyncShortcuts.publish`（`app/src/main/java/com/easytodo/wang/sync/SyncShortcuts.kt:publish`）把最近主机转换为最多 3 个动态快捷方式，标签为“连接主机：主机名”，指向透明 Activity `SyncShortcutActivity`（`app/src/main/java/com/easytodo/wang/sync/SyncShortcutActivity.kt:SyncShortcutActivity`）。该 Activity 读取主机地址后调用 `SyncService.connectRecentHost`，启动前台服务并立即结束，不显示主界面。`SyncService` 的 `ACTION_CONNECT_RECENT_HOST` 分支先执行 `initialize`，再调用 `connectToRecentHost`（`app/src/main/java/com/easytodo/wang/sync/SyncClientController.kt:connectToRecentHost`）；切换到其他最近主机时重置游标、最近同步时间和 `resetRequired`，随后走全量合并。找不到可用令牌时提示“该主机需要重新配对”。
- 发件箱写入：`TaskRepository` 的本地写路径在 `mutate`（`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:mutate`）中比较新旧任务，`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:enqueueLocalChanges` 把变化任务追加为 `TaskOutboxOperation`，先写 sync-outbox.json，再写任务表。首次升级没有发件箱时，`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:loadOutboxLocked` 把现有任务登记为待发一次；启动时若任务表缺少发件箱中的操作，先补写任务表。
- 发现主机：`SyncSettingsDocument` 的“扫描主机”按钮调用 `discover` → `SyncDiscovery`（`app/src/main/java/com/easytodo/wang/sync/SyncDiscovery.kt:SyncDiscovery`）并行执行 UDP 广播与 NsdManager mDNS 扫描，候选逐个请求 `/health` 校验协议版本 3、`storeId` 与 `deviceId` 后才显示。UDP 发现先通过 `localBroadcastTargets` 枚举启用且非回环网卡的 IPv4 地址与广播地址，再用 `interfaceBroadcastTargets` 去重；广播地址缺失时由 `subnetBroadcast`（`app/src/main/java/com/easytodo/wang/sync/SyncDiscovery.kt:subnetBroadcast`）按前缀长度计算。`SyncDiscovery.udpCandidates` 为每个网卡绑定本机地址后向子网广播地址发送发现请求，同时保留未绑定套接字的全局 `255.255.255.255` 广播，确保手机开热点且默认网络为蜂窝网络时广播仍从热点网卡发出。主机列表由 `syncHostEntries`（`app/src/main/java/com/easytodo/wang/ui/SyncHostList.kt:syncHostEntries`）生成：当前已配对主机排第一，其后按最近使用时间列出 `recentHosts` 中连接过的主机，最后是扫描候选，三者按地址去重。主机名优先取扫描结果，其次取当前配对名称或最近主机名称，最后回退到地址；扫描候选没有名称且无最近主机记录时显示“未知主机”。“手动添加”用 `manualHostUrl` 只接受 IP 并补全 `http://` 与端口 58080，加入列表后与扫描结果同样去重。
- 配对：`pair(pin, hostUrl)`（`app/src/main/java/com/easytodo/wang/sync/SyncClientController.kt:pair`）先 `/health` 校验协议版本 3，再 `/pair/challenge` 获取一次性挑战；`SyncCrypto.pairProof` 按 `easytodo-pair-v2` 消息做 HMAC-SHA256，提交 `/pair/confirm`；成功后保存令牌、`storeId` 和主机名，清空游标、最近同步时间和重置标记，并把该主机写入最近主机。PIN 输入框在弹窗中显示，输满六位后可点击“连接”提交；配对失败在“最近错误”行显示原因。
- 连接：`startConnection`（`app/src/main/java/com/easytodo/wang/sync/SyncClientController.kt:startConnection`）读取 `/health`，设置主机名，启动前台服务；`storeId` 与本地不同时清空游标、最近同步时间并标记全量重置；连接成功后刷新最近主机记录，随后启动 SSE、30 秒心跳，并按游标、30 天间隔或重置标记触发对账。连接请求完成前状态保持 `CONNECTING`，主机行据此只显示“连接中”。
- 上行触发：`observeOutbox`（`app/src/main/java/com/easytodo/wang/sync/SyncClientController.kt:observeOutbox`）只监听发件箱变化信号，30 秒防抖后对账；应用远端结果不产生发件箱操作，因此界面、通知和桌面小组件刷新不会触发上传。
- 下行通知：SSE 事件 `ready`/`revision` 只携带 revision；revision 大于本地游标时立即对账。心跳每 30 秒返回 revision，落后时同样对账。重复 revision 或空变更且主机未领先时跳过请求。
- 对账：`reconcile`（`app/src/main/java/com/easytodo/wang/sync/SyncClientController.kt:reconcile`）在实例级互斥锁内从发件箱取最多 1000 条操作（`takeSyncBatch`，`app/src/main/java/com/easytodo/wang/sync/SyncModels.kt:takeSyncBatch`），组装 `SyncRequest` 调用 `/sync`；请求期间新增的操作不在本次确认范围内。返回 `null` 表示成功，返回字符串为失败原因；对账期间不修改连接状态，只更新运行时提示文字。
- 应用结果：`applyResponse`（`app/src/main/java/com/easytodo/wang/sync/SyncClientController.kt:applyResponse`）先按 `resetRequired` 或 `storeId` 变化用主机集合替换本地并叠回未发送操作，否则按 `updatedAt` 做记录级 LWW；`TaskRepository.applySyncResponse`（`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:applySyncResponse`）写入任务表且不产生发件箱操作。任务表写成功后只确认本次发送的操作 ID，再推进游标、`storeId`、最近成功时间与主机名。
- 批量与失败：本次未发送的操作继续留在发件箱并触发下一轮；网络、超时或保存失败保留发件箱，15 秒后重试。`/sync` 返回 409 时回读 health、清空游标并改走全量，发件箱保留。
- 连接维护：SSE 异常按 2 秒（前 5 分钟）、60 秒（5–15 分钟）、120 秒退避，超过 15 分钟停止自动重连并置 `retryStopped`；401/403 停止并提示重新配对或设备被撤销；网络恢复时重新健康检查并连接。
- 断开：手动断开停止 SSE、心跳和防抖，持久化 `enabled=false`，停止前台服务并尽力发送 `/disconnect`；清除配对会清空令牌、`storeId`、游标和最近同步时间，但保留本地任务与发件箱。
- 前台服务：`SyncService`（`app/src/main/java/com/easytodo/wang/sync/SyncService.kt:SyncService`）以 `dataSync` 类型保持进程，通知标题为“待办同步”，小图标为 24dp 填充式单色剪影 `ic_stat_easytodo`，大图标为应用启动图标，正文显示已连接、尝试连接或达到重试上限；已连接/连接中提供“取消连接”，停止重试时提供“重新尝试”，两种情况都提供“同步设置”跳转资料页。通知被移除、应用通知或渠道被关闭时，在应用内通知中心写入“需要开启通知”。
- 离线提醒：SSE 停止自动重连时，`SyncService` 写入 `SYNC_OFFLINE` 应用内通知（`NotificationKind.SYNC_OFFLINE`），默认展开，提供“同步设置”和“删除”按钮。
- 失败路径：无法连接时状态转为离线并显示错误；鉴权失败转为错误并停止自动重连；损坏的同步状态文件备份后回到空状态；损坏的发件箱按首次升级处理并重新登记任务。

## 3. 涉及文件

| 文件 | 角色 | 关键符号 | 依赖与备注 |
|---|---|---|
| `app/src/main/java/com/easytodo/wang/data/TaskOutbox.kt` | 发件箱模型与持久化 | `TaskOutboxOperation` | 操作 ID、完整任务快照、入队时间；JSON 原子读写 |
| `app/src/main/java/com/easytodo/wang/data/TaskRepository.kt` | 任务与发件箱事务层 | `TaskRepository` | 本地写先发件箱后任务表、启动补写、发件箱读取与确认、远端写入口 |
| `app/src/main/java/com/easytodo/wang/sync/SyncClientController.kt` | 客户端控制器 | `SyncClientController` | 配对、连接、SSE、心跳、发件箱对账、重试、离线状态与结果应用；发现完成后置 `discoveryAttempted`；手动同步返回成功或失败原因 |
| `app/src/main/java/com/easytodo/wang/sync/SyncApi.kt` | HTTP 与 SSE 客户端 | `SyncHttpException` | 端点、鉴权头、超时、错误解析与地址规范化 |
| `app/src/main/java/com/easytodo/wang/sync/SyncDiscovery.kt` | 设备发现 | `SyncDiscovery` | UDP 广播（逐网卡绑定本机地址发送子网广播与全局广播）、mDNS 扫描、组播锁与候选生成；协议版本 3 过滤 |
| `app/src/main/java/com/easytodo/wang/sync/SyncCrypto.kt` | 配对证明 | `SyncCrypto` | PIN 的 HMAC-SHA256 与随机 nonce |
| `app/src/main/java/com/easytodo/wang/sync/SyncModels.kt` | 协议与运行时模型 | `SyncState` | DTO、状态、运行时状态（含主机名）、任务映射、批次与对账判断纯函数 |
| `app/src/main/java/com/easytodo/wang/sync/SyncStateStore.kt` | 状态持久化 | `SyncStateStore` | sync-state.json 原子读写 |
| `app/src/main/java/com/easytodo/wang/sync/SyncService.kt` | 同步前台服务 | `SyncService` | `dataSync` 常驻通知、连接状态、取消/重试/设置动作、通知关闭、离线提醒与最近主机连接动作 |
| `app/src/main/java/com/easytodo/wang/sync/SyncRecentHosts.kt` | 最近主机纯函数 | `recentHosts` | 地址归一化、去重、最近使用排序、截断和快捷方式候选 |
| `app/src/main/java/com/easytodo/wang/sync/SyncShortcuts.kt` | 桌面快捷方式 | `SyncShortcuts` | 把最近主机发布为动态快捷方式，标签为“连接主机：主机名” |
| `app/src/main/java/com/easytodo/wang/sync/SyncShortcutActivity.kt` | 快捷方式跳板 | `SyncShortcutActivity` | 透明 Activity，启动同步服务连接主机后立即结束 |
| `app/src/main/java/com/easytodo/wang/ui/SyncViewModel.kt` | 同步界面状态 | `SyncViewModel` | 暴露运行时状态并转发用户动作；手动同步回传结果 |
| `app/src/main/java/com/easytodo/wang/ui/SyncSettingsScreen.kt` | 待办同步资料页 | `SyncSettingsDocument` | 扫描主机按钮文案、主机列表、手动添加（三角形折叠指示）、PIN 配对弹窗、最近主机免 PIN 重连、按连接状态切换按钮、错误图标与弹窗、设备名修改、最近同步与“手动同步”按钮 |
| `app/src/main/java/com/easytodo/wang/ui/SyncHostList.kt` | 主机列表纯函数 | `SyncHostEntry` | 当前配对主机置顶、保留最近主机并合并扫描候选去重、`hasStoredPairing` 判定免 PIN 重连、手动 IP 补全协议与端口；`syncScanButtonText` 生成扫描/扫描中/未发现主机重扫按钮文案；按 `ONLINE` 判定连接状态并给出主机按钮与错误信息 |
| `app/src/main/java/com/easytodo/wang/ui/PaperConfirmDialog.kt` | 连接错误确认弹窗 | `DialogTextTone` | 共用确认弹窗；主机名加粗、地址弱化、错误红色，单个「关闭」按钮 |
| `app/src/main/java/com/easytodo/wang/ui/SettingsScreen.kt` | 设置资料卷 | `SettingsSection` | 四卷结构与“待办同步”分类；`SettingsToast` 与首页同步结果共用 |
| `app/src/main/java/com/easytodo/wang/ui/TaskScreens.kt` | 页面宿主 | `PendingTimeEdit` | 传入同步 ViewModel；处理打开待办同步页、添加任务与首页手动同步结果 |
| `app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt` | 顶栏 | `SearchResultRow` | 铃铛左侧的同步图标，点击立即同步；在顶栏下方显示同步结果 3 秒 |
| `app/src/main/java/com/easytodo/wang/data/AppNotification.kt` | 通知类型 | `NotificationKind` | `SYNC_OFFLINE` 与 `OPEN_SYNC_SETTINGS` |
| `app/src/main/java/com/easytodo/wang/ui/NotificationCenterScreen.kt` | 应用内通知中心 | `ContentPaper` | 同步离线通知默认展开与“同步设置”按钮 |
| `app/src/main/java/com/easytodo/wang/EasyTodoApplication.kt` | 应用装配 | `EasyTodoApplication` | 创建控制器与发件箱存储 |
| `app/src/main/java/com/easytodo/wang/MainActivity.kt` | Activity 入口 | `MainActivity` | 创建同步 ViewModel；处理打开待办同步设置、添加任务和旧版快捷方式意图；收集最近主机并发布桌面快捷方式 |
| `app/src/main/AndroidManifest.xml` | 系统登记 | — | 网络、组播、前台服务权限与明文流量开关；登记快捷方式透明跳板 Activity；主界面最近任务可见性由设置值在运行时控制 |

## 4. 数据流 / 关键流程

1. 用户在“待办同步”资料页填写或发现主机地址，输入主机显示的六位 PIN；输满六位自动发起配对。点击列表中最近连接过的主机“连接”时直接使用已保存令牌重连，不进入 PIN 配对。
2. 客户端请求挑战并用 PIN 计算证明，主机校验后签发设备令牌；令牌、`storeId` 与主机名写入 sync-state.json。
3. 客户端读取 `/health` 对齐 `storeId`，启动前台服务、SSE 与心跳；首次同步直接把发件箱中的本地操作与主机集合按 LWW 合并。
4. 本地任务修改经 `TaskRepository` 先写发件箱、再写任务表；发件箱信号触发 30 秒防抖，随后取最多 1000 条操作上传。
5. 主机完成 LWW 与墓碑级联后返回权威集合；客户端整体替换（重置）或按 `updatedAt` 合并，保留远端时间与墓碑，并保留未发送操作。
6. 客户端只确认本次发送的操作并推进游标；请求期间新增或超过 1000 条的剩余操作继续下一轮。
7. 主机提交后通过 SSE 推送 revision；客户端发现落后立即对账。同一 revision 只处理一次，远端应用不产生上行操作。
8. 安全边界：PIN 只用于一次性挑战，请求使用 Bearer 令牌；未配对或令牌失效时同步、SSE 与心跳失败；不得记录 PIN、令牌或任务内容。
9. 最近主机快捷方式：`MainActivity` 收集运行时最近主机并发布动态快捷方式；用户从桌面长按菜单点击后，`SyncShortcutActivity` 启动前台服务并结束，服务先 `initialize` 再 `connectToRecentHost`。目标主机不是当前主机时重置游标与重置标记，按全量对账合并。
10. 首页手动同步：点击顶栏同步图标后直接调用 `syncNow`，结果不写入通知，也不进入同步前台通知；成功或失败原因只在首页用 3 秒 Toast 提示。对账期间不切换到 `CONNECTING`；请求失败仍按连接错误更新运行时状态和最近错误，主机行据此显示错误图标并恢复“连接”。

## 5. 对外接口

- HTTP/SSE：局域网 Windows 主机 `/api/v1/health`、`/pair/challenge`、`/pair/confirm`、`/events`、`/sync`、`/heartbeat`、`/disconnect`；协议版本 3，契约登记在 [interfaces](../../interfaces.md#局域网同步主机windows)。
- 事件：Android 网络可用回调触发重新连接；发件箱变化触发防抖；SSE revision 与心跳触发对账。
- 定时任务：心跳 30 秒；本地变更防抖 30 秒；失败重试 15 秒；SSE 重连退避。
- 页面入口：设置资料卷“待办同步”纸；顶栏同步图标；同步前台通知与同步离线通知中的“同步设置”；Android 桌面长按应用图标的“连接主机：主机名”快捷方式。

## 6. 配置与依赖

- 环境变量：空 —— 不读取环境变量。
- 第三方：OkHttp（HTTP/SSE）、kotlinx.serialization（协议 JSON）、Android `NsdManager` 与 `WifiManager.MulticastLock`（发现）。
- 数据表：空 —— 使用应用私有目录中的 JSON 文件。
- 文件：sync-state.json（设备 ID、设备名、主机地址与主机名、令牌、`storeId`、游标、最近同步时间、启用状态与最近主机列表）；sync-outbox.json（待发操作）。
- 系统权限：`INTERNET`、`ACCESS_NETWORK_STATE`、`ACCESS_WIFI_STATE`、`CHANGE_WIFI_MULTICAST_STATE`、`FOREGROUND_SERVICE`、`FOREGROUND_SERVICE_DATA_SYNC`、`POST_NOTIFICATIONS`；应用声明 `usesCleartextTraffic` 以访问局域网 HTTP。

## 7. 已知限制与注意事项

- 任务 JSON 按 Windows `TodoTask` 契约映射；Windows 完成态只有 `status`，安卓回填 `completedAtMillis=updatedAt`，完成时间精度会丢失。
- 明文 HTTP 仅适用于可信局域网，未做应用层加密或 TLS。
- UDP 发现会逐网卡绑定本机 IPv4 地址，向各网卡子网广播地址与 `255.255.255.255` 发送请求，并监听全部套接字的应答；mDNS 使用已弃用的 `resolveService`。手机热点场景已按网卡子网广播修复，真机复测待补 ?
- 前台服务为 `dataSync` 类型，受系统每日运行时长和电池策略限制；通知使用系统默认模板，Android 12+ 系统头部的应用名无法由应用移除，只保留应用图标剪影作为小图标。
- 后台应用远端任务后不会立即重排本地提醒或刷新桌面小组件，需等待应用前台收集或下一次调度。
- 同步前台通知被用户移除或通知被关闭时，后台 SSE 仍可能继续运行，但用户无法从通知栏看到状态；应用内通知中心的提醒依赖服务存活与运行时代码。
- 发件箱保留全部未确认操作；长时间离线后操作数量增长，首次上传会按 1000 条分批进行。
- 主界面默认不出现在最近任务列表，用户只能从桌面图标或通知返回；该行为由权限页“最近任务”开关控制，关闭后应用会出现在最近任务列表，可能被用户清除进程。部分厂商清理工具仍可能强制停止进程。
- 最近主机桌面快捷方式依赖桌面支持动态快捷方式；只有成功配对或连接过的主机才会出现，最多 3 个。快捷方式把设备令牌保存在 sync-state.json 的最近主机列表中，清除配对或删除主机会移除对应记录。待办同步页的主机列表同样保留最近主机，最多保留 5 条；最近主机点击“连接”直接使用已保存令牌重连，令牌失效时显示连接错误，需要删除主机后重新配对。
- 快捷方式通过透明 Activity 启动前台服务，不打开主界面；Android 12+ 可能在进程冷启动时短暂显示系统启动画面，无法完全去掉。
- 已连接主机行不显示状态小字；离线或错误状态在主机名右侧显示错误图标，点击弹窗查看原因，地址保持显示；非配对主机的配对错误仍只显示在“最近错误”行。
- 主机按钮只在真正在线时显示“断开连接/删除配对”；连接过程中只显示“连接中”，避免主机未启动时提前出现断开入口；未连接（含离线、出错、未配对）时在“连接”旁显示“删除主机”，删除会移除最近主机与扫描结果，当前主机会清空令牌并要求重新输入 PIN 配对。首页手动同步的结果只显示 3 秒，不写入通知中心。连接新主机后旧主机仍保留在最近主机和主机列表中；主机列表中的最近主机点击“连接”直接重连，不弹出 PIN 输入框。
- 未运行双端联调测试；本轮验证基于模拟器与单元测试。

## 8. 业务规则

- [INV-017](../../invariants.md) —— 同步只传输任务，设置、密钥、通知和布局都不进入同步。
- [INV-018](../../invariants.md) —— 主机是唯一权威，应用远端结果必须保留其 `updatedAt` 与墓碑。
- [INV-019](../../invariants.md) —— PIN、令牌与任务内容不得写入日志或错误消息。
- [INV-020](../../invariants.md) —— 用户手动断开后不得自动重连。
- [INV-022](../../invariants.md) —— 只确认本次实际发送的操作 ID，请求期间新增操作继续保留。
- [INV-023](../../invariants.md) —— 应用远端结果不得产生发件箱操作。
- [INV-024](../../invariants.md) —— 发现、健康检查与配对只接受协议版本 3。

## 9. 设计理由

- [安卓同步按v2协议只实现客户端角色](decisions/安卓同步按v2协议只实现客户端角色.md) —— v2 快照差异上传方案已被 v3 发件箱模型取代，仅存档。
- [同步前台通知保留常驻并提供状态](decisions/同步前台通知保留常驻并提供状态.md) —— 同步前台服务保留常驻通知并显示连接状态。
- [安卓同步改为发件箱确认模型](decisions/安卓同步改为发件箱确认模型.md) —— 客户端只上传发件箱并按操作确认，避免回声与漏编辑。
- [桌面快捷方式使用透明跳板连接主机](decisions/桌面快捷方式使用透明跳板连接主机.md) —— 最近主机发布为动态快捷方式，经透明 Activity 直接连接。

## 10. 已知坑点

- [客户端回传远端结果形成回声同步](pitfalls/客户端回传远端结果形成回声同步.md) —— 远端应用若触发本地变更监听，会把刚拉回的数据再上传。
- [明文HTTP被系统默认拦截导致同步失败](pitfalls/明文HTTP被系统默认拦截导致同步失败.md) —— targetSdk 28 起必须显式允许局域网明文 HTTP。
- [连接成功但同步前台服务未启动](pitfalls/连接成功但同步前台服务未启动.md) —— 连接入口必须自己启动前台服务，不能依赖 Activity 时序。
- [手机热点下扫描不到主机](pitfalls/手机热点下扫描不到主机.md) —— 手机开热点时默认网络仍是蜂窝网络，UDP 发现必须逐网卡绑定地址发送子网广播。
