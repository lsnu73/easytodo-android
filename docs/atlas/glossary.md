# 术语表

- 最后校验：2026-11-29

| 标准术语 | 用户说法（别名） | 代码锚点 | 一句话含义 | 易混淆项 |
|---|---|---|---|---|
| 任务 | 「待办」「代办」「那条事项」 | `app/src/main/java/com/easytodo/wang/data/TodoTask.kt:6` 的 `TodoTask` | 本地保存的一条待办记录 | 分步任务尚未实现 |
| 回收站 | 「已删除」「删掉的任务」 | `app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:85` 的 `deleteTask` | 保存软删除任务、可恢复的视图 | 清空回收站会永久移除 |
| 未定时任务 | 「没设时间的任务」 | `app/src/main/java/com/easytodo/wang/data/TaskQueries.kt:7` 的 `UNSCHEDULED` | 没有截止时间的活动任务 | 已完成任务 |
| 活页纸 | 「纸张资料」「带横格的纸」 | `app/src/main/java/com/easytodo/wang/ui/theme/PaperVisuals.kt:95` 的 `paperBackground` | 带横格、装订线和打孔的任务纸面 | 木纹桌面 |
| 纸堆舞台 | 「纸堆」「七张纸」 | `app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt:186` 的 `PaperPileStage` | 中央纸与预览纸组成的页面导航区域 | 底部导航栏 |
