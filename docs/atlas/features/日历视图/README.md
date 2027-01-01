# 日历视图

- 最后校验：2027-01-01（@ `main`）
- 状态：开发中
- 第三方契约：[节假日 API](../../interfaces.md#apisbo-节假日-api)

## 1. 业务需求

用户在日历纸查看当前月份、日期、任务点和官方节假日角标，点击有任务的日期后抽出当日纸。过去日期根据当天任务数绘制小点，包含已完成任务和重复实例，已删除任务不计入，最多绘制 8 个，超过 4 个时缩小点径与间距。日历支持按钮和左右滑动切换月份，切换时有左右滑入滑出和淡入淡出的过渡动画，拖动过程中不切换月份，仅在抬手且累计距离达到 48dp 时切换。右上角 WiFi 按钮用于手动拉取当年节假日数据，加载、成功、失败和每日额度都会真实反馈。日历纸在非中央位置时显示台历外观预览（红色页头、星期行和静态日期格），不使用活页纸预览。当日纸是选定日期的任务列表，时间芯片只显示 `HH:mm`，不再重复显示日期；选中今天时并入更早日期的逾期任务，并把已过截止时间的未完成任务放在“逾期”分组。

## 2. 入口与调用链

- 入口：点击非中央“日历”纸 → `TaskViewModel.setView(PaperView.CALENDAR)` → 中央纸显示 `CalendarPaper`。
- 标题栏：`CalendarPaper` 使用大号“历”字，右侧上半显示“日历”、下半显示当前年月，最右侧保留 WiFi 刷新按钮；页头继续使用红色背景和原有浅色字体。
- 月视图：`CalendarPaper`（`app/src/main/java/com/easytodo/wang/ui/CalendarPaper.kt:CalendarPaper`）以周一为每周第一天，显示 6 行日期格、月份导航、周末红字、今日红圈和任务点；今天和未来日期取活动任务，过去日期取当日纸同源任务，最多显示 8 个任务点，超过 4 个时点径由 4dp 缩为 3dp、间距由 2dp 缩为 1dp。
- 非中央预览：`PaperPileStage` 在非中央位置用 `CalendarPreview`（`app/src/main/java/com/easytodo/wang/ui/CalendarPaper.kt:CalendarPreview`）替换通用活页纸预览，并改用 `app/src/main/java/com/easytodo/wang/ui/CalendarPaper.kt:CalendarPaperSurface` 作为卡面；预览绘制当前年月红色页头、星期行和当月静态日期格，今日红圈，不响应交互，点击整张纸仍由舞台切换到日历纸。
- 月份切换：左右圆形按钮调用 `month.minusMonths(1)` 或 `month.plusMonths(1)`；日期格水平拖动累计达到 48dp 后，在抬手时切换月份，每次手势只触发一次。月份格由 `AnimatedContent`（`app/src/main/java/com/easytodo/wang/ui/CalendarPaper.kt:month`）按切换方向播放 220ms 的滑入/滑出与淡入/淡出动画，拖动过程中不改变 `month`。
- 年份加载：`LaunchedEffect` 按当前月份年份调用 `HolidayCalendar.ensureYear`；已有数据且未超过该年最后放假日时直接复用，否则请求官方 API。
- 手动刷新：右上角 WiFi 按钮（`app/src/main/java/com/easytodo/wang/ui/CalendarPaper.kt:CalendarPaper`）调用 `HolidayCalendar.manualRefresh`，显示加载中/失败状态，并把成功、失败或“今天已刷新过”结果通过 Snackbar 提示。
- 数据源：`HolidayCalendar`（`app/src/main/java/com/easytodo/wang/data/holiday/HolidayCalendar.kt:HolidayCalendar`）管理内置 2026/2027 数据、API 缓存、60 秒失败冷却和每日手动刷新额度。
- 网络与缓存：`HolidayApiClient`（`app/src/main/java/com/easytodo/wang/data/holiday/HolidayApiClient.kt:HolidayApi`）请求节假日 API；`HolidayCache`（`app/src/main/java/com/easytodo/wang/data/holiday/HolidayCache.kt:HolidayCache`）原子读写应用私有目录中的 holidays-cache.json。
- 角标：`HolidayBadge`（`app/src/main/java/com/easytodo/wang/ui/CalendarPaper.kt:HolidayBadge`）在日格右上角显示红“假”或蓝“班”；调休上班日优先于放假日。
- 任务点：`TaskViewModel` 为日历展开重复任务实例，`CalendarPaper` 按本地日期分组；日历今天和未来日期显示活动主任务，不按普通列表的前置阻塞规则隐藏。过去日期通过 `TaskQueries.pastCalendarTasksByDay`（`app/src/main/java/com/easytodo/wang/data/TaskQueries.kt:pastCalendarTasksByDay`）按 `TaskQueries.tasksOnDate` 计算，包含已完成任务和重复实例，跳过已删除任务；`CalendarPaper` 接收 `state.allTasks`，过去日期改用该结果绘制任务点。
- 日期点击：`PaperPileStage.selectDate` 调用 `TaskQueries.dayPaperTasks`（`app/src/main/java/com/easytodo/wang/data/TaskQueries.kt:dayPaperTasks`），先按日期取当天活动任务和按截止日期/完成日期归属的已完成任务；选中今天时再并入更早日期的逾期任务，并按任务 ID 去重。有记录时设置 `selectedDate`，无记录时关闭右侧纸并显示“N月N日没有安排”。
- 当日纸：`DayPaper`（`app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt:DayPaper`）显示日期标题、任务数量和任务行，包括历史已完成任务；`TaskListPresentation.splitOverdue`（`app/src/main/java/com/easytodo/wang/data/TaskListPresentation.kt:splitOverdue`）把未完成且已过截止时间的任务放入“逾期”分组，其余任务保持原顺序。时间芯片调用 `TaskListPresentation.chips(..., timeOnly = true)`（`app/src/main/java/com/easytodo/wang/data/TaskListPresentation.kt:chips`），只显示 `HH:mm`，不重复显示日期；点击任务继续打开右侧编辑纸。
- 关闭：再点已选日期、点击日历空白或系统返回键关闭当日纸；当日纸关闭按钮同时关闭编辑纸。
- 失败路径：API 超时、非零 code、空数据或缓存损坏时保留内置/现有数据，不抛错到界面；手动刷新失败消耗当天额度。

## 3. 涉及文件

| 文件 | 角色 | 关键符号 | 依赖与备注 |
|---|---|---|
| `app/src/main/java/com/easytodo/wang/ui/CalendarPaper.kt` | 台历月视图与非中央预览 | `CalendarPaper` | 单字标题、翻月滑入滑出动画、抬手切换、日期格、今日与过去日期任务点、WiFi 刷新、节假日角标和台历外观预览 |
| `app/src/main/java/com/easytodo/wang/data/holiday/HolidayCalendar.kt` | 节假日状态与规则 | `HolidayKind` | 自动加载、手动刷新、有效期内复用、失败冷却和每日额度 |
| `app/src/main/java/com/easytodo/wang/data/holiday/HolidayApiClient.kt` | 第三方 API 客户端 | `HolidayApiEntry` | OkHttp 10 秒超时、响应解析和坏条目收敛 |
| `app/src/main/java/com/easytodo/wang/data/holiday/HolidayCache.kt` | 节假日缓存 | `CachedHolidayYear` | holidays-cache.json 原子读写与损坏降级 |
| `app/src/main/java/com/easytodo/wang/data/TaskListPresentation.kt` | 时间芯片与逾期拆分 | `TaskChip` | 当日纸使用 `timeOnly` 只输出 `HH:mm`；`splitOverdue` 把已过截止时间的未完成任务拆到逾期分组 |
| `app/src/main/java/com/easytodo/wang/data/TaskQueries.kt` | 当日任务与逾期任务纯函数 | `TaskFilter` | `dayPaperTasks` 合并当天任务与今天的逾期任务，`overdueTasks` 取更早日期未完成任务，`pastCalendarTasksByDay` 按当日纸同源集合计算过去日期任务点 |
| `app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt` | 日期选择与当日纸 | `SearchResultRow` | 筛选当天任务和逾期任务、按逾期分组渲染、级联打开和关闭，非中央日历纸切换为台历外观 |
| `app/src/main/java/com/easytodo/wang/ui/TaskViewModel.kt` | 日历数据源 | `TaskUiState` | 展开重复任务实例 |
| `app/src/main/java/com/easytodo/wang/EasyTodoApplication.kt` | 应用装配 | `EasyTodoApplication` | 提供单例 `HolidayCalendar` |
| `app/src/main/java/com/easytodo/wang/MainActivity.kt` | Activity 入口 | `MainActivity` | 把节假日日历注入页面宿主 |

## 4. 数据流 / 关键流程

1. 打开日历纸后，`CalendarPaper` 收集 `HolidayState` 并确保当前年份数据可用。
2. 缓存有效时直接显示；缓存缺失或过期时请求官方 API，成功后更新内存与磁盘缓存。
3. 日格根据 `HolidayKind` 绘制“假/班”角标；今天和未来日期按活动任务绘制任务点，过去日期按当日纸同源任务集合计算任务点数量。
4. 用户点击 WiFi 按钮时，先写入当日手动刷新额度，再强制请求；结果更新按钮状态和 Snackbar。
5. 用户点击日期，舞台使用同一时区规则获取活动任务和已完成记录并绘制当日纸。
6. 当天没有任何记录时，当日纸退出级联。

## 5. 对外接口

- HTTP：`GET https://api.apisbo.com/holidays/year/{year}`，契约见 [interfaces](../../interfaces.md#apisbo-节假日-api)。
- 事件：无。
- 定时任务：无；进入日历和手动刷新时按需加载。
- 页面入口：七纸舞台中的“日历”纸。

## 6. 配置与依赖

- 环境变量：空。
- 第三方：OkHttp、apisbo 节假日 API（见 [interfaces](../../interfaces.md#apisbo-节假日-api)）。
- 数据表：空 —— 任务来自本地 JSON，节假日缓存位于应用私有目录。
- 系统权限：`INTERNET`、`ACCESS_NETWORK_STATE`。

## 7. 已知限制与注意事项

- 不显示农历。
- 任务点最多显示 8 个，超过 4 个时缩小点径与间距，超过 8 个没有溢出提示。
- 重复任务未来实例按规则展开，不落库；今天和未来日期只展示活动任务，过去日期的小点包含已完成任务和重复实例，已删除任务不显示，当日纸可查看历史已完成记录。重复任务每完成一次会另存一条已完成记录，过去日期小点和当日纸按该记录显示这次完成。
- 离开日历纸后返回会回到当前月份，不保留翻月状态。
- 官方 API 无可用数据时使用内置 2026/2027 数据；未知年份降级为周末判断且不显示角标。
- 本轮只验证编译，未在设备上验证网络与刷新交互。

## 8. 业务规则

> 空 —— 本功能暂无专属硬约束。

## 9. 设计理由

> 空 —— 本功能暂无专属决策记录。

## 10. 已知坑点

> 空 —— 本功能暂无专属坑点记录。
