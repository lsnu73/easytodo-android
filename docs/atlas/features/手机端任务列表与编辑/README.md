# 手机端任务列表与编辑

- 最后校验：2027-01-01（@ `main`）
- 状态：开发中


## 1. 业务需求

用户需要在手机上查看、搜索和完成任务，并在中央纸右侧添加或编辑任务。顶栏搜索跨纸张匹配任务标题并显示结果下拉层，选中结果后可继续下一次搜索；编辑纸复刻电脑端作文纸详情，可修改标题、备注、截止时间、提醒和重复规则，时间显示到分钟。关闭编辑纸时自动保存当前草稿，添加标题时支持中文日期、提醒和重复词识别并直接写入任务。“今天”纸先按原顺序显示未完成任务，再把更早日期未完成和今天已过截止时间的任务归入“逾期”分组放在未完成待办下方，已完成任务仍放在末尾“已完成”分组。任务行右侧的时间、提醒、重复、步骤和关系芯片不再使用图标，按类型使用不同底色；标题宽度不足时提醒和重复芯片自动换成单字短标签。新建任务纸页眉显示“添”，编辑任务纸页眉显示“详”。涉及父子步骤或前置依赖的任务先打开分步时间线，可切换为步骤族画布，再打开节点详情。

## 2. 入口与调用链

- 启动入口：`MainActivity.onCreate`（`app/src/main/java/com/easytodo/wang/MainActivity.kt:onCreate`）创建任务、设置、AI 设置和通知 ViewModel，处理系统通知点击意图，在木纹背景上显示 `EasyTodoApp`。
- 页面宿主：`EasyTodoApp`（`app/src/main/java/com/easytodo/wang/ui/TaskScreens.kt:EasyTodoApp`）保存 `editorOpen`、`editingTask`、`timelineTask`、`settingsOpen` 和设置分类，始终保留 `PaperPileScreen` 作为底层页面。
- 全局搜索：顶栏输入关键词后，`buildSearchResults`（`app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt:buildSearchResults`）按标题搜索全部未删除任务并取前 8 条；结果展示归属纸张、标题和截止时间。`onValueChange`（`app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt:buildSearchResults`）在非空输入时重新展开下拉层，选中结果后清空关键词，因此可以连续搜索。
- 任务打开路由：`EasyTodoApp.openTask`（`app/src/main/java/com/easytodo/wang/ui/TaskScreens.kt:openTask`）检查直接父子、前置和后置关系；普通任务打开编辑纸，相关任务打开时间线，再次点击同一相关任务关闭时间线。画布卡片和系统通知仍通过 `openEditor` 直接打开详情。
- 分步时间线：`TaskTimelineScreen`（`app/src/main/java/com/easytodo/wang/ui/TaskTimelineScreen.kt:TaskTimelineScreen`）按 `TaskRelations.timelineFamily` 展示整族节点、行内时间和完成状态，父任务在前；`TimelineRail` 使用 `RailLayout` 绘制最多 3 条轨道的分支图。点击节点打开详情，点击圆圈切换完成。“画布”按钮切换到当前步骤族的 `CanvasPaper`，支持放置、连线和移除，但不持久化布局。
- 添加：中央纸页眉按钮或空状态提示 → `openEditor(null)` → `PaperPileStage` 在右侧绘制 `TaskEditorScreen` → 保存 → `TaskViewModel.addTask` → `TaskRepository.addTask`。同步前台通知的“添加待办”动作通过 `MainActivity.ACTION_ADD_TASK` 触发同一入口（`app/src/main/java/com/easytodo/wang/ui/TaskScreens.kt:editorOpen` 的 `LaunchedEffect(addTaskRequested)`），打开前关闭通知中心和设置层。
- 编辑：点击任务行 → `selectTask` → 打开右侧编辑纸；再次点击同一任务 → 保存并关闭编辑纸。
- 草稿保存：`TaskEditorScreen` 通过 `TaskEditorDraft` 和 `onDraftChange`（`app/src/main/java/com/easytodo/wang/ui/TaskEditorScreen.kt:TaskEditorDraft`）上提当前字段；`PaperPileStage.saveAndDismissEditor`（`app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt:saveAndDismissEditor`）统一处理返回按钮、系统返回、右滑、空白点击、日期切换和纸张切换。
- 草稿状态的存活期：`editorDraft`（`app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt:editorDraft`）使用不带 key 的 `remember`，状态对象身份终身不变。右滑手势长期持有首次组合时创建的关闭回调，若给 `editorDraft` 加 `remember(editorOpen, editorTask?.id)` 这类 key，编辑纸打开时会重建状态对象，旧回调仍指向最初那份空草稿，表现为纸张关闭但修改未保存。返回按钮与系统返回每次重组重新注册回调，不受此影响。判定标准见 [INV-014](../../invariants.md#inv-014)，根因见 [2026-12-01-手势回调持有过期状态导致右滑不保存](../纸堆舞台与窄屏排列/pitfalls/手势回调持有过期状态导致右滑不保存.md)。
- 防误存：纸张切换时比较 `previousEditorTaskId`，只有编辑任务未变化时才保存并关闭旧草稿。
- 字段保存：`TaskEditorScreen.onSave`（`app/src/main/java/com/easytodo/wang/ui/TaskEditorScreen.kt:TaskEditorScreen`）回传标题、备注、截止时间、`ReminderRule` 和 `RecurrenceRule`；`TaskScreens.saveTaskEdit`（`app/src/main/java/com/easytodo/wang/ui/TaskScreens.kt:saveTaskEdit`）新增或更新任务。
- 时间顺序警告：只有实际修改截止时间时，`TaskRelations.timeUpdateConflicts`（`app/src/main/java/com/easytodo/wang/data/TaskRelations.kt:timeUpdateConflicts`）才双向检查直接前置和直接后置；冲突时 `TaskScreens` 弹出共用确认弹窗 `PaperConfirmDialog`（标题「时间顺序冲突」，按钮「仍要保存」为金色、「取消修改」），取消不写入，仍要保存按软约束放行。无时间一侧不参与校验，存量冲突不阻止备注等无关编辑。
- 时间显示：`TaskEditorScreen` 的“时间”值使用 `yyyy-MM-dd HH:mm`（`app/src/main/java/com/easytodo/wang/ui/TaskEditorScreen.kt:TaskEditorScreen`），单元格允许两行，避免窄屏截断分钟。
- 提醒选择：点击“提醒”格（`app/src/main/java/com/easytodo/wang/ui/TaskEditorScreen.kt:TaskEditorScreen`）打开纸面选项弹窗 `PaperOptionDialog`，支持不提醒、准时、提前 5 分钟/1 小时/1 天和自定义数量单位。
- 重复选择：点击“重复”格（`app/src/main/java/com/easytodo/wang/ui/TaskEditorScreen.kt:TaskEditorScreen`）打开同一样式的选项弹窗，支持每天、每周、每月、每年、只工作日和只节假日。
- 完成：详情页“完成”按钮保存当前字段并调用 `TaskRepository.setCompleted`；普通任务写入完成时间，重复任务推进到下一实例并另存一条已完成任务记录，该记录按本次截止时间进入“今天”纸和当日纸的已完成分组。
- 删除：普通任务删除先显示红色划掉态，再调用 Repository 软删除；未完成的重复任务在详情页和列表行删除时先弹出重复任务范围弹窗 `RecurringDeleteDialog`（共用确认弹窗，标题「删除重复任务」，正文「当前待办“任务名”，请选择删除范围。」，任务名加粗，四个按钮自上而下为「仅删本次」（金色）、「仅删未来（保留本次）」、「全部删除（含已完成）」、「取消」），已完成任务直接删除；存在同父级后续步骤或前置链后置任务时，列表行和详情纸都先弹出步骤删除范围确认弹窗（标题「删除分步待办」，按钮为「删除当前待办和后置待办」「只删除当前待办」「取消」），选择「只删除当前待办」后再进入重复任务范围判断；列表行删除后显示“已移到回收站”提示并提供撤销，回收站显示恢复按钮。所有操作提示统一 3 秒后消失，撤销入口也只保留 3 秒。
- 中文解析：新增标题输入时调用 `NaturalTimeParser.parse`，识别结果填充截止时间、提醒和重复；手动选择会覆盖对应解析结果。识别出的时间、提醒和重复词在标题输入框内就地高亮，不再另起一行显示“已识别”和清理后的标题。
- 添加窗口：新建任务纸不显示“可输入：明天下午3点开会、周五、12月20日、提前5分钟”的示例提示，也不显示步骤列表；中文解析仍在标题输入时生效。
- AI 拆解：新建任务纸点击“AI 拆解”，标题或细节任一有内容即可使用；生成期间按钮显示转圈和“AI 处理中…”，首次使用弹出共用确认弹窗（标题「AI 任务拆解」，正文「任务标题与细节将发送到您在设置中配置的 AI 服务商。是否继续？」，按钮「同意并继续」（金色）与「取消」），确认后调用 `TaskViewModel.generateWithAi`；成功或降级结果关闭编辑纸并通过 Snackbar 反馈，详见 [AI任务生成](../AI任务生成/README.md)。
- 步骤：父任务详情显示直接步骤，点击步骤切换完成状态；每行右侧可点开「设置时间」为该子任务单独选择截止时间；步骤列表只在编辑已有任务时显示，添加窗口不显示；普通列表不显示步骤行。
- 列表展示：`TaskListPresentation` 负责今天/近 7 天分组、完成组、阻塞过滤和时间/提醒/重复/步骤标签。“今天”纸先输出今天未逾期的未完成任务，再输出“逾期”分组：`TaskQueries.overdueTasks`（`app/src/main/java/com/easytodo/wang/data/TaskQueries.kt:overdueTasks`）取更早日期未完成且未被阻塞的任务，再并入今天已过截止时间的任务，按任务 ID 去重后按截止时间排序；已完成任务仍放在末尾“已完成”分组（`app/src/main/java/com/easytodo/wang/data/TaskListPresentation.kt:TaskListPresentation`）。
- 任务芯片：`TaskListPresentation.chips`（`app/src/main/java/com/easytodo/wang/data/TaskListPresentation.kt:chips`）为时间、提醒、重复、步骤序号、步骤进度和关系生成 `TaskChip`，用 `TaskChipKind` 区分类型；提醒和重复芯片只显示文字，不显示图标。`TaskRow`（`app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt:TaskRow`）在 `BoxWithConstraints` 中测量标题和完整芯片宽度，当完整芯片会把标题压到实际标题宽度以下时调用 `TaskListPresentation.useCompactChips` 与 `TaskListPresentation.compactChips`；`compactReminderText` 把准时缩为“准”，`compactRecurrenceText` 把每天、每周、每年、只工作日、只节假日分别缩为“天”“周”“年”“公”“假”，每月保持原标签。芯片区域至少给标题保留 48dp，空间仍不足时芯片横向滚动；时间、提醒、重复、步骤和逾期芯片使用不同底色与文字色。
- 编辑纸页眉：`DetailSheetHeader`（`app/src/main/java/com/easytodo/wang/ui/TaskEditorScreen.kt:DetailSheetHeader`）在新建任务时显示大号红字“添”，编辑已有任务时显示“详”，左侧内边距为 18dp，与日历和画布页眉的字形位置对齐。
- 键盘让位：编辑纸输入标题或备注时不移动舞台和木纹背景，只缩短编辑纸自身高度；具体计算见 [纸堆舞台与窄屏排列](../纸堆舞台与窄屏排列/README.md) 与 [INV-039](../../invariants.md)。
- 关闭：系统返回和右滑按“详情 → 时间线 → 当日纸 → 中央纸”逐级返回；时间线、编辑纸和当日纸都有返回或关闭按钮，点击中央纸空白关闭全部右侧纸。
- 失败路径：清理后的标题为空白时保存按钮禁用；Repository 拒绝空白标题；清空回收站取消后不修改数据。

## 3. 涉及文件

| 文件 | 角色 | 关键符号 | 依赖与备注 |
|---|---|---|
| `app/src/main/java/com/easytodo/wang/MainActivity.kt` | Activity 入口 | `MainActivity` | 创建 ViewModel、处理系统通知意图和根页面 |
| `app/src/main/java/com/easytodo/wang/EasyTodoApplication.kt` | 应用入口 | `EasyTodoApplication` | 提供任务、设置、通知、AI、画布布局和节假日日历 |
| `app/src/main/java/com/easytodo/wang/ui/TaskScreens.kt` | 页面状态宿主 | `PendingTimeEdit` | 管理时间线、编辑纸、设置分类和通知页，组装保存与时间冲突回调 |
| `app/src/main/java/com/easytodo/wang/ui/TaskTimelineScreen.kt` | 分步时间线与步骤族画布 | `TaskTimelineScreen` | RailLayout 图道、完成状态、画布切换和节点详情入口 |
| `app/src/main/java/com/easytodo/wang/ui/TaskViewModel.kt` | 界面状态 | `TaskUiState` | 合并任务、纸张、数量和搜索词，透传提醒/重复 |
| `app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt` | 搜索、任务行与级联编辑 | `SearchResultRow` | 全局搜索、草稿保存、完成、删除、重复任务与步骤删除范围、恢复、空白点击关闭、任务芯片测量与紧凑标签、编辑纸输入法高度 |
| `app/src/main/java/com/easytodo/wang/ui/FeedbackSnackbar.kt` | 操作提示 | `FeedbackSnackbarMillis` | Snackbar 统一定时 3 秒后消失 |
| `app/src/main/java/com/easytodo/wang/ui/TaskEditorScreen.kt` | 作文纸详情 | `TaskEditorDraft` | 标题、备注、时间、提醒、重复、草稿上提、标题高亮、纸面选项弹窗、步骤、AI 拆解、完成、重复任务与步骤删除范围弹窗、新建“添”与编辑“详”页眉、18dp 页眉左距 |
| `app/src/main/java/com/easytodo/wang/ui/PaperConfirmDialog.kt` | 共用弹窗 | `DialogTextTone` | 确认弹窗与选项弹窗的纸面样式、标题、正文与按钮文案；时间冲突、重复任务删除、步骤删除范围和 AI 隐私确认的文案来源，按钮按数量并排或堆叠 |
| `app/src/main/java/com/easytodo/wang/data/TaskListPresentation.kt` | 列表展示 | `TaskChip` | 今天/近 7 天分组、今天“逾期”分组、阻塞过滤、状态芯片类型与紧凑标签纯函数 |
| `app/src/main/java/com/easytodo/wang/data/TaskRelations.kt` | 关系判断 | `TaskRelations` | 步骤进度、阻塞和前置关系 |
| `app/src/main/java/com/easytodo/wang/data/time/NaturalTimeParser.kt` | 中文时间解析 | `NaturalTimeStatus` | 日期、时刻、提醒和重复词规则，识别片段在原始输入中的位置 |
| `app/src/main/java/com/easytodo/wang/data/TodoTask.kt` | 任务字段 | `ReminderMode` | 提醒规则与重复规则持久化模型 |
| `app/src/main/java/com/easytodo/wang/ui/theme/PaperVisuals.kt` | 纸面外观 | `deskBackground` | 紧凑页眉、活页纸和控件配色 |

## 4. 数据流 / 关键流程

1. Repository 从本地 JSON 加载任务，ViewModel 按当前纸张和搜索词计算列表；顶栏搜索另行使用完整任务集合生成跨纸张结果。
2. 用户点击任务，页面宿主按关系决定打开时间线或编辑纸；时间线节点再进入编辑纸。
3. 编辑字段变化时草稿上提到舞台；关闭入口统一保存可保存草稿。修改时间且存在依赖冲突时先显示警告，确认后才调用 ViewModel 和 Repository。
4. 新增标题变化时，解析器返回清理后的标题、时间、提醒和重复；用户也可手动覆盖时间、提醒和重复。
5. 保存经 ViewModel 调用 Repository，持久化成功后再发布任务列表。
6. 重复任务完成时，Repository 计算下一实例并保持任务活动，同时另存一条本次完成的记录；日期视图重新展开实例，已完成分组显示这条记录。
7. 关闭编辑纸后回到原中央纸；若编辑纸来自当日纸，则回到当日纸。

## 5. 对外接口

- HTTP：无。
- 事件：无。
- 定时任务：无。
- 页面入口：`MainActivity` 是唯一 Launcher Activity。

## 6. 配置与依赖

- 环境变量：空 —— 当前版本不读取环境变量。
- 第三方：空 —— 任务编辑不直接访问网络服务。
- 数据表：空 —— 通过 `TaskRepository` 使用本地 JSON 文件。

## 7. 已知限制与注意事项

- 日期时间只使用系统时区，没有跨时区展示。
- 提醒已接入应用内通知中心、Android 系统通知和后台调度；系统权限被拒绝时相关能力降级。
- 顶栏任务搜索只匹配标题，不匹配备注；设置搜索使用独立的手工词表。
- 自动保存依赖编辑纸持续上提草稿；编辑纸未进入组合或草稿尚未上提时不会保存。
- 自动保存还依赖关闭回调读到当前草稿。手势回调长期存活，草稿状态与关闭判断所用的参数必须保持状态对象身份不变；新增关闭入口时按值捕获参数会让该入口静默跳过保存。
- 重复任务采用滚动实例模型，编辑未来虚拟实例会修改原任务截止时间；删除范围只影响当前任务记录，不保留每次删除的历史。
- 步骤删除范围弹窗只覆盖同父级后续子步骤和前置链后置任务；父任务的直接子步骤仍随父任务一起删除。
- 列表没有滑动删除、拖拽排序和批量操作。
- 任务行空间不足时只缩写提醒和重复芯片中的部分标签，每月保持“每月”；缩写后仍放不下时芯片区横向滚动。
- 一层步骤和前置依赖已实现，复杂任务树与独立依赖管理页尚未提供。
- 步骤族画布只展示当前步骤族，不写入全局布局；选择器仍列出全部未放置任务，放置族外任务会扩大家族。

## 8. 业务规则

- [INV-028](../../invariants.md) —— 未完成重复任务的三种删除范围由编辑纸选择，Repository 不记录选择。
- [INV-030](../../invariants.md) —— 存在后续步骤或后置任务时，删除前必须先选删除范围。
- [INV-039](../../invariants.md) —— 输入法弹出时只缩短编辑纸高度，舞台和木纹背景保持原位。

## 9. 设计理由

- [编辑纸选项弹窗复用纸面样式](decisions/编辑纸选项弹窗复用纸面样式.md) —— 提醒与重复选择复用同一纸面选项弹窗，不另造弹窗样式。
- [任务芯片按标题宽度切换紧凑标签](decisions/任务芯片按标题宽度切换紧凑标签.md) —— 标题空间不足时才缩写芯片，判断依据是完整芯片挤占后的标题可用宽度。

## 10. 已知坑点

- [编辑草稿未上提导致关闭时丢失](pitfalls/编辑草稿未上提导致关闭时丢失.md) —— 所有关闭入口必须读上提的草稿并走统一保存函数。
- [输入法弹出挤压整页](../纸堆舞台与窄屏排列/pitfalls/输入法弹出挤压整页.md) —— 输入法让位必须只作用于编辑纸，不能给页面外层加 imePadding。
