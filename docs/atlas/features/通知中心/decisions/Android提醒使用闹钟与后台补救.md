# Android提醒使用闹钟与后台补救

- 状态：已采纳
- 关联约束：INV-011、INV-012

## 背景

应用需要在锁屏和后台尽量接近任务提醒时间发出系统通知，同时还要处理任务修改、重复实例、系统时间变化和应用重启。Android 对精确闹钟、后台执行和通知权限都有单独限制，单一前台轮询无法覆盖这些场景。

## 候选方案

| 方案 | 优点 | 缺点 |
|---|---|---|
| A（最终采用）：AlarmManager 触发，WorkManager 每 15 分钟补救 | 提醒时点更接近用户设置，任务变化和系统重启后可重排 | 需要处理精确权限降级、旧广播和重复投递 |
| B：只使用前台每分钟轮询 | 实现简单，状态集中 | 应用退到后台或被系统杀死后无法提醒 |
| C：只使用 WorkManager 周期任务 | 支持后台补救 | 周期间隔受系统限制，无法保证提醒时点 |

## 结论与理由

采用方案 A。AlarmManager 负责按任务提醒时间触发，WorkManager 负责每 15 分钟重新扫描和重排，两者共用同一通知仓库和投递器。没有精确闹钟权限时明确降级为近似闹钟，不承诺准时。

系统通知动作携带预期截止时间和预期提醒时间，Repository 条件更新避免旧通知重复操作。清空通知使用七日 dismissal 记录，系统投递使用三态状态，避免清空后复活或旧记录补投。

当 Android 系统提供更可靠且无需精确权限的后台提醒 API，或产品决定放弃准时提醒时，应重新评估本决策。不能以“后台任务更简单”为由移除条件更新和 dismissal 保护。

## 修订缘由

空 —— 未修订。

## 相关功能代码

- 功能文档：[../README.md](../README.md)
- 相关功能：[../../设置资料卷/README.md](../../设置资料卷/README.md)
- 核心文件：`app/src/main/java/com/easytodo/wang/notifications/ReminderScheduler.kt:ReminderScheduler`）、`app/src/main/java/com/easytodo/wang/notifications/ReminderWorker.kt:ReminderWorker`）
