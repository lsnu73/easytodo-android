# 桌面小组件采用 RemoteViews 与透明弹窗

- 日期：2026-12-02
- 状态：已采纳
- 关联约束：INV-002、INV-011
- 关联坑点：空 —— 本轮未产生坑点记录。

## 背景

需要新增“今日待办”和“一周待办”两个安卓桌面小组件，支持标题栏添加/刷新、按时间排序展示待办、勾选完成，并在添加时识别中文时间词。项目界面使用 Jetpack Compose，任务数据保存在本地 JSON，所有写入经 `TaskRepository` 串行执行。小组件运行在系统桌面进程中，界面只能由 `RemoteViews` 描述；系统不允许小组件自身弹出自定义的输入窗口。

## 候选方案

| 方案 | 优点 | 缺点 |
|---|---|---|
| 原生 AppWidgetProvider + RemoteViews（最终采用） | 不新增依赖；系统原生支持；布局与点击通过 PendingIntent 直接接入现有广播/Activity | 可用控件有限；不能复用 Compose；列表需手动 `addView`，显示条数受限 |
| Glance | 写法接近 Compose；支持 LazyColumn 等组件 | 需新增依赖并与项目 Compose BOM 版本对齐；弹窗仍需 Activity；数据仍需适配为 Glance 状态 |
| 桌面快捷方式或只读图标 | 实现成本最低 | 无法在桌面查看待办列表，不满足需求 |

添加输入同样存在取舍：

| 方案 | 优点 | 缺点 |
|---|---|---|
| 透明主题 Activity + Compose 表单（最终采用） | 可复用 Compose、Material 控件和现有中文时间解析；表现为弹窗，停留时间短 | 需要单独声明 Activity 和透明主题；属于应用界面而非系统弹窗 |
| 打开主应用编辑纸 | 复用现有编辑流程 | 必须跳转应用，不是小组件内弹窗 |
| RemoteViews 内嵌输入 | 不离开桌面 | RemoteViews 不能可靠承载文本框、日期/时间选择和下拉选项 |

列表条数同样存在取舍：一周视图需要 7 列，系统集合视图（ListView/RemoteViewsService）无法为每列各提供一个集合。统一采用固定条数加“+N”溢出提示：今日 6 条，一周每列 3 条。

## 结论与理由

采用原生 RemoteViews，避免为两个小组件引入新的 UI 依赖和版本对齐成本；添加输入由透明主题 Activity 承载，保留 Compose 表单和 `QuickTaskParser` 中文时间解析；列表采用固定条数加溢出提示，因为一周七列无法各自使用系统集合视图，而今日单独使用可滚动集合会导致两套列表实现不一致。

数据读写复用 `EasyTodoApplication` 中的 `TaskRepository` 单例：小组件在应用未启动时先 `load()` 再写，避免用空列表覆盖任务文件（INV-002）；勾选完成使用 `completeTaskIfDueAt` 携带预期时间，避免旧点击作用于已经变化的重复任务（INV-011）。刷新由系统 `updatePeriodMillis`（约 30 分钟）、日期/时间/时区广播、小组件刷新按钮和主应用任务变化共同触发；主应用运行期间由 `MainActivity` 收集任务状态即时刷新。

未来出现以下情况时应重新评估：需要可滚动列表或更多行数；小组件需要复杂交互（拖拽、多选、内嵌编辑）；Glance 版本与项目 Compose 依赖稳定对齐，且需要复用 Compose 主题；或者产品要求小组件与主应用共用同一套 Compose 页面结构。

## 相关功能代码

- 功能文档：[atlas/features/桌面小组件.md](../../atlas/features/桌面小组件.md)
- 核心文件：`app/src/main/java/com/easytodo/wang/widget/WidgetUpdater.kt:30`（`WidgetUpdater.updateAll`）
- 核心文件：`app/src/main/java/com/easytodo/wang/widget/WidgetProviders.kt:11`（`BaseWidgetProvider`）
- 核心文件：`app/src/main/java/com/easytodo/wang/widget/WidgetAddTaskActivity.kt:12`（`WidgetAddTaskActivity`）
- 核心文件：`app/src/main/java/com/easytodo/wang/data/widget/WidgetTaskModel.kt:46`（`WidgetTaskModel.today`）
