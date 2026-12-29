# 设置资料卷

- 最后校验：2026-12-29（@ `main`）
- 状态：开发中
- 关联坑点：[2026-11-29-背景模糊作用域扩大到设置纸](pitfalls/背景模糊作用域扩大到设置纸.md)

## 1. 业务需求

用户从顶部齿轮进入电脑端同款设置资料卷，管理关于、权限、AI 任务生成和待办同步四卷，并修改即时通知开关、最近任务隐藏、通知权限、精确提醒、电池优化、自启动与动画档位。关于卷显示当前版本，并提供手动检查更新；发现新版本且发布附带 APK 时自动下载，校验后拉起系统安装器。设置使用不透明牛皮纸、档号、四孔、回形针、资料标签、条码、双线和方格表单；非中央资料使用与纸堆舞台相同的完整纸张尺寸和下方槽位，标题位于纸面 2/3 高度。打开设置时仅模糊和遮挡待办内容层，标题栏、搜索框和通知按钮保持清晰可操作。

## 2. 入口与调用链

- 入口：纸堆顶栏齿轮 → `PaperPileScreen.onSettings` → `EasyTodoApp` 切换 `settingsOpen`；再次点击齿轮关闭设置。
- 页面：`SettingsScreen`（`app/src/main/java/com/easytodo/wang/ui/SettingsScreen.kt:SettingsScreen`）覆盖在当前纸堆上；`PaperPileScreen` 在 Scaffold 内容区只对待办层应用 5dp 模糊和半透明遮罩，标题栏与设置纸不进入该渲染层，底层纸堆不可操作。
- 分类状态：`EasyTodoApp` 保存 `settingsSection`，`SettingsScreen` 通过 `onSectionChange` 切换“关于”“权限”“AI 任务生成”“待办同步”四卷；搜索设置项时也通过同一回调切换分类。
- 资料纸：`ArchivePaper`（`app/src/main/java/com/easytodo/wang/ui/theme/ArchivePaper.kt:ArchivePaper`）绘制牛皮纸、框线、四孔、档号签、回形针、资料标签和条码；关于卷额外显示资料专用章。预览档案纸也绘制四孔，保持资料纸外观一致。
- 布局：所有资料纸使用 `paperWidth`、`paperHeight` 和 `paperBaseScale`（`app/src/main/java/com/easytodo/wang/ui/PaperMotion.kt:paperBaseScale`）与任务纸保持相同中央尺寸；非中央资料使用 `SettingsMobileSlots` 或 `SettingsDesktopSlots` 放在中央纸下方。槽位按 `SettingsSection.entries` 索引分配，下方从左到右为关于、权限、AI 任务生成、待办同步，档案号依次为 01–04。切换分类时只有当前资料与目标资料换位，无关资料保持原槽位。
- 内容：`SettingsDocument` 显示当前卷页眉、双线和表单，编号统一由 `settingsArchiveNumber` 生成。`SettingsPreviewPaper`（`app/src/main/java/com/easytodo/wang/ui/SettingsScreen.kt:SettingsPreviewPaper`）显示“资料 · NN”标签、加粗标题和四条示意正文线，标题仍位于纸面约 2/3 高度。设置根层在指针 `Final` 阶段消费未被资料纸消费的空白点击，避免穿透到待办舞台。
- 搜索：顶栏搜索框在设置打开时使用“搜索设置项…”占位，`buildSearchResults` 匹配各卷设置条目；点击结果调用 `onSettingsSection` 切换对应分类。
- 通知权限：权限卷“通知权限”使用固定说明“接收待办到期、提醒与通知中心的系统通知”，右侧只有一个按钮；已允许时显示“已允许”，未允许时显示“去设置”。未授权时点击优先申请 `POST_NOTIFICATIONS`，否则打开通知渠道设置。说明不再显示“系统通知已允许”等授权状态。
- 精确提醒：说明为“允许在准确时间发送提醒；未允许时系统可能延后”，按钮在允许时显示“已允许”，否则“去设置”；未授权或调度抛出 `SecurityException` 时由通知模块降级为近似闹钟。
- 电池优化：说明为“关闭省电限制，提高后台提醒的及时性”，按钮“已允许/去设置”，读取 `PowerManager.isIgnoringBatteryOptimizations`，未允许时打开系统电池优化列表。
- 自启动：说明为“部分厂商系统需要允许自启动，后台提醒才可靠”，按钮统一为“去设置”，按厂商尝试打开对应管理页，无法打开时回退应用详情页；系统没有统一授权状态。
- 最近任务隐藏：说明为“从最近任务列表隐藏，减少被系统清理的风险”，按钮“已启用/启用”切换设置值 `hideFromRecents`（默认开启）；`MainActivity` 按设置值运行时调用 `AppTask.setExcludeFromRecents`，不再依赖 Manifest 静态声明。
- 权限卷布局：删除“测试通知”设置项和底部“使用说明/保持提醒可用”说明；各权限项说明改为对该设置本身的描述，是否已授权只由按钮文字表示。
- 视觉组件：`SettingsVisuals`（`app/src/main/java/com/easytodo/wang/ui/theme/SettingsVisuals.kt:SettingsKeyCell`）统一红色 `§` 分块标记、延伸横线、共边方格表单和纸片按钮；标题单元格背景与所在行边框对齐。带操作按钮的表单行使用 `SettingsFormRow(action=...)`，按钮固定高度并与行上下边框保留内边距，按钮区域左侧绘制从边框到边框的满高分隔线。
- AI 卷：`SettingsAiDocument`（`app/src/main/java/com/easytodo/wang/ui/SettingsAiDocument.kt:SettingsAiDocument`）管理厂商、模型、参数和思考档位；厂商返回的模型与已添加模型分别放在“可获取模型”和“可用模型”两个无边框列表，API Key 固定单行，高级设置不显示“全部模型高级设置”；模型纸从 AI 主纸右侧级联展开，关闭时播放反向动画，详见 [AI任务生成](../AI任务生成/README.md)。
- 设置提示：AI 设置产生的连接测试、模型列表等结果，以及首页同步按钮的同步结果，均由 `SettingsToast`（`app/src/main/java/com/easytodo/wang/ui/SettingsScreen.kt:SettingsToast`）显示在屏幕下方，3 秒后自动消失；浮层不拦截点击，可穿透操作后方控件。
- 待办同步卷：资料 04 的 `SyncSettingsDocument`（`app/src/main/java/com/easytodo/wang/ui/SyncSettingsScreen.kt:SyncSettingsDocument`）以“扫描主机”按钮和主机列表作为主要入口；“扫描主机”按钮由 `syncScanButtonText` 生成扫描中“正在扫描局域网…”，扫描完成且无主机时“未发现主机，点击重新扫描”，按钮下方不显示发现辅助说明；状态区显示最近同步与“手动同步”按钮，并显示设备名与设备 ID；点击未连接过主机的“连接”弹出六位 PIN 输入框，最近连接过的主机点击“连接”使用已保存令牌直接重连。主机行按钮按运行时状态切换：在线时提供“断开连接/删除配对”，连接过程中为禁用态“连接中”，离线或出错时恢复“连接”并在旁边显示“删除主机”；已配对主机离线或错误时，主机名右侧显示错误图标，点击弹出共用确认弹窗 `PaperConfirmDialog` 查看原因（主机名加粗、地址弱化、错误红色，单个金色「关闭」按钮），地址保持显示。“手动添加”标题左侧用实心三角形指示展开状态。连接、离线提醒、最近主机快捷方式、删除主机和协议细节见 [局域网同步](../局域网同步/README.md)。
- 关于卷版本与检查更新：关于卷的版本行显示 `BuildConfig` 对应的 `versionName`，右侧“检查更新”按钮调用 `UpdateChecker.check`（`app/src/main/java/com/easytodo/wang/data/update/UpdateChecker.kt:check`）。检查期间按钮显示“检查中…”并禁用；已是最新版本、仓库尚无发布、网络或接口错误时，通过屏幕下方 `SettingsToast` 提示 3 秒。
- 自动下载：`UpdateChecker` 从 GitHub 最新发布的 `assets` 中选择 APK 资产，读取 HTTPS 下载地址、`sha256` 和大小。发现更高版本且存在 APK 时，`SettingsScreen.checkUpdate`（`app/src/main/java/com/easytodo/wang/ui/SettingsScreen.kt:checkUpdate`）调用 `ApkUpdateDownloader.enqueue`（`app/src/main/java/com/easytodo/wang/data/update/ApkUpdateDownloader.kt:enqueue`），用系统 `DownloadManager` 下载到应用外部私有目录 `Download/EasyTodo-v<版本>.apk`；按钮显示“下载中 N%”。下载记录写入 SharedPreferences `update_download`，包含下载 ID、版本、文件名、`sha256` 和校验状态。发布没有 APK 或下载无法启动时，回退到共用确认弹窗（标题「发现新版本 vX」，正文为当前版本与最新版本，按钮「打开下载页」为金色、「稍后」）。
- 下载完成与安装：`SettingsScreen` 在页面打开期间每 750ms 查询 `DownloadManager` 状态；完成后调用 `app/src/main/java/com/easytodo/wang/data/update/ApkUpdateDownloader.kt:ApkUpdateDownloader.verify` 核对 `sha256`。校验通过后由 `app/src/main/java/com/easytodo/wang/data/update/ApkUpdateDownloader.kt:ApkUpdateDownloader.install` 检查“安装未知应用”权限，未授权时跳转系统设置，否则通过 `FileProvider` 把 APK 交给系统安装器。系统安装确认由用户完成，应用不提供静默安装。
- 取消安装后的恢复：用户取消系统安装确认后，安装包和 `update_download` 记录保留；回到关于页时状态轮询重新读取下载结果，校验状态已持久化时不重复计算哈希，版本行右侧显示“安装 vX”按钮，点击再次打开系统安装器。再次点击“检查更新”遇到同版本已下载安装包时也会直接安装。当前应用版本达到或超过安装包版本时，进入关于页会删除安装包和下载记录。
- 下载失败与校验失败：`DownloadManager` 状态为失败、文件丢失或 `sha256` 不一致时，清理下载记录和文件，并通过 `SettingsToast` 提示重新检查更新。
- 切换：点击非中央资料纸 → 当前卷切换中央内容，位置、旋转和缩放使用纸张动画。
- 状态：`SettingsViewModel`（`app/src/main/java/com/easytodo/wang/ui/SettingsViewModel.kt:SettingsViewModel`）收集 `SettingsRepository.settings`。
- 修改：开关和动画按钮 → ViewModel → `SettingsRepository` → `SettingsStorage.write` → 更新 `StateFlow`。
- 返回：模型纸打开时，点击 AI 主纸、模型纸返回按钮或系统返回键先播放级联收回动画；未打开模型纸时系统返回键关闭设置。
- 失败路径：设置文件损坏时备份并恢复默认值；写入失败不会更新界面状态。

## 3. 涉及文件

| 文件 | 角色 | 关键符号 | 依赖与备注 |
|---|---|---|
| `app/src/main/java/com/easytodo/wang/data/AppSettings.kt` | 设置模型 | `AnimationMode` | 即时通知、最近任务隐藏、动画档位和 AI 隐私确认 |
| `app/src/main/java/com/easytodo/wang/data/SettingsRepository.kt` | 设置状态 | `SettingsRepository` | 串行更新并先写盘 |
| `app/src/main/java/com/easytodo/wang/data/SettingsStorage.kt` | 设置持久化 | `SettingsStorage` | JSON 临时文件原子替换 |
| `app/src/main/java/com/easytodo/wang/ui/SettingsViewModel.kt` | 设置界面状态 | `SettingsViewModel` | 加载、更新和发布设置 |
| `app/src/main/java/com/easytodo/wang/ui/SettingsScreen.kt` | 设置资料卷 | `SettingsSection` | 四卷顺序、槽位与档案号、表单、预览、通知与后台权限、模型级联纸、版本行、新版本确认弹窗、更新下载状态和安装入口；`SettingsToast` 与首页同步结果共用 |
| `app/src/main/java/com/easytodo/wang/data/update/UpdateChecker.kt` | 更新检查 | `UpdateRelease` | 请求 GitHub 最新发布、解析版本标签与 APK 资产、比较当前版本并返回检查结果 |
| `app/src/main/java/com/easytodo/wang/data/update/ApkUpdateDownloader.kt` | 更新下载与安装 | `UpdateDownloadState` | DownloadManager 入队与状态查询、SHA-256 校验、FileProvider 安装、失败清理 |
| `app/src/main/java/com/easytodo/wang/data/update/UpdateDownloadStore.kt` | 更新下载记录 | `DownloadedUpdate` | SharedPreferences 保存下载 ID、版本、文件名和校验状态；生成安装包文件名 |
| `app/src/main/res/xml/update_file_paths.xml` | 安装包 FileProvider 路径 | — | 允许系统安装器读取应用外部私有目录 `Download/` 中的 APK |
| `app/src/main/java/com/easytodo/wang/ui/SyncSettingsScreen.kt` | 待办同步资料页 | `SyncSettingsDocument` | 连接状态、扫描按钮文案、按状态切换的主机按钮、未连接时删除主机、错误图标与弹窗、“手动同步”、发现方式、设备名与六位 PIN 配对 |
| `app/src/main/java/com/easytodo/wang/ui/SettingsAiDocument.kt` | AI 设置界面 | `SettingsAiDocument` | 厂商卡片、模型列表、高级设置和模型纸内容 |
| `app/src/main/java/com/easytodo/wang/ui/theme/SettingsVisuals.kt` | 设置视觉组件 | `SettingsBrown` | 分块标题、横线、共边方格表单、带满高分隔线的操作区和纸片按钮 |
| `app/src/main/java/com/easytodo/wang/MainActivity.kt` | 最近任务可见性 | `MainActivity` | 按 `hideFromRecents` 设置调用 `AppTask.setExcludeFromRecents` |
| `app/src/main/java/com/easytodo/wang/ui/PaperMotion.kt` | 共享纸张尺寸 | `paperWidth` | 任务纸与资料卷共用宽度、高度和基准缩放 |
| `app/src/main/java/com/easytodo/wang/ui/theme/ArchivePaper.kt` | 档案纸外观 | `ArchivePaper` | 牛皮纸、四孔、档号、回形针、资料标签、条码、预览四孔和关于页印章 |
| `app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt` | 顶栏与背景层 | `SearchResultRow` | 齿轮、通知铃铛、双模式搜索、待办内容模糊和遮罩 |
| `app/src/main/java/com/easytodo/wang/ui/TaskScreens.kt` | 页面宿主 | `PendingTimeEdit` | 设置开关、当前分类、纸堆和通知页切换 |

## 4. 数据流 / 关键流程

1. 应用启动后设置 Repository 从应用私有目录的设置 JSON 文件加载。
2. 用户点击齿轮，设置层打开并显示上次选择的分类；再次点击齿轮关闭。
3. 用户切换即时通知、通知权限或动画档位。
4. Repository 在 `Mutex` 中写入完整设置文件，再更新 `StateFlow`。
5. Compose 更新开关和按钮；下次启动继续使用保存值。
6. 用户点击非中央资料纸时，当前资料与目标资料按固定槽位交换中央位置，无关资料不重建。
7. 用户修改模型时，模型纸从右侧级联展开，AI 主纸左移；关闭时模型纸滑出，主纸恢复原位。
8. 设置搜索命中条目后，页面宿主更新当前分类，Compose 将对应资料纸移到中央。
9. 检查更新发现新版本且存在 APK 时，`UpdateChecker` 返回下载地址与 `sha256`，`ApkUpdateDownloader` 向 DownloadManager 登记下载并写入 `update_download`；关于页轮询进度。
10. 下载完成后校验哈希并经 FileProvider 拉起系统安装器；用户取消安装时文件与记录保留，下次进入关于页轮询到已完成状态后显示“安装 vX”。

## 5. 对外接口

- HTTP：检查更新请求 GitHub Releases API，更新安装包从 GitHub 发布资产下载；字段与失败约定见 [interfaces](../../interfaces.md#github-releases-api)。
- 事件：无。
- 定时任务：无 —— 下载由用户点击“检查更新”触发，应用不注册后台检查任务。
- 页面入口：纸堆顶栏齿轮。

## 6. 配置与依赖

- 环境变量：空。
- 第三方：OkHttp、GitHub Releases API、系统 DownloadManager 与 FileProvider；AI 连接测试与模型列表契约见 [interfaces](../../interfaces.md#openai-兼容模型接口)，完整流程见 [AI任务生成](../AI任务生成/README.md)。
- 数据表：空。
- 文件：应用私有目录中的设置 JSON 文件；应用外部私有目录 `Download/EasyTodo-v<版本>.apk`；SharedPreferences `update_download` 保存下载记录。

## 7. 已知限制与注意事项

- AI 配置与生成规则见 [AI任务生成](../AI任务生成/README.md)，本页不重复定义。
- 手机端不提供快捷键设置卷。
- 通知权限只反映系统授权状态；用户拒绝后仍可使用应用内通知中心。
- 最近任务隐藏默认开启；关闭后应用会出现在最近任务列表，用户可能从最近任务清除进程，影响同步前台服务的存活。
- “通知权限”只保留一个“已允许/去设置”按钮，不再直接提供通知渠道设置入口；需要调整渠道时通过系统设置进入。
- 同步资料页的按钮与字段随连接状态变化，协议与状态细节见 [局域网同步](../局域网同步/README.md)。
- 设置搜索使用手工维护的条目列表；新增设置项时需同步更新搜索词表。
- 设置提示为屏幕下方浮层，不改变纸张内容高度；提示文字过长时会自动换行。
- 真实背景模糊需要 Android 12 或更高版本；低版本由半透明遮罩遮挡待办内容。
- 自启动没有安卓标准授权状态；厂商组件变化或页面不存在时只能回退应用详情页，不能据此判断授权成功。
- 检查更新只比较 GitHub 最新发布标签的数字版本，不识别预发布标记；标签不按 `x.y.z` 命名时无法可靠判断。
- 自动下载要求 GitHub Release 附带 `.apk` 资产且下载地址为 HTTPS；没有 APK 资产或 DownloadManager 无法启动时回退到发布页。匿名请求与安装包下载受 GitHub 限流和网络状态影响。
- 安装需要 `REQUEST_INSTALL_PACKAGES` 权限和用户允许“安装未知应用”；系统安装器始终要求用户确认，应用不提供静默安装。安装包签名必须与已安装应用一致，签名不一致时系统拒绝安装。
- 安装包保存在应用外部私有目录，卸载应用时由系统清除；下载记录在 SharedPreferences 中，备份恢复到新设备后可能指向不存在的文件，进入关于页时会被清理。
- 应用不提供定时检查或后台自动安装；除已下载安装包外，版本提示不写入本地状态。

## 8. 业务规则

- [INV-034](../../invariants.md) —— 安装包只从 HTTPS 下载，有 SHA-256 时必须校验一致后才安装。
- [INV-035](../../invariants.md) —— 取消安装后必须保留安装包，并提供直接安装入口。

## 9. 设计理由

- [设置档案纸视觉与级联](decisions/设置档案纸视觉与级联.md) —— 设置采用四卷档案纸与右侧级联纸，不建独立设置页。
- [最近任务隐藏改为可配置](decisions/最近任务隐藏改为可配置.md) —— 最近任务列表隐藏默认开启，权限页可关闭。
- [更新检查采用手动查询GitHub发布](decisions/更新检查采用手动查询GitHub发布.md) —— 手动检查更新已被自动下载方案取代，仅存档。
- [应用内更新自动下载安装包](decisions/应用内更新自动下载安装包.md) —— 检查到新版本后应用内下载并拉起系统安装器。

## 10. 已知坑点

- [背景模糊作用域扩大到设置纸](pitfalls/背景模糊作用域扩大到设置纸.md) —— 背景模糊只能作用于舞台底色，不能盖到设置纸内容。
