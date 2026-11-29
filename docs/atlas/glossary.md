# 术语表

- 最后校验：2026-11-29

| 标准术语 | 用户说法（别名） | 代码锚点 | 一句话含义 | 易混淆项 |
|---|---|---|---|---|
| 任务 | 「待办」「代办」「那条事项」 | `app/src/main/java/com/easytodo/wang/data/TodoTask.kt:6` 的 `TodoTask` | 本地保存的一条待办记录 | 分步任务尚未实现 |
| 回收站 | 「已删除」「删掉的任务」 | `app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:85` 的 `deleteTask` | 保存软删除任务、可恢复的视图 | 清空回收站会永久移除 |
| 未定时任务 | 「没设时间的任务」 | `app/src/main/java/com/easytodo/wang/data/TaskQueries.kt:7` 的 `UNSCHEDULED` | 没有截止时间的活动任务 | 已完成任务 |
| 活页纸 | 「纸张资料」「带横格的纸」 | `app/src/main/java/com/easytodo/wang/ui/theme/PaperVisuals.kt:95` 的 `paperBackground` | 带横格、装订线和打孔的任务纸面 | 木纹桌面 |
| 纸堆舞台 | 「纸堆」「七张纸」 | `app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt:203` 的 `PaperPileStage` | 七张纸按固定槽位排列的页面导航区域 | 底部导航栏 |
| 中央纸 | 「当前纸」「中间纸」 | `app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt:203` 的 `PaperPileStage` | 当前显示完整内容并位于舞台中央的纸 | 非中央纸 |
| 非中央纸 | 「预览纸」「侧纸」 | `app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt:393` 的 `PaperPreview` | 按槽位缩放、旋转并显示名称的完整纸面 | 中央纸 |
| 当日纸 | 「日历右边的纸」「显示当天任务的纸」 | `app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt:531` 的 `DayPaper` | 点击日历日期后抽出的任务列表纸 | 任务编辑纸 |
| 级联关闭 | 「点空白收回」「聚焦后收右侧」 | `app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt:707` 的 `onBlankPaperTap` | 点击某张纸空白处，收回它右侧的纸 | 单张纸的关闭按钮 |
| 中文时间解析 | 「日期词语解析」「自然语言时间」 | `app/src/main/java/com/easytodo/wang/data/time/NaturalTimeParser.kt:55` 的 `NaturalTimeParser` | 从标题中识别中文日期、时刻、提醒和重复词 | 手动日期时间选择 |
