# 不可违反的硬约束

> 一条约束写成一行带唯一编号的断言，必须附「违反代价」与「在哪里被强制」。

- **INV-001** 任务标题去除首尾空格后不可为空。
  - 违反代价：产生无法辨认的空白任务，列表和搜索结果失去意义。
  - 强制点：`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:33` 的 `addTask`；`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:53` 的 `updateTask`。
  - 代码索引：见 [atlas/features/本地任务管理.md](../../atlas/features/本地任务管理.md)

- **INV-002** 所有任务修改必须串行执行，并且持久化成功后才能更新对外状态。
  - 违反代价：并发写入可能互相覆盖，或出现界面显示成功但重启后数据丢失。
  - 强制点：`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:109` 的 `mutate`，先调用 `storage.write` 再更新 `mutableTasks`。
  - 代码索引：见 [atlas/features/本地任务管理.md](../../atlas/features/本地任务管理.md)

- **INV-003** 普通删除只能软删除；只有清空回收站可以永久移除任务。
  - 违反代价：误删无法恢复，违背电脑端回收站交互。
  - 强制点：`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:85` 的 `deleteTask`、`TaskRepository.kt:96` 的 `restoreTask`、`TaskRepository.kt:107` 的 `emptyTrash`。
  - 代码索引：见 [atlas/features/本地任务管理.md](../../atlas/features/本地任务管理.md)

- **INV-004** 本地通知只保留近 7 天，同一通知类型和来源键不得重复保存。
  - 违反代价：过期通知不断累积，重复扫描产生多条相同提醒，未读角标失真。
  - 强制点：`app/src/main/java/com/easytodo/wang/data/NotificationRepository.kt:39` 的来源键去重；`app/src/main/java/com/easytodo/wang/data/NotificationRepository.kt:85` 的 7 天清理。
  - 代码索引：见 [atlas/features/通知中心.md](../../atlas/features/通知中心.md)
