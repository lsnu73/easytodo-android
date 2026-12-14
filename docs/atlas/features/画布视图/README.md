# 画布视图

- 最后校验：2026-12-09（@ `main`）
- 状态：开发中
- 关联功能：[分步任务与依赖](../分步任务与依赖/README.md)、[纸堆舞台与窄屏排列](../纸堆舞台与窄屏排列/README.md)
- 通用经验：[Compose画布手势分层与选择状态](../../playbook/Compose画布手势分层与选择状态.md)

## 1. 业务需求

用户在“画布”纸上放置任务卡片，拖动卡片、框选多张、缩放和平移视图，并用连线表示父子步骤或前置关系。画布使用白板外观，不使用活页纸横格；布局保存在本机，移除卡片只清理画布关系，不删除任务。

## 2. 入口与调用链

- 入口：点击七纸舞台中的“画布”纸 → `PaperPileStage`（`app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt:PaperPileStage`）→ `CanvasPaper`（`app/src/main/java/com/easytodo/wang/ui/CanvasPaper.kt:CanvasPaper`）。时间线切到画布时也调用同一组件，但传入 `scopeTaskIds` 且不提供布局仓库。
- 外观：舞台对画布使用 `CanvasPaperSurface`（`app/src/main/java/com/easytodo/wang/ui/CanvasPaper.kt:CanvasPaperSurface`），中央纸显示白板内容，非中央纸显示 `CanvasPreview`（`app/src/main/java/com/easytodo/wang/ui/CanvasPaper.kt:CanvasPreview`）。画布页头和预览封面使用大号“画”字，标题右侧显示卡片数量或说明。
- 加载与保存：`CanvasLayoutStore.load`（`app/src/main/java/com/easytodo/wang/data/CanvasLayoutStore.kt:load`）读取 canvas-layout.json；布局变化后延迟 300ms，由 `save` 串行写入临时文件并替换正式文件。步骤族画布传入 `layoutStore=null`，只在会话内保留布局。
- 放置：点击放置任务图标打开选择器，先列出未放置的已有任务；没有合适任务时再展开“新建待办”。选中任务后按 `TaskRelations.stepFamily` 摆放关联任务；家族计算使用完整任务列表，因此从步骤族画布放置时会一并带出父任务、同父步骤和前置链上的全部待办。`CanvasLayoutMath.placeNewCards` 根据视口、平移和缩放查找空位，空间不足时向下扩展，避免卡片重叠。
- 新建即连线：新建卡片先写入 `pendingTasks`，与仓库任务快照合并后参与渲染、校验和家族计算；Repository 发布新任务后再清理 pending 状态，因此用户无需刷新即可连接新卡片。清理条件按任务 ID 是否存在于最新列表判定、不排除已软删除任务，所以从卡片双击进入详情删除待办后，该卡片会随快照更新真正从画布消失，而不是只留下动画。
- 卡片信息：卡片底部副标题在有截止时间时显示 `M/d HH:mm · 状态`（无截止时间时只显示状态）；状态沿用“✓ 已完成 / ↳ 等 N 项 / 可执行 · 解锁 N 项”，配色随可执行、被阻塞、完成状态变化。
- 卡片尺寸：基础大小为 118.5×58.5dp，随画布缩放比例整体变化（`app/src/main/java/com/easytodo/wang/ui/CanvasPaper.kt:CanvasPaper`）。
- 单击与双击：卡片使用 `combinedClickable`，单击只选中卡片，双击才打开任务详情（`app/src/main/java/com/easytodo/wang/ui/CanvasPaper.kt:CanvasPaper`）。
- 拖动：卡片使用 `detectDragGestures`，拖动开始时记录整组卡片的起点、缩放和边界，后续位移按起点加累计位移计算；单卡拖动时只移动该卡，多选状态拖动任一选中卡时整组移动（`app/src/main/java/com/easytodo/wang/ui/CanvasPaper.kt:CanvasPaper`）。
- 空白选择：`CanvasBoard`（`app/src/main/java/com/easytodo/wang/ui/CanvasPaper.kt:CanvasBoard`）在空白短按时清空选择并消费事件，空白长按选中全部卡片，空白拖动时框选相交卡片。框选矩形使用归一化坐标，支持从任意角向任意方向拖动；长按进入框选后不再切换到画布自身的左滑返回。
- 缩放与平移：双指距离映射到 0.5—2.5 倍缩放，并以双指中心为缩放锚点；缩放手势从空白区域开始。
- 右滑返回：时间线画布模式停用纸堆外层的窄屏右滑返回，避免卡片拖动和框选被外层手势消费；画布内部的左滑返回仅在未进入长按框选时生效。
- 连线：从卡片连接点拖到另一张卡片 → `requestConnection`（`app/src/main/java/com/easytodo/wang/ui/CanvasPaper.kt:requestConnection`）→ `TaskRelations.validatePrerequisites`。校验失败通过 Snackbar 提示；只有前置任务截止时间晚于当前任务时才弹出共用确认弹窗 `PaperConfirmDialog`（标题「时间顺序冲突」，正文只列冲突条目，按钮「强制连线」为金色、「取消」），否则调用 `TaskViewModel.addPrerequisite` 追加一条前置，不覆盖已有前置。
- 父子边：任务已有 `parentId` 时自动绘制父子边；前置边来自 `prerequisiteIds`。
- 断开：点击连线调用 `onDisconnect`，父子边走 `setParent(null)`，前置边走 `removePrerequisite` 只删除该条边。连接点热区为 30dp，只有短按连线才断开，拖线不会误删。步骤族画布在会话开始时冻结任务范围（`TaskTimelineScreen.scopeTaskIds`，`app/src/main/java/com/easytodo/wang/ui/TaskTimelineScreen.kt:scopeTaskIds`），断线后已显示的任务节点继续保留，不会因关系变化被移出画布；隐藏节点需要用户使用工具栏移除卡片。
- 移除：单击或多选后，右下角工具组显示移除图标；点击只移除卡片并清理相关关系，任务保留在列表中。
- 重置与展开：放置任务、重置布局、移除选中和展开/收起都是右下角的白色圆形图标按钮。“重置布局”调用 `CanvasLayoutMath.reset`，按视口宽度选择列数并自动缩放，清空平移；展开按钮显示四个朝外箭头，展开后显示四个朝内箭头，点击收起。
- 空白点击：画布空白短按只清空选择，事件由画布消费，不向上触发纸张级联关闭；时间线切换到画布后，点击画布空白不会返回待办列表。
- 失败路径：布局文件损坏时回到默认布局；关系校验失败通过 Snackbar 或确认框反馈。

## 3. 涉及文件

| 文件 | 角色 | 关键符号 | 依赖与备注 |
|---|---|---|
| `app/src/main/java/com/easytodo/wang/ui/CanvasPaper.kt` | 画布界面与手势 | `CanvasEdge` | 白板外壳、放置、选择、拖动、框选、缩放、连线、展开和布局保存 |
| `app/src/main/java/com/easytodo/wang/data/CanvasLayoutStore.kt` | 布局模型与持久化 | `CanvasPoint` | 卡片坐标、缩放、平移和 JSON 原子写入 |
| `app/src/main/java/com/easytodo/wang/data/CanvasLayoutMath.kt` | 布局计算 | `CanvasLayoutMath` | 响应式重置、自动缩放、空位查找和不重叠放置 |
| `app/src/main/java/com/easytodo/wang/data/TaskRelations.kt` | 关系校验 | `TaskRelations` | 步骤族、循环校验、时间冲突 |
| `app/src/main/java/com/easytodo/wang/ui/TaskScreens.kt` | 关系写回 | `PendingTimeEdit` | 前置增量追加/删除、父子、断开和移除关系 |
| `app/src/main/java/com/easytodo/wang/ui/PaperConfirmDialog.kt` | 连线时间冲突确认弹窗 | `DialogTextTone` | 共用确认弹窗；标题、正文和按钮文案由 `ConfirmDialogCopy` 提供 |
| `app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt` | 舞台集成 | `SearchResultRow` | 画布白板纸、预览封面、卡片数量和右滑返回 |
| `app/src/main/java/com/easytodo/wang/EasyTodoApplication.kt` | 应用装配 | `EasyTodoApplication` | 提供 `CanvasLayoutStore` 单例 |

## 4. 数据流 / 关键流程

1. 进入画布后读取布局，并按当前未删除任务过滤已不存在的卡片。
2. 用户放置、拖动或改变视图时更新内存布局，300ms 后写盘。
3. 建立连线时先做关系校验，再通过 ViewModel 调用 Repository 增量追加前置；新建任务先进入 pending 状态，发布后清理。
4. 移除卡片时同步清理任务中的父子、前置字段，避免留下指向不存在卡片的依赖。
5. 展开画布只改变展示容器，不重建任务关系。

## 5. 对外接口

- HTTP：无。
- 事件：无。
- 定时任务：无。
- 页面入口：七纸舞台中的“画布”纸。

## 6. 配置与依赖

- 环境变量：空。
- 第三方：空 —— 画布不直接访问网络。
- 数据表：空 —— 布局保存在应用私有目录的 JSON 文件中。
- 系统权限：无。

## 7. 已知限制与注意事项

- 全局画布不提供电脑端的节点详情纸和复杂时间线；步骤族画布只在时间线内展示当前族。
- 步骤族画布不持久化布局；选择器仍列出全部未放置任务，放置族外任务会扩大家族。
- 步骤族画布的任务范围在会话内冻结；关闭并重新打开时间线后按当前关系重新计算，已断开的后置任务不再属于该族。
- 布局保存失败目前没有独立的界面错误提示。
- 双指缩放从空白区域开始；从卡片上开始的双指手势未单独处理。
- 拖动边界在拖动开始时计算，拖动过程中旋转、尺寸或平移变化不会重新计算边界。
- 时间线画布模式不提供外层右滑返回；关闭画布使用标题栏“关闭”按钮或系统返回。
- 未在设备上验证多指缩放、框选和大量卡片同时显示的效果。

## 8. 业务规则

- [INV-010](../../invariants.md) —— 单击只选择、双击开详情，删除只在工具栏，展开收起用右下角图标。
- [INV-029](../../invariants.md) —— 画布模式停用纸堆外层右滑，框选矩形归一化，拖动按起点累计。
- [INV-031](../../invariants.md) —— 断开连线只删关系，会话内任务范围只增不减。

## 9. 设计理由

- [手机端画布交互与白板外观](decisions/手机端画布交互与白板外观.md) —— 画布按白板外观复刻，交互分层由卡片与空白分别处理。
- [步骤族画布会话内冻结任务范围](decisions/步骤族画布会话内冻结任务范围.md) —— 步骤族画布在会话开始时冻结任务集合，断线不移除节点。

## 10. 已知坑点

- [父子手势消费导致画布拖拽与多选失效](pitfalls/父子手势消费导致画布拖拽与多选失效.md) —— 父容器消费手势会让卡片拖拽与框选同时失效。
- [新建画布任务使用旧快照导致立即连线失败](pitfalls/新建画布任务使用旧快照导致立即连线失败.md) —— 新建任务先并入 pending 集合，仓库发布后按 ID 清理。
- [纸堆右滑返回打断画布拖拽](pitfalls/纸堆右滑返回打断画布拖拽.md) —— 画布模式下外层右滑必须停用，否则拖拽中途被取消。
