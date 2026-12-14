# 分步任务与依赖

- 最后校验：2026-12-09（@ `main`）
- 状态：开发中

## 1. 业务需求

用户可以用父子关系组织一层步骤，也可以用前置任务表达先后顺序。列表隐藏尚未满足前置条件的任务；点击相关任务后，时间线与步骤族画布展示整族步骤、依赖关系、完成状态和可执行状态，节点可继续打开详情。前置关系支持逐条追加和删除，重复追加不会覆盖其他前置。非法关系在写入前被拒绝，依赖时间顺序冲突在保存前警告但允许用户确认后继续。

## 2. 入口与调用链

- 模型字段：`TodoTask`（`app/src/main/java/com/easytodo/wang/data/TodoTask.kt:TodoTask`）新增 `parentId`、`prerequisiteIds` 和 `kind`；旧任务默认是普通任务。
- 关系计算：`TaskRelations`（`app/src/main/java/com/easytodo/wang/data/TaskRelations.kt:TaskRelations`）提供阻塞判断、未完成前置计数、解锁计数、连通分量、步骤族、分层顺序和时间冲突校验。`app/src/main/java/com/easytodo/wang/data/TaskRelations.kt:TaskRelations.followingSteps` 返回同父级下排在当前任务之后的子步骤，以及沿前置链可达的全部后置任务；`app/src/main/java/com/easytodo/wang/data/TaskRelations.kt:TaskRelations.incompleteBlockers` 返回当前任务未完成的前置传递闭包与未完成父任务链。
- 打开路由：`EasyTodoApp.openTask`（`app/src/main/java/com/easytodo/wang/ui/TaskScreens.kt:openTask`）对存在直接父子或前置关系的任务打开 `TaskTimelineScreen`；普通任务仍直接打开编辑纸。
- 时间线：`TaskTimelineScreen`（`app/src/main/java/com/easytodo/wang/ui/TaskTimelineScreen.kt:TaskTimelineScreen`）使用 `TaskRelations.timelineFamily`（`app/src/main/java/com/easytodo/wang/data/TaskRelations.kt:timelineFamily`）获取整族任务；行序把父任务排在子步骤之前，前置任务排在依赖它的任务之前。`app/src/main/java/com/easytodo/wang/ui/TaskTimelineScreen.kt:TimelineRail` 按该行序登记父子边与前置边，因此边不会因父任务排在末尾而变成反向边；`RailLayout.layout` 分配最多 3 条轨道，以较少交叉和较少轨道为目标绘制分支。前驱已完成时边和可执行节点呈绿色，等待前置的节点使用虚线圆。轨道圆圈从左侧 60dp 起排，位于纸面竖向装饰线右侧。时间线纸使用 `TimelinePaperSurface` 素色纸面，不使用横格和打孔。
- 时间线完成确认：点击时间线节点圆圈时，若任务未完成且 `incompletePrerequisiteCount` 大于 0，先弹出确认弹窗（`PaperConfirmDialog`，`app/src/main/java/com/easytodo/wang/ui/PaperConfirmDialog.kt:PaperConfirmDialog`）。标题为「前置待办未完成」，正文由 `ConfirmDialogCopy.prerequisiteIncompleteMessage`（`app/src/main/java/com/easytodo/wang/ui/PaperConfirmDialog.kt:prerequisiteIncompleteMessage`）按「当前待办“任务名”仍有 N 个前置待办尚未完成，是否直接完成当前待办？」生成，任务名与数量加粗；N 取 `incompleteBlockers` 的数量。三个按钮自上而下为「完成该待办及其前置任务」（金色，完成 `incompleteBlockers` 返回的全部未完成前置与父任务后再完成当前任务）、「仍然完成该待办」（只完成当前任务）和「取消」。任务没有未完成阻塞项时保持立即切换完成状态。
- 时间线空白点击：时间线内容层用一个无操作的点击处理消费空白点击，不关闭时间线、编辑纸或当日纸；时间线画布模式下由画布空白处理消费点击，不做任何纸张关闭。时间线画布模式禁用外层窄屏右滑返回，避免拖动卡片或框选时被外层手势打断。
- 步骤族画布：`TaskTimelineScreen` 的画布模式复用 `CanvasPaper`（`app/src/main/java/com/easytodo/wang/ui/CanvasPaper.kt:CanvasPaper`），传入 `scopeTaskIds` 和 `layoutStore=null`。画布只展示当前步骤族，不写入全局布局，但支持放置、拖动、连线、断开和移除；页面宿主在时间线外层使用 `CanvasPaperSurface`，画布模式不旋转。
- 列表过滤：`TaskListPresentation.build`（`app/src/main/java/com/easytodo/wang/data/TaskListPresentation.kt:build`）先查询任务，再移除被前置关系阻塞的任务。
- 状态标签：`TaskListPresentation.chips` 为任务生成时间、提醒、重复、步骤序号、步骤进度和“有先后”标签。
- 详情步骤：`TaskEditorScreen`（`app/src/main/java/com/easytodo/wang/ui/TaskEditorScreen.kt:TaskEditorScreen`）在编辑已有任务时显示父任务的直接步骤，添加窗口不显示步骤列表；点击步骤行切换完成状态，每行右侧显示步骤截止时间（`M-d HH:mm`）或「设置时间」占位（`detail-step-time-${step.id}`），点击打开 `StepTimeDialog`（`app/src/main/java/com/easytodo/wang/ui/TaskEditorScreen.kt:StepTimeDialog`，日期加时间选择），确认后经 `onStepTimeChange` 调用 `viewModel.updateTask(step.id, step.title, step.note, dueAtMillis, step.reminder, step.recurrence)` 只改动该步骤的截止时间。
- 前置写入：`TaskRepository.setPrerequisites`（`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:setPrerequisites`）调用校验函数，拒绝自引用、重复、不存在、已删除和循环依赖。`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:addPrerequisite` 逐条追加并去重，重复追加是幂等操作；`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:removePrerequisite` 只删除指定一条前置。
- 父子写入：`setParent` 拒绝把任务设为自己的父任务，并检查父任务存在且不会形成父子循环。
- 画布连线：`CanvasPaper.requestConnection`（`app/src/main/java/com/easytodo/wang/ui/CanvasPaper.kt:requestConnection`）先校验前置关系；校验失败直接提示，只有前置任务截止时间晚于当前任务时才弹出共用确认弹窗（标题「时间顺序冲突」，正文只列冲突条目，按钮为「强制连线」（金色）与「取消」），否则调用 `TaskViewModel.addPrerequisite`。新建任务先进入画布 `pendingTasks`，与仓库任务合并后参与校验、家族计算和渲染，Repository 发布后再清理，因此无需刷新即可连线。时间相同不视为冲突。
- 修改时间：`TaskRelations.timeUpdateConflicts`（`app/src/main/java/com/easytodo/wang/data/TaskRelations.kt:timeUpdateConflicts`）仅在截止时间实际变化时检查直接前置与直接后置；`TaskScreens.saveTaskEdit` 在写入前弹出共用确认弹窗（标题「时间顺序冲突」，正文列出冲突条目并说明「前置任务应早于后置任务。取消不会保存这次时间修改。」，按钮为「仍要保存」（金色）与「取消修改」），取消不写入，确认后按软约束保存。
- 返回：`PaperPileStage.closeTopPaper` 按详情、时间线、当日纸顺序关闭；系统返回、纸张关闭按钮和右滑共用这一顺序。时间线内容空白点击不再触发关闭，时间线画布模式下外层右滑返回停用。
- 删除范围：从待办列表行或详情纸删除任务时，`TaskRelations.followingSteps` 非空则先弹出 `StepDeleteDialog`（`app/src/main/java/com/easytodo/wang/ui/TaskEditorScreen.kt:StepDeleteDialog`），该弹窗使用 `PaperConfirmDialog`，标题为「删除分步待办」，正文由 `ConfirmDialogCopy.stepDeleteMessage` 生成，三个按钮自上而下为「删除当前待办和后置待办」（金色）、「只删除当前待办」和「取消」。列表入口在 `PaperPileScreen.requestRowDelete`（`app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt:requestRowDelete`），详情入口在 `TaskEditorScreen` 的删除按钮。选择「只删除当前待办」继续原有重复任务删除范围判断；选择「删除当前待办和后置待办」调用 `TaskRepository.deleteTaskWithFollowingSteps`（`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:deleteTaskWithFollowingSteps`），一次写入软删除当前任务与后续步骤。
- 删除与恢复：`deleteTask` 级联软删除后代步骤；`restoreTask` 级联恢复后代步骤。
- 移除画布关系：从画布移除卡片时，`removeCanvasRelations` 清理该任务及指向它的父子、前置关系，不删除任务本身。

## 3. 涉及文件

| 文件 | 角色 | 关键符号 | 依赖与备注 |
|---|---|---|
| `app/src/main/java/com/easytodo/wang/data/TodoTask.kt` | 关系模型 | `ReminderMode` | 父任务 ID、前置 ID 列表、任务/步骤类型 |
| `app/src/main/java/com/easytodo/wang/data/TaskRelations.kt` | 关系纯函数 | `TaskRelations` | 阻塞、后续步骤、未完成阻塞项、步骤族、时间线行序、循环与时间冲突校验 |
| `app/src/main/java/com/easytodo/wang/data/TaskRepository.kt` | 关系持久化 | `TaskRepository` | 串行写入、前置增量追加/删除、父子循环检查、级联删除与恢复、删除当前及后续步骤 |
| `app/src/main/java/com/easytodo/wang/data/RailLayout.kt` | 时间线轨道布局 | `RailLayoutResult` | 正向边车道分配、交叉计数、最多 3 条轨道和超限降级 |
| `app/src/main/java/com/easytodo/wang/data/CanvasLayoutMath.kt` | 画布布局纯函数 | `CanvasLayoutMath` | 响应式重置列数、自动缩放、视口内空位查找和不重叠放置 |
| `app/src/main/java/com/easytodo/wang/data/TaskListPresentation.kt` | 列表展示 | `TaskChip` | 阻塞过滤、分组、状态标签 |
| `app/src/main/java/com/easytodo/wang/ui/TaskViewModel.kt` | 界面状态 | `TaskUiState` | 过滤阻塞任务，转发关系修改 |
| `app/src/main/java/com/easytodo/wang/ui/TaskEditorScreen.kt` | 步骤编辑 | `TaskEditorDraft` | 编辑已有任务时显示直接步骤、切换完成状态、`StepTimeDialog` 设置子任务截止时间、删除当前或当前及之后步骤 |
| `app/src/main/java/com/easytodo/wang/ui/PaperConfirmDialog.kt` | 确认弹窗 | `DialogTextTone` | 居中标题与正文、加粗片段、分段色调（正常/弱化/红色）、按钮按数量并排或堆叠；`ConfirmDialogCopy` 提供标题、按钮文案和正文模板 |
| `app/src/main/java/com/easytodo/wang/ui/TaskScreens.kt` | 页面路由与保存 | `PendingTimeEdit` | 时间线打开、节点详情、时间冲突确认、删除范围回调和逐级返回 |
| `app/src/main/java/com/easytodo/wang/ui/TaskTimelineScreen.kt` | 时间线与步骤族画布 | `TaskTimelineScreen` | 整族节点、RailLayout 图道、完成状态、画布切换和节点入口 |
| `app/src/main/java/com/easytodo/wang/ui/CanvasPaper.kt` | 关系可视化 | `CanvasEdge` | 父子边、前置边、连接确认和关系清理 |

## 4. 数据流 / 关键流程

1. Repository 发布完整任务列表，ViewModel 同时保留可见任务和全部任务。
2. 列表展示层移除前置任务未完成的任务，再生成分组和状态标签。
3. 用户建立父子或前置关系后，Repository 先校验，再串行写盘并发布新状态。
4. 画布连接沿用同一校验，时间冲突只增加确认步骤，不绕过循环检查；单条追加和删除不覆盖其他前置。
5. 修改任务时间时双向检查直接依赖；取消不写入，确认后按软约束保存。
6. 删除父任务时级联软删除步骤；恢复父任务时级联恢复步骤。

## 5. 对外接口

- HTTP：无。
- 事件：无。
- 定时任务：无。
- 进程内接口：`TaskRelations` 纯函数、`TaskRepository.setPrerequisites`、`setParent` 和 `removeCanvasRelations`。

## 6. 配置与依赖

- 环境变量：空 —— 本功能不读取环境变量。
- 第三方：空 —— 本功能不直接访问网络。
- 数据表：空 —— 关系字段保存在任务 JSON 中。

## 7. 已知限制与注意事项

- 只支持一层父子步骤，不提供多层任务树。
- 前置关系可以形成有向无环图，但界面只提供画布连线，没有独立的依赖列表页。
- 删除父任务会级联删除直接步骤；恢复时一起恢复。
- 删除范围弹窗覆盖同父级后续子步骤和沿前置链可达的后置任务；父任务的直接步骤仍按原规则随父任务级联删除，不单独列入“后续步骤”。
- 时间线完成确认只作用于时间线节点圆圈；列表行和通知中的完成操作不经过该确认。
- 步骤族画布只展示当前步骤族，不写入全局布局；选择器仍列出全部未放置任务，放置族外任务会扩大家族。
- `RailLayout` 最多分配 3 条轨道，超限时界面退回单轨但仍绘制边；反向边不参与车道布局。
- 时间线行序与画布初始布局使用的 `stepFamily` 顺序不同：时间线必须使用 `timelineFamily`，否则父任务会被排到子步骤之后，父子边变成反向边，图道退化为单条直线。
- 时间线空白点击不关闭纸张；关闭时间线使用标题栏右侧 × 或系统返回。时间线画布模式禁用外层右滑返回，关闭画布使用“关闭”按钮。
- 时间顺序是软约束；用户确认后仍可保存冲突时间。

## 8. 业务规则

- [INV-007](../../invariants.md) —— 写入父子与前置关系前拒绝自引用、缺失任务与循环依赖。
- [INV-030](../../invariants.md) —— 删除存在后续步骤或后置任务时必须先选删除范围。
- [INV-032](../../invariants.md) —— 完成存在未完成前置或父任务的任务前必须经用户确认。

## 9. 设计理由

- [依赖时间顺序采用软约束](decisions/依赖时间顺序采用软约束.md) —— 前置时间顺序只做警告不做拦截，允许用户强行保存。

## 10. 已知坑点

- [时间线父任务排到末尾导致分支退化](pitfalls/时间线父任务排到末尾导致分支退化.md) —— 时间线行序必须父任务优先，否则图道退化为单列。
