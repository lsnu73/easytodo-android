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

- **INV-005** 七张纸必须保持相同尺寸并遵循桌面槽位；中央纸宽度为舞台宽度的 94%，切纸必须动画交换位置、旋转和缩放，不得用内容淡入淡出代替。中央纸页眉与正文必须保持竖向布局。
  - 违反代价：非中央纸变回短矩形，切纸动画与电脑端不一致，页眉和正文可能重叠。
  - 强制点：`app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt:750` 的 `paperPose`；`app/src/main/java/com/easytodo/wang/ui/PaperMotion.kt:6` 的动画曲线与时长；`PaperPileStage` 的七纸布局。
  - 代码索引：见 [atlas/features/纸堆舞台与窄屏排列.md](../../atlas/features/纸堆舞台与窄屏排列.md)

- **INV-006** 纸面级联关闭必须区分交互子控件：中央纸空白关闭全部右侧纸，当日纸空白关闭详情纸；任务行、日期格和按钮必须由自身处理点击，不能触发父纸关闭。
  - 违反代价：滚动容器吞掉空白点击导致无法收纸，或点击任务、日期时刚打开的纸被立即关闭。
  - 强制点：`app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt:707` 的 `onBlankPaperTap` 在 `PointerEventPass.Final` 检查抬手事件是否已被消费；`selectTask` 和 `selectDate` 处理任务与日期点击。
  - 代码索引：见 [atlas/features/纸堆舞台与窄屏排列.md](../../atlas/features/纸堆舞台与窄屏排列.md)
