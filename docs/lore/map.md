# 模块拓扑与隐性依赖

> 只记「改了 A 会牵连谁」的认知型依赖。技术栈、目录职责、分层图不写在这里，见 atlas `architecture.md`。

## 任务数据模块  `app/src/main/java/com/easytodo/wang/data/`

- 职责：保存任务状态，提供新增、编辑、完成、删除、恢复和查询能力。
- 对外暴露：`TaskRepository.tasks` 与挂起操作函数。
- 关键依赖：界面 → `TaskRepository` → `TaskStorage`；`TaskQueries` 依赖 `TodoTask` 的完成与删除时间戳。
- 代码索引：见 [atlas/features/本地任务管理.md](../../atlas/features/本地任务管理.md)
- 易错点：修改 `TodoTask` 字段时必须同时检查 JSON 兼容性和查询排序；只改界面状态不经过 Repository 会绕过持久化。
