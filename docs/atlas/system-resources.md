# 系统资源清单

- 最后校验：2026-12-08
- 适用项目类型：C 端客户端（桌面 App、移动 App、CLI 工具、浏览器扩展）

## 环境变量

空 —— 应用不读取或设置环境变量。

## 注册表（仅 Windows）

空 —— 安卓应用不访问 Windows 注册表。

## 文件与目录

| 路径 | 内容 | 何时创建 | 是否必须保留 | 卸载 / 退出时是否清除 |
|---|---|---|---|---|
| /data/user/0/com.easytodo.wang/files/tasks.json | 本地任务列表 | 首次保存或修改任务时 | 是 | 卸载时由系统清除 |
| /data/user/0/com.easytodo.wang/files/tasks.json.tmp | 写入临时文件 | 每次保存时 | 否 | 正常替换后删除 |
| /data/user/0/com.easytodo.wang/files/tasks.corrupt-*.json | 损坏任务文件备份 | 检测到 JSON 损坏时 | 建议保留用于恢复 | 卸载时由系统清除 |
| /data/user/0/com.easytodo.wang/files/settings.json | 本地设置 | 首次修改设置时 | 是 | 卸载时由系统清除 |
| /data/user/0/com.easytodo.wang/files/settings.json.tmp | 设置写入临时文件 | 每次保存设置时 | 否 | 正常替换后删除 |
| /data/user/0/com.easytodo.wang/files/settings.corrupt-*.json | 损坏设置文件备份 | 检测到 JSON 损坏时 | 建议保留用于恢复 | 卸载时由系统清除 |
| /data/user/0/com.easytodo.wang/files/notifications.json | 本地通知 | 首次生成通知时 | 是 | 卸载时由系统清除 |
| /data/user/0/com.easytodo.wang/files/notifications.json.tmp | 通知写入临时文件 | 每次保存通知时 | 否 | 正常替换后删除 |
| /data/user/0/com.easytodo.wang/files/notifications.corrupt-*.json | 损坏通知文件备份 | 检测到 JSON 损坏时 | 建议保留用于恢复 | 卸载时由系统清除 |
| /data/user/0/com.easytodo.wang/files/holidays-cache.json | 官方节假日缓存与每日手动刷新额度 | 首次成功拉取或手动刷新节假日时 | 是 | 卸载时由系统清除 |
| /data/user/0/com.easytodo.wang/files/holidays-cache.json.tmp | 节假日缓存写入临时文件 | 每次保存缓存时 | 否 | 正常替换后删除；失败时清理 |
| /data/user/0/com.easytodo.wang/files/providers.json | AI 厂商、模型、参数和密钥密文 | 首次保存 AI 配置时 | 是 | 卸载时由系统清除 |
| /data/user/0/com.easytodo.wang/files/providers.json.tmp | AI 配置写入临时文件 | 每次保存配置时 | 否 | 正常替换后删除 |
| /data/user/0/com.easytodo.wang/files/providers.corrupt-*.json | 损坏 AI 配置备份 | 检测到 JSON 损坏时 | 建议保留用于恢复 | 卸载时由系统清除 |
| /data/user/0/com.easytodo.wang/files/canvas-layout.json | 画布卡片坐标、缩放和平移 | 首次保存画布布局时 | 是 | 卸载时由系统清除 |
| /data/user/0/com.easytodo.wang/files/canvas-layout.json.tmp | 画布布局写入临时文件 | 每次保存布局时 | 否 | 正常替换后删除 |
| /data/user/0/com.easytodo.wang/files/sync-state.json | 同步设备 ID、设备名、主机地址与主机名、设备令牌、storeId、游标、最近同步时间与启用状态 | 首次初始化同步或成功配对时 | 是 | 卸载时由系统清除 |
| /data/user/0/com.easytodo.wang/files/sync-state.json.tmp | 同步状态写入临时文件 | 每次保存同步状态时 | 否 | 正常替换后删除 |
| /data/user/0/com.easytodo.wang/files/sync-state.corrupt-*.json | 损坏同步状态备份 | 检测到 JSON 损坏时 | 建议保留用于恢复 | 卸载时由系统清除 |
| /data/user/0/com.easytodo.wang/files/sync-outbox.json | 待发任务操作：操作 ID、完整任务快照与入队时间 | 首次本地写入或首次升级登记任务时 | 是 | 卸载时由系统清除 |
| /data/user/0/com.easytodo.wang/files/sync-outbox.json.tmp | 发件箱写入临时文件 | 每次保存发件箱时 | 否 | 正常替换后删除 |
| /data/user/0/com.easytodo.wang/files/sync-outbox.corrupt-*.json | 损坏发件箱备份 | 检测到 JSON 损坏时 | 建议保留用于恢复 | 卸载时由系统清除 |
| /data/user/0/com.easytodo.wang/shared_prefs/reminder_alarms.xml | 已登记的提醒任务 ID | 首次重排闹钟时 | 是 | 卸载时由系统清除 |
| /data/user/0/com.easytodo.wang/shared_prefs/update_download.xml | 更新安装包下载 ID、版本、文件名、sha256 与校验状态 | 首次开始下载更新时 | 是 | 卸载时由系统清除；安装完成或版本落后时由应用清理 |
| /storage/emulated/0/Android/data/com.easytodo.wang/files/Download/EasyTodo-v<版本>.apk | 从 GitHub Release 下载的更新安装包 | 开始下载更新时 | 取消安装后保留，供关于页再次安装 | 卸载时由系统清除；应用升级完成或下载被新版本替换时由应用删除 |

## 持久化数据

| 数据 | 存放位置 | 格式 | 备份 / 迁移方式 | 版本兼容策略 |
|---|---|---|---|---|
| 任务 | 应用私有目录中的任务 JSON 文件 | JSON 数组 | 暂无导入导出 | 忽略未知字段；损坏文件先备份 |
| 设置 | 应用私有目录中的设置 JSON 文件 | JSON 对象 | 暂无导入导出 | 忽略未知字段；损坏文件先备份 |
| 通知 | 应用私有目录中的通知 JSON 文件 | JSON 数组 | 暂无导入导出 | 只保留近 7 天；损坏文件先备份 |
| 节假日缓存 | 应用私有目录中的 holidays-cache.json | JSON 对象 | 无需手动备份；可重新拉取 | 忽略未知字段；损坏文件忽略并使用内置数据 |
| AI 配置 | 应用私有目录中的 providers.json | JSON 对象 | 无导入导出；密钥密文依赖本机 Keystore | 忽略未知字段；损坏文件先备份，明文 Key 自动迁移为密文 |
| 画布布局 | 应用私有目录中的 canvas-layout.json | JSON 对象 | 无导入导出 | 忽略未知字段；损坏文件回到默认布局 |
| 同步状态 | 应用私有目录中的 sync-state.json | JSON 对象 | 无导入导出；令牌与主机绑定，换机需重新配对 | 忽略未知字段；损坏文件先备份，回到未配置状态；旧快照字段忽略 |
| 发件箱 | 应用私有目录中的 sync-outbox.json | JSON 对象（schemaVersion + pending） | 无导入导出 | 忽略未知字段；文件缺失或损坏时按首次升级重新登记现有任务 |
| 已登记提醒 | SharedPreferences `reminder_alarms` | 字符串集合 | 随任务变化重写 | 仅保存当前需要调度的任务 ID |
| 更新下载记录 | SharedPreferences `update_download` | 键值对 | 随下载与校验状态重写 | 缺失或无效时回到未下载状态；应用版本达到安装包版本时清理 |
| 更新安装包 | 应用外部私有目录 `files/Download/EasyTodo-v<版本>.apk` | APK 文件 | 由 DownloadManager 写入；取消安装后保留 | 版本更新后由应用在进入关于页时删除 |

## 缓存与日志

| 类型 | 位置 | 清理策略 | 最大占用 |
|---|---|---|---|
| 节假日缓存 | /data/user/0/com.easytodo.wang/files/holidays-cache.json | 随成功拉取覆盖更新；无独立过期删除，卸载时由系统清除 | 取决于已缓存年份，当前规模很小 |

日志：空 —— 当前没有自定义业务日志。

## 系统服务 / 计划任务 / 开机自启

- AlarmManager：按任务提醒时间注册精确或近似闹钟；已登记任务 ID 保存在 SharedPreferences。
- WorkManager：注册每 15 分钟的补救任务和一次性重排任务，用于重新扫描通知和重排闹钟。
- BroadcastReceiver：`ReminderReceiver` 接收闹钟，`NotificationActionReceiver` 接收完成/推迟动作，`ReminderRescheduleReceiver` 在开机、时间修改、时区修改和应用更新后重排；`WidgetActionReceiver` 在小组件刷新、勾选完成、日期/时间/时区修改和应用更新后刷新桌面小组件。
- 桌面小组件：`TodayWidgetProvider` 和 `WeekWidgetProvider` 注册为桌面 AppWidget，系统约每 30 分钟以及日期/时间/时区变化时触发刷新；小组件复用应用私有目录中的任务 JSON 文件，不新增数据文件。
- NotificationChannel：应用启动时创建“通知”和“静默通知”两个系统通知渠道；“通知”渠道不设置系统声音，任务提醒的提示音由应用在投递成功后合成。启动同步前台服务时创建最低重要度的“同步前台”渠道（`sync_foreground_v2`），并删除旧“同步”渠道。
- DownloadManager：关于页检查到新版本且发布附带 APK 时，应用向系统 DownloadManager 登记下载，文件保存到应用外部私有目录 `Download/`，并显示系统下载通知；页面关闭后下载继续。
- FileProvider：`androidx.core.content.FileProvider` 以 `${applicationId}.fileprovider` 暴露 `Download/` 目录中的更新安装包，授权给系统安装器一次性读取。
- 前台服务：`SyncService`（`dataSync` 类型）在启用局域网同步时显示“待办同步”常驻通知，正文显示连接状态，提供“取消连接/重新尝试”和“同步设置”动作；通知被移除或通知权限关闭时写入应用内提醒；SSE 停止重连时写入“同步离线”应用内通知。断开同步时停止。
- 最近任务：应用默认不出现在最近任务列表，`MainActivity` 按设置 `hideFromRecents` 调用 `ActivityManager.AppTask.setExcludeFromRecents`；权限页关闭该设置后应用会出现在最近任务列表。
- 组播与 UDP：同步发现阶段向 `255.255.255.255:58082` 发送广播并持有 `MulticastLock`，扫描结束或页面退出时释放。
- 系统权限：`POST_NOTIFICATIONS`、`SCHEDULE_EXACT_ALARM`、`RECEIVE_BOOT_COMPLETED`、`INTERNET`、`ACCESS_NETWORK_STATE`、`ACCESS_WIFI_STATE`、`CHANGE_WIFI_MULTICAST_STATE`、`FOREGROUND_SERVICE`、`FOREGROUND_SERVICE_DATA_SYNC`、`REQUEST_INSTALL_PACKAGES`；精确闹钟未授权时降级为近似闹钟；安装更新前还需用户在系统设置中允许应用“安装未知应用”；应用声明 `usesCleartextTraffic` 以访问局域网 HTTP。
- 权限设置卷：提供通知权限、精确提醒、最近任务隐藏、电池优化列表和厂商自启动管理页；电池优化、最近任务与自启动不额外声明 Manifest 权限，自启动没有统一可查询状态。权限项说明只描述设置本身，授权状态由“已允许/去设置”或“已启用/启用”按钮文字表示。

## 网络监听与端口

- 应用不监听入站端口。
- 出站网络：`INTERNET` 和 `ACCESS_NETWORK_STATE` 用于访问 apisbo 节假日 API、用户配置的 OpenAI 兼容模型端点、局域网同步主机、GitHub Releases 发布查询与安装包下载；契约见 [interfaces.md](interfaces.md)。
- 局域网同步：向 `255.255.255.255:58082` 发送 UDP 发现广播，使用 NsdManager 进行 mDNS 扫描；连接主机默认 `http://<主机>:58080`，明文 HTTP 依赖应用级 `usesCleartextTraffic` 开关。
- 组播锁：mDNS/UDP 扫描期间持有 `MulticastLock`，结束时释放。

## 凭据与密钥

| 资源 | 标识 | 何时创建 | 是否必须保留 | 卸载 / 退出时是否清除 |
|---|---|---|---|---|
| Android Keystore | 别名 `easytodo_ai_api_key` | 首次加密 API Key 时生成 | 是 | 应用卸载时由系统清除；不可导出 |
| 同步设备令牌 | /data/user/0/com.easytodo.wang/files/sync-state.json 的 `token` | 配对成功时写入 | 是 | 卸载时由系统清除；清除配对时立即删除 |

## 卸载与残留清单

- 卸载时应当删除：应用私有目录中的任务、设置、通知、节假日缓存、AI 配置、画布布局、同步状态与发件箱文件，应用外部私有目录 `Download/` 中的更新安装包，SharedPreferences `reminder_alarms` 与 `update_download`，以及临时文件和损坏备份。
- 按设计保留：空 —— 当前没有应用卸载后仍保留的数据。
- 已知残留：暂无。

## 已知限制

- 应用启动不会创建任务、设置、通知或同步状态文件，首次保存或修改时创建；节假日缓存只在成功拉取或手动刷新时创建；AI 配置和画布布局在首次保存时创建。
- 没有云端备份；卸载或清除应用数据会丢失本地任务、设置、通知、节假日缓存、AI 配置、画布布局和同步设备令牌，需要重新配对。
- AI Key 密文依赖本机 Keystore；把应用数据恢复到其他设备后需要重新录入 API Key。
- 节假日 API 不可用时会使用内置 2026/2027 数据或周末降级，不影响任务数据。
- 精确闹钟权限被拒绝时使用近似闹钟；WorkManager 周期间隔受系统后台策略影响，不保证固定时刻执行。
- 更新下载记录可能随系统备份恢复到新设备，但安装包位于设备本地且不参与备份；进入关于页时发现文件缺失会清理记录并提示重新下载。
- 更新安装包签名必须与已安装应用一致；调试签名与发布签名不同时，系统安装器会拒绝安装。
