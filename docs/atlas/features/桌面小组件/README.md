# 桌面小组件

- 最后校验：2026-12-26（@ `main`）
- 状态：开发中

## 1. 业务需求

用户在手机桌面直接查看当天待办和本周待办，不必打开应用；可以在小组件中添加任务、刷新数据，并在小组件中勾选完成任务。一周待办小组件把今天的日期显示为红色，与其他日期的墨色区分。小组件读取与主应用相同的本地任务数据，添加和完成操作写回同一存储。

## 2. 入口与调用链

- 系统入口：用户在桌面添加 `TodayWidgetProvider` 或 `WeekWidgetProvider`。两者在 `AndroidManifest.xml` 注册，元数据分别指向 `res/xml/today_widget_info.xml` 和 `res/xml/week_widget_info.xml`；元数据同时声明组件预览布局与预览图，Android 12+ 的选择器显示组件样式而不是应用图标，旧版本使用静态预览图。系统按约 30 分钟周期和日期/时间/时区变化广播触发刷新。
- 外观：两个小组件使用应用纸张色。`res/drawable/widget_background.xml` 是 Paper 到 Paper2 的竖向渐变加 PaperBorder 边框，不绘制打孔、装订线等装饰；标题、任务和时间使用 `widget_text`（Ink）与 `widget_secondary`（Ink2）；一周视图的今日日期使用 `widget_today` 红色，其余日期使用 `widget_text`；添加和刷新按钮是白底细边框圆。一周视图的每个任务项使用 `widget_week_item` 色块背景，项与项之间用上下外边距留出纸色间隔；今日视图的任务行不添加底色。
- 选择器预览：`res/xml/today_widget_info.xml` 和 `res/xml/week_widget_info.xml` 的 `previewLayout` 分别指向 `res/layout/widget_today_preview_layout.xml` 和 `res/layout/widget_week_preview_layout.xml`，这两个布局用示例任务展示实际外观；旧版本和忽略预览布局的桌面使用静态预览图 `res/drawable-xxhdpi/widget_today_preview.png`、`res/drawable-xxhdpi/widget_week_preview.png`，静态预览图按实际组件布局的尺寸、配色、字体和图标渲染，示例任务与预览布局一致。
- 首次添加与系统刷新：`BaseWidgetProvider.onUpdate`（`app/src/main/java/com/easytodo/wang/widget/WidgetProviders.kt:onUpdate`）调用 `goAsync`，在 IO 协程中执行 `WidgetUpdater.refreshFromStorage`（`app/src/main/java/com/easytodo/wang/widget/WidgetUpdater.kt:refreshFromStorage`）：读取 `TaskRepository`，再经 `app/src/main/java/com/easytodo/wang/widget/WidgetUpdater.kt:WidgetUpdater.updateAll` 构建两个小组件的 `RemoteViews` 并调用 `AppWidgetManager.updateAppWidget`。
- 今日视图：`WidgetTaskModel.today`（`app/src/main/java/com/easytodo/wang/data/widget/WidgetTaskModel.kt:today`）取出当天任务实例、按时间升序排序并截断到 6 条；`WidgetUpdater.buildTodayViews`（`app/src/main/java/com/easytodo/wang/widget/WidgetUpdater.kt:buildTodayViews`）渲染标题栏（“今天”、添加、刷新）与任务行。每行从左到右为完成圆圈、标题、时间、步骤序号。
- 一周视图：`WidgetTaskModel.week`（`app/src/main/java/com/easytodo/wang/data/widget/WidgetTaskModel.kt:week`）生成周一至周日 7 列，每天任务按时间升序并截断到 3 条，并用 `WidgetWeekDay.isToday` 标记与当前本地日期相同的一列；`WidgetUpdater.buildWeekViews`（`app/src/main/java/com/easytodo/wang/widget/WidgetUpdater.kt:buildWeekViews`）用 `RemoteViews.addView` 向水平容器添加 7 个列布局，列内第一行是日期，今日日期文字色设为 `widget_today`，其余日期设为 `widget_text`，其余行是“时间 + 标题”。
- 任务选择规则：`WidgetTaskModel.itemsOn`（`app/src/main/java/com/easytodo/wang/data/widget/WidgetTaskModel.kt:itemsOn`）只包含未删除、未完成且有截止时间的任务；主任务和步骤都参与；重复任务在其到期日早于目标日期时由 `RecurrenceCalculator.occurrencesBetween` 展开当天实例；步骤通过 `TaskRelations.stepPosition` 生成“第 N 步”。
- 刷新按钮：`WidgetUpdater.refreshIntent` 指向 `WidgetActionReceiver`（`app/src/main/java/com/easytodo/wang/widget/WidgetActionReceiver.kt:WidgetActionReceiver`）的 `ACTION_REFRESH`，执行与系统刷新相同的读取流程。日期变化、时间修改、时区修改和应用更新广播也由该接收器处理。
- 添加按钮：`WidgetUpdater.addTaskIntent` 打开 `WidgetAddTaskActivity`（`app/src/main/java/com/easytodo/wang/widget/WidgetAddTaskActivity.kt:WidgetAddTaskActivity`）。该 Activity 使用透明主题 `Theme.EasyTodo.WidgetDialog`，内容为 `WidgetAddTaskDialog`（`app/src/main/java/com/easytodo/wang/widget/WidgetAddTaskDialog.kt:WidgetAddTaskDialog`）。
- 添加表单：标题输入每次变化调用 `WidgetAddTaskLogic.onTitleChanged`（`app/src/main/java/com/easytodo/wang/data/widget/WidgetAddTaskState.kt:onTitleChanged`），复用 `QuickTaskParser` 解析中文日期、时刻、提醒和重复词并填充对应字段。用户手动选择时间、提醒或重复后，对应字段置手动标记，后续标题变化不再覆盖。保存时 `app/src/main/java/com/easytodo/wang/data/widget/WidgetAddTaskState.kt:WidgetAddTaskLogic.toParams` 使用解析器清理后的标题；清理后为空则保存按钮禁用。
- 添加保存：`WidgetAddTaskActivity.saveTask`（`app/src/main/java/com/easytodo/wang/widget/WidgetAddTaskActivity.kt:saveTask`）先 `TaskRepository.load`，再 `addTask`，随后 `ReminderScheduler.rescheduleAll` 和 `WidgetUpdater.updateAll`，最后关闭弹窗。
- 完成勾选：任务行圆圈携带任务 ID 和该行截止时间，发送 `ACTION_COMPLETE_TASK`。`WidgetActionReceiver.completeTask` 调用 `TaskRepository.completeTaskIfDueAt` 条件更新；随后读取通知仓库、取消过期通知、重排提醒，再刷新两个小组件。重复任务完成时由 Repository 推进到下一实例，小组件随之显示新时间。
- 打开任务：点击任务标题或时间发送 `MainActivity` 的 `ACTION_OPEN_TASK`，进入主应用并打开对应任务的编辑纸。
- 主应用同步：`MainActivity` 启动时读取任务并刷新小组件，之后收集 `TaskRepository.tasks`，每次任务变化刷新两个小组件（`app/src/main/java/com/easytodo/wang/MainActivity.kt:MainActivity`）。
- 失败路径：任务文件损坏时 Repository 备份原文件并返回空列表，小组件显示空状态；`completeTaskIfDueAt` 在截止时间与预期不一致时不写入；空白标题无法保存。

## 3. 涉及文件

| 文件 | 角色 | 关键符号 | 依赖与备注 |
|---|---|---|
| `app/src/main/java/com/easytodo/wang/widget/WidgetProviders.kt` | 两个 AppWidgetProvider | `BaseWidgetProvider` | `BaseWidgetProvider.onUpdate` 统一走异步刷新 |
| `app/src/main/java/com/easytodo/wang/widget/WidgetUpdater.kt` | 视图构建与全局刷新 | `WidgetUpdater` | 今日/一周 RemoteViews、一周今日日期颜色、PendingIntent、任务变化刷新入口 |
| `app/src/main/java/com/easytodo/wang/widget/WidgetActionReceiver.kt` | 广播接收 | `WidgetActionReceiver` | 刷新、条件完成、日期/时间/时区变化 |
| `app/src/main/java/com/easytodo/wang/widget/WidgetAddTaskActivity.kt` | 添加弹窗宿主 | `WidgetAddTaskActivity` | 透明主题 Activity，保存后重排提醒并刷新 |
| `app/src/main/java/com/easytodo/wang/widget/WidgetAddTaskDialog.kt` | 添加表单界面 | `WidgetAddTaskDialog` | 标题、细节、时间、提醒、重复 |
| `app/src/main/java/com/easytodo/wang/data/widget/WidgetTaskModel.kt` | 任务选择纯函数 | `WidgetTaskItem` | 当天/本周实例、排序、今日列标记、步骤序号、截断计数 |
| `app/src/main/java/com/easytodo/wang/data/widget/WidgetAddTaskState.kt` | 表单状态纯函数 | `WidgetAddTaskState` | 中文解析与手动覆盖、保存参数 |
| `app/src/main/java/com/easytodo/wang/MainActivity.kt` | 主应用同步 | `MainActivity` | 启动与每次任务变化刷新小组件 |
| `app/src/main/res/layout/widget_today.xml` | 今日小组件布局 | — | 标题栏、任务容器、空状态、溢出提示 |
| `app/src/main/res/layout/widget_today_row.xml` | 今日任务行 | — | 完成圆圈、标题、时间、步骤序号 |
| `app/src/main/res/layout/widget_week.xml` | 一周小组件布局 | — | 标题栏、周一到周日、七列容器 |
| `app/src/main/res/layout/widget_week_column.xml` | 一周列布局 | — | 日期行、3 条带底色任务、溢出提示 |
| `app/src/main/res/drawable/widget_week_item_background.xml` | 一周任务项底色 | — | 任务项纸色块，项间由外边距留出间隔 |
| `app/src/main/res/layout/widget_today_preview_layout.xml` | 今日组件预览布局 | — | 带示例任务，供 Android 12+ 组件选择器渲染 |
| `app/src/main/res/layout/widget_week_preview_layout.xml` | 一周组件预览布局 | — | 带示例任务、任务项底色和红色今日日期，供 Android 12+ 组件选择器渲染 |
| `app/src/main/res/values/widget_preview_styles.xml` | 预览样式 | — | 仅预览布局使用的星期、日期和任务项样式 |
| `app/src/main/res/xml/today_widget_info.xml` | 今日组件元数据 | — | 默认 4×2、可缩放、30 分钟刷新、组件预览布局与预览图 |
| `app/src/main/res/xml/week_widget_info.xml` | 一周组件元数据 | — | 默认 5×3、可缩放、30 分钟刷新、组件预览布局与预览图 |
| `app/src/main/res/drawable-xxhdpi/widget_today_preview.png` | 今日组件静态预览图 | — | Android 12 以下及忽略预览布局的桌面显示，按实际今日组件布局渲染示例任务 |
| `app/src/main/res/drawable-xxhdpi/widget_week_preview.png` | 一周组件静态预览图 | — | Android 12 以下及忽略预览布局的桌面显示，按实际一周组件布局渲染示例任务、任务项底色和红色今日日期 |

## 4. 数据流 / 关键流程

1. 系统触发 `onUpdate`，或用户点击刷新按钮，或日期/时间/时区变化；三者都进入 `WidgetUpdater.refreshFromStorage`。
2. `TaskRepository.load` 从应用私有目录的任务 JSON 文件读取任务并排序；小组件与主应用共用同一 Repository 单例和同一文件。
3. `WidgetTaskModel.today` 和 `WidgetTaskModel.week` 计算要显示的任务实例，生成纯数据 `WidgetTodayData` 和 `WidgetWeekDay`。
4. `WidgetUpdater` 把纯数据渲染成 RemoteViews：今日列表通过 `addView` 追加行；一周视图通过 `addView` 追加 7 个列。
5. 勾选完成、添加任务等写操作都经 `TaskRepository` 串行持久化；持久化成功后再刷新小组件。
6. 添加任务后重排提醒；完成或重复任务推进后取消过期通知并重排提醒。
7. 主应用运行期间，`MainActivity` 收集任务状态，任务变化时刷新两个小组件。

## 5. 对外接口

- HTTP：空 —— 小组件不访问网络，节假日数据由应用内 `HolidayCalendar` 提供。
- 系统组件：`AppWidgetProvider`（`TodayWidgetProvider`、`WeekWidgetProvider`）、`BroadcastReceiver`（`WidgetActionReceiver`）、`PendingIntent` 与透明 `Activity`（`WidgetAddTaskActivity`）。
- 打开任务：使用主应用既有的 `ACTION_OPEN_TASK` 与 `EXTRA_TASK_ID` 契约。
- 定时任务：空 —— 更新周期由系统 `updatePeriodMillis` 管理，应用不注册额外定时任务。

## 6. 配置与依赖

- 环境变量：空 —— 小组件不读取环境变量。
- 第三方：空 —— 使用系统 RemoteViews 与 AppWidgetManager，未引入新依赖。
- 数据表：空 —— 复用应用私有目录中的任务 JSON 文件，不新增持久化文件。

## 7. 已知限制与注意事项

- RemoteViews 布局能力有限：今日最多显示 6 条，一周每列最多显示 3 条，超出部分显示“+N”。
- 小组件显示未完成且有截止时间的任务；未定时任务不出现；主列表的前置阻塞过滤不作用于小组件。
- 一周视图固定为本周一到周日，不提供切换周。
- 刷新由系统 30 分钟周期和日期/时间/时区广播驱动，不保证分钟级实时；主应用运行时会随任务变化立即刷新。
- 添加弹窗由透明 Activity 承载，不是系统弹窗；小组件本身不能直接显示输入框。
- 选择器预览：Android 12+ 使用 `previewLayout` 让系统按真实布局渲染，旧版本或忽略预览布局的桌面回退到静态 `previewImage`；部分厂商桌面可能忽略预览布局，仍显示预览图或应用图标。预览布局与 PNG 静态预览图使用同一组示例任务、纸张配色、字体和图标尺寸；修改组件样式时必须重新生成两张 PNG。
- 本次只验证编译、APK 构建和纯函数测试，桌面外观与交互需在设备上验证。

## 8. 业务规则

- [INV-033](../../invariants.md) —— 两个组件都用纸张色，预览布局与静态预览图必须和实际组件一致。

## 9. 设计理由

- [桌面小组件采用RemoteViews与透明弹窗](decisions/桌面小组件采用RemoteViews与透明弹窗.md) —— 组件用 RemoteViews 绘制，添加任务走透明 Activity 弹窗。

## 10. 已知坑点

> 空 —— 本功能暂无专属坑点记录。
