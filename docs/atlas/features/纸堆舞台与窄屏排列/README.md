# 纸堆舞台与窄屏排列

- 最后校验：2026-12-26（@ `main`）
- 状态：开发中

## 1. 业务需求

安卓端复刻电脑端七张纸共用桌面的导航方式，不使用底部导航栏。七张纸始终保留完整纸面，中央纸宽度为舞台宽度的 94%；非中央纸按固定槽位缩放、旋转并部分遮挡。切换纸张时，两张纸交换位置，不用内容淡入淡出代替。窄屏级联的当前纸从舞台左侧 12% 处展开到右边框；编辑纸输入时只缩短编辑纸高度让出输入法区域，舞台和木纹背景保持原位。回收站纸使用带破损边缘的素色纸面，删除项与页眉一起左移，增加每行可用宽度。

## 2. 入口与调用链

- 入口：`EasyTodoApp`（`app/src/main/java/com/easytodo/wang/ui/TaskScreens.kt:EasyTodoApp`）默认显示 `PaperPileScreen`。
- 纸序：`PaperView`（`app/src/main/java/com/easytodo/wang/ui/PaperView.kt:PaperView`）固定为未定时、画布、日历、已删除、近7天、明天、今天。窄屏槽位按纸序索引取 `MobileSlots`：上方从左到右为已删除、画布、日历，下方从左到右为未定时、近7天、明天、今天。
- 舞台：`PaperPileStage`（`app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt:PaperPileStage`）为七张纸分别计算位置、旋转和缩放，并绘制当日纸、时间线和编辑纸。
- 共享尺寸：`paperWidth`、`paperHeight`、`paperBaseScale`（`app/src/main/java/com/easytodo/wang/ui/PaperMotion.kt:paperBaseScale`）供任务纸和设置资料卷共用。
- 槽位：`paperPose`（`app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt:paperPose`）在窄屏使用桌面 `MSlots`，宽屏使用桌面 `Slots`；中央纸默认居中，打开右侧纸时左移并缩小。
- 窄屏级联位置：`MobileCascadeLeft`、`MobileCascadeWidth`、`MobileCascadePreviousLeft`、`MobileCascadeRootOffset` 和 `MobileCascadeRootDeepOffset`（`app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt:MobileCascadeRootDeepOffset`）集中控制右侧纸左边距、宽度和主纸让位距离。当前纸从舞台左侧 12% 处展开，宽度为 `1f - MobileCascadeLeft`，即舞台宽度的 88%，右边与舞台右边框对齐；打开详情后时间线移到左侧 2%，主纸进一步左移。
- 预览标题：`PaperPreview`（`app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt:PaperPreview`）仅对窗口下方槽位的纸张把标题放在纸面 2/3 高度；上方和侧方纸张保持原标题居中布局。`PaperPreviewHeading` 使用大号字形、标题和说明，画布预览使用独立的 `CanvasPreview` 白板封面，日历纸在非中央位置使用独立的 `CalendarPreview` 台历封面和 `CalendarPaperSurface`，不使用活页纸预览。
- 顶栏搜索：`buildSearchResults`（`app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt:buildSearchResults`）普通模式跨纸张搜索任务标题，设置模式搜索设置条目；`SearchResultsDropdown` 在内容区顶部显示最多 8 条结果，每次非空输入都重新展开。
- 顶栏同步：通知铃铛左侧新增刷新图标（`sync-button`，`app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt:PaperPileScreen`），点击调用 `SyncViewModel.syncNow()` 强制执行一次同步；即使没有本地变更也会联系主机并刷新“最近同步”。结果显示在顶栏下方 3 秒：成功为“同步成功”，失败为“同步失败：原因”，未配对或未启用时提示先配对并连接主机；不改变纸张或筛选。
- 切换：点击非中央纸 → `TaskViewModel.setView` → 更新筛选条件 → 两张纸的位移、旋转和缩放动画交换位置。
- 动画：`app/src/main/java/com/easytodo/wang/ui/PaperMotion.kt:paperWidth` 定义纸张贝塞尔曲线；关闭、极速、完全档分别使用 0、150、300ms。
- 中央内容：`TaskPaperContent` 按当前纸显示任务列表、日历或画布；列表纸使用随内容滚动的 42dp 横格背景，任务行与分组头各占一档。画布使用 `CanvasPaperSurface` 白板外壳，不使用活页纸纹理。
- 回收站纸面与边距：`PaperPileStage` 对 `PaperView.TRASH` 使用 `DamagedPaperSheet`（`app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt:PaperPileStage`），不绘制横格、装订线和打孔；`TaskListPaper` 以 `trash` 标记去掉 `listRuling()`，页眉与列表起始边距在回收站使用 `TrashContentStart`（`app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt:TrashContentStart`，14dp），列表右侧留 12dp。普通任务纸页眉、任务列表和当日纸起始边距统一使用 `PaperBindingLineX`（`app/src/main/java/com/easytodo/wang/ui/theme/PaperVisuals.kt:PaperBindingLineX`，30dp），列表右侧不再保留额外边距。空状态同样使用对应起始边距且不显示横格。
- 级联关闭：`onBlankPaperTap`（`app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt:onBlankPaperTap`）在指针 `Final` 阶段接收未被子控件消费的点击。中央纸空白关闭全部右侧纸；时间线内容空白由时间线自身的无操作点击处理消费，不关闭任何纸张；任务行、日期格和按钮自行处理点击。
- 手机右滑返回：`onHorizontalSwipeBack`（`app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt:onHorizontalSwipeBack`）在窄屏级联状态下监听向右拖动；`closeTopPaper`（`app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt:closeTopPaper`）按详情、时间线、当日纸的顺序关闭一层，关闭详情时调用 `saveAndDismissEditor` 保存草稿。时间线切到画布后停用外层右滑返回，避免与卡片拖动和框选冲突。
- 关闭回调的状态读取：手势协程用 `pointerInput(Unit)` 只启动一次，长期持有同一个回调实例；Compose 会把 `::closeTopPaper` 这类局部函数引用记忆成首次组合时创建的对象。因此 `closeTopPaper` 与 `saveAndDismissEditor` 读取的 `currentEditorOpen`、`currentEditorTask`、`currentTimelineTask`（`app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt:currentTimelineTask`）必须是 `rememberUpdatedState` 持有者，`editorDraft` 与 `selectedDate` 必须使用不带 key 的 `remember`，保证状态对象身份不变、调用时取到最新值。按值捕获参数或给 `remember` 加 key 都会让手势读到过期值。通用做法见 [Compose回调身份与状态捕获](../../playbook/Compose回调身份与状态捕获.md)。
- 窄屏级联：当日纸、时间线和编辑纸使用同一组右侧纸尺寸与动画。时间线打开时隐藏当日纸；时间线节点打开详情后，时间线向左让位并保留左侧可见区域。关闭详情后恢复时间线，关闭时间线后恢复当日纸或中央纸。
- 输入法让位：`MainActivity` 在 `AndroidManifest.xml` 设置 `adjustResize`，Scaffold 内容容器与 `TaskEditorScreen` 滚动列都不调用 `imePadding`。`PaperPileStage` 用 `WindowInsets.ime.getBottom` 减去 `WindowInsets.navigationBars.getBottom` 得到 `imeOverlap`，编辑纸高度 `editorHeight` 取 `detailHeight` 与 `stageHeight - imeOverlap - detailY * 2` 的较小值，下限为 1dp；只有 `editor-paper` 的 `.height(editorHeight)` 变化，纸张顶部位置、纸堆舞台和木纹背景保持全屏原状。规则见 [INV-039](../../invariants.md)，症状见 [输入法弹出挤压整页](pitfalls/输入法弹出挤压整页.md)。
- 返回按钮：编辑纸使用页头返回按钮，当日纸使用右上角关闭按钮；时间线标题栏不再放左侧返回箭头，使用右侧 × 关闭，画布模式使用“关闭”和“⇋ 时间线”两个按钮。系统返回与右滑使用同一逐级关闭顺序。
- 时间线外观：非画布模式使用 `TimelinePaperSurface`（`app/src/main/java/com/easytodo/wang/ui/TaskTimelineScreen.kt:TimelinePaperSurface`）素色纸面，不使用横格、打孔和竖向装订线；标题栏只保留“时间线·分步”“⇄ 画布”和右侧 ×，不显示左侧返回箭头、时间芯片和说明小字。
- 时间线画布：时间线切到画布后，外层从 `TimelinePaperSurface` 切换为 `CanvasPaperSurface`，纸张旋转归零；画布模式保留同一级联位置，标题按钮顺序为“关闭”“⇋ 时间线”，空白点击由画布消费，外层右滑返回停用。
- Snackbar：所有操作提示统一显示 3 秒后自动消失，由 `SnackbarHostState.showTimedSnackbar`（`app/src/main/java/com/easytodo/wang/ui/FeedbackSnackbar.kt:showTimedSnackbar`）实现，不再区分 Long/Short。`GhostSnackbar`（`app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt:GhostSnackbar`）正文允许点击穿透，操作按钮保持可点击，并设置礼貌读屏播报。
- 画布：`PaperPileScreen` 在画布纸调用 `CanvasPaper`（`app/src/main/java/com/easytodo/wang/ui/CanvasPaper.kt:CanvasPaper`）；白板外观、放置、手势、关系连线和布局持久化详见 [画布视图](../画布视图/README.md)。
- 回收站清空：`TaskPaperContent` 在 `PaperView.TRASH` 且列表非空时，于纸张右下角用 `Box`+`IconButton` 叠加一个圆形删除按钮（`Icons.Default.Delete`、红色描边、`empty-trash-button`），点击置位 `showEmptyTrashDialog` 弹出「清空回收站」确认弹窗；该弹窗由 `PaperConfirmDialog`（`app/src/main/java/com/easytodo/wang/ui/PaperConfirmDialog.kt:PaperConfirmDialog`）绘制，标题、正文和按钮文字居中，「清空」与「取消」两个按钮并排显示，「清空」为金色主按钮。顶栏在回收站纸隐藏「添加」和旧的「清空」文字按钮（`TaskPaperHeader` 的添加可见参数传入 `state.view != PaperView.TRASH`）。
- 失败路径：空列表显示纸面提示；回收站清空需要二次确认；删除后 Snackbar 可撤销。

## 3. 涉及文件

| 文件 | 角色 | 关键符号 | 依赖与备注 |
|---|---|---|
| `app/src/main/java/com/easytodo/wang/ui/PaperView.kt` | 七纸顺序与筛选映射 | `PaperView` | 七纸顺序同时决定窄屏与宽屏槽位 |
| `app/src/main/java/com/easytodo/wang/ui/TaskViewModel.kt` | 中央纸与数量状态 | `TaskUiState` | 合并任务、纸序和搜索词 |
| `app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt` | 纸堆舞台 | `SearchResultRow` | 槽位、纸张移动动画、预览纸、窄屏级联参数与 88% 宽度、编辑纸输入法高度、级联关闭、右滑返回、列表横格、普通纸与回收站边距、任务行芯片测量与紧凑标签、当日纸逾期分组、画布入口与顶栏同步结果提示 |
| `app/src/main/java/com/easytodo/wang/MainActivity.kt` | Activity 入口与输入法模式 | `MainActivity` | `AndroidManifest.xml` 设置 `windowSoftInputMode=adjustResize`，避免系统抬升整页 |
| `app/src/main/java/com/easytodo/wang/ui/TaskTimelineScreen.kt` | 时间线与关系画布 | `TimelinePaperSurface` | 步骤族节点、画布切换和节点详情入口 |
| `app/src/main/java/com/easytodo/wang/ui/PaperMotion.kt` | 动画参数 | `paperWidth` | 时长和纸张缓动曲线 |
| `app/src/main/java/com/easytodo/wang/ui/CalendarPaper.kt` | 中央日历纸与非中央预览 | `CalendarPreview` | 月份、抬手翻月与滑入滑出动画、日期格、任务点、节假日角标、WiFi 刷新和台历外观预览 |
| `app/src/main/java/com/easytodo/wang/ui/CanvasPaper.kt` | 画布纸 | `CanvasEdge` | 卡片放置、手势、关系连线、展开与布局保存 |
| `app/src/main/java/com/easytodo/wang/ui/FeedbackSnackbar.kt` | 操作提示 | `showTimedSnackbar` | 所有 Snackbar 统一定时 3 秒后消失 |
| `app/src/main/java/com/easytodo/wang/ui/PaperConfirmDialog.kt` | 确认弹窗 | `DialogTextTone` | 清空回收站确认弹窗的绘制与文案，两个按钮并排显示 |
| `app/src/main/java/com/easytodo/wang/ui/TaskScreens.kt` | 页面宿主 | `PendingTimeEdit` | 管理编辑纸、设置层与同步结果状态 |

## 4. 数据流 / 关键流程

1. Repository 加载任务后，ViewModel 计算七张纸的数量和当前纸内容。
2. 用户点击非中央纸，ViewModel 更新选中纸和筛选条件。
3. 七张纸保持相同尺寸，各自动画移动到目标槽位；中央纸切换为完整内容，原中央纸切换为预览内容。
4. 用户点击任务，页面宿主按关系打开时间线或编辑纸；点击中央纸空白或系统返回键按层级关闭。
5. 窄屏级联状态下向右拖动，按“详情 → 时间线 → 当日纸 → 中央纸”的顺序回退；每层关闭后恢复下一层的位置与可见性。
6. 画布布局保存在本地；卡片关系通过 Repository 写回，展开只改变展示容器。
7. 搜索词同时用于当前纸筛选和顶栏结果下拉层；下拉层使用完整任务集合，不改变纸序和槽位。

## 5. 对外接口

- HTTP：无。
- 事件：无。
- 定时任务：无。
- 页面入口：`MainActivity` 是唯一 Launcher Activity。

## 6. 配置与依赖

- 环境变量：空。
- 第三方：空 —— 纸堆舞台本身不访问网络。
- 数据表：空。
- 断点：舞台宽度小于 760dp 时使用桌面窄屏槽位。

## 7. 已知限制与注意事项

- 画布手势与关系连线的限制见 [画布视图](../画布视图/README.md)。
- 日历不支持农历。
- 已实现分步时间线和节点详情纸；步骤族画布复用全局画布手势，但不写入全局布局。
- 窄屏级联参数按当前手机尺寸调整，当前纸宽度为舞台宽度的 88% 并贴齐右边框；极端宽高比或特大字体下仍需检查左侧可见区域。
- 输入法让位只改变编辑纸高度，编辑纸顶部位置固定在上方 2% 处；超小屏幕或大尺寸悬浮键盘下编辑纸剩余高度可能很小，需要真机检查滚动可达性。
- 右滑、空白点击等手势回调长期存活，新增关闭入口时若按值捕获舞台参数或给草稿状态加 `remember` key，会重新出现「纸张关闭但修改未保存」；判定标准见 INV-014。
- 时间线空白点击不执行关闭；打开时间线后只能通过标题栏 ×、画布模式“关闭”按钮或系统返回退出。
- 时间线画布模式不提供外层右滑返回，避免与卡片拖动、框选冲突；关闭画布使用“关闭”按钮或系统返回。
- 所有操作提示固定 3 秒，删除撤销的可操作时间也从原 Long 时长缩短为 3 秒。

## 8. 业务规则

- [INV-005](../../invariants.md) —— 七纸同尺寸并守槽位，切纸必须动画交换位置而不是淡入淡出。
- [INV-006](../../invariants.md) —— 级联关闭必须区分空白点击与子控件点击，子控件自己消费事件。
- [INV-014](../../invariants.md) —— 长期存活手势回调只读 `rememberUpdatedState` 持有者与无 key 状态。
- [INV-039](../../invariants.md) —— 输入法弹出时只缩短编辑纸高度，舞台和木纹背景不得整体上移。

## 9. 设计理由

- [手机端复刻桌面纸张布局](decisions/手机端复刻桌面纸张布局.md) —— 手机端沿用桌面七纸槽位与移动动画，不用底部导航。
- [手机端采用单列列表与全屏编辑](decisions/手机端采用单列列表与全屏编辑.md) —— 首版全屏编辑方案已被七纸布局取代，仅存档。
- [分步时间线与窄屏级联布局](decisions/分步时间线与窄屏级联布局.md) —— 窄屏用右纸让位与三级级联承载时间线和详情。
- [操作提示统一三秒](decisions/操作提示统一三秒.md) —— 所有 Snackbar 与操作提示统一 3 秒消失。

## 10. 已知坑点

- [动画容器叠放页眉与正文](pitfalls/动画容器叠放页眉与正文.md) —— 页眉与正文必须在同一列内叠放，不能用动画容器并列。
- [滚动容器吞掉纸面空白点击](pitfalls/滚动容器吞掉纸面空白点击.md) —— 滚动容器不得消费空白点击，否则无法收起级联纸。
- [级联纸关闭时立即移除](pitfalls/级联纸关闭时立即移除.md) —— 关闭动画结束前不能从组合中移除纸张。
- [手势回调持有过期状态导致右滑不保存](pitfalls/手势回调持有过期状态导致右滑不保存.md) —— 长期回调捕获过期状态会让右滑静默跳过保存。
- [输入法弹出挤压整页](pitfalls/输入法弹出挤压整页.md) —— 输入法让位必须只作用于编辑纸，外层 imePadding 会压缩整个舞台。
