# 模块拓扑与隐性依赖

> 只记「改了 A 会牵连谁」的认知型依赖。技术栈、目录职责、分层图不写在这里，见 atlas `architecture.md`。

## 任务数据模块  `app/src/main/java/com/easytodo/wang/data/`

- 职责：保存任务状态，提供新增、编辑、完成、删除、恢复和查询能力。
- 对外暴露：`TaskRepository.tasks` 与挂起操作函数。
- 关键依赖：界面 → `TaskRepository` → `TaskStorage`；`TaskQueries` 依赖 `TodoTask` 的完成与删除时间戳。
- 代码索引：见 [atlas/features/本地任务管理.md](../../atlas/features/本地任务管理.md)
- 易错点：修改 `TodoTask` 字段时必须同时检查 JSON 兼容性和查询排序；只改界面状态不经过 Repository 会绕过持久化。

## 任务界面模块  `app/src/main/java/com/easytodo/wang/ui/`

- 职责：展示七纸舞台、任务列表、搜索、回收站和全屏编辑表单。
- 对外暴露：`EasyTodoApp`、`PaperPileScreen` 与 `TaskEditorScreen`。
- 关键依赖：Compose 页面 → `TaskViewModel` → `TaskRepository`；`PaperView` 顺序同时影响预览纸、筛选映射和数量统计。
- 代码索引：见 [atlas/features/纸堆舞台与窄屏排列.md](../../atlas/features/纸堆舞台与窄屏排列.md)
- 决策依据：见 [decisions/2026-11-29-手机端采用单列列表与全屏编辑.md](decisions/2026-11-29-手机端采用单列列表与全屏编辑.md)
- 易错点：新增纸张时必须同步修改 `PaperView`、ViewModel 数量统计和舞台预览；编辑页必须通过 ViewModel 保存，不能直接访问存储。
- 视觉依赖：`TaskScreens` 与 `TaskEditorScreen` 共用 `PaperVisuals`；修改横格间距时必须同步检查任务行高，修改色板时必须同时检查木桌和纸面控件的对比度。
