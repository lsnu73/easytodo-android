# 中文时间解析

- 最后校验：2026-12-13
- 状态：开发中

## 1. 业务需求

添加待办时，用户可以直接输入“明天下午3点开会”“周五”“12月20日”等中文时间词。解析器清理标题中的时间词，返回截止时间、提醒和重复提示，减少手动选择日期时间的操作。解析结果同时给出每个识别词在原始输入中的位置，编辑纸据此在标题输入框内就地高亮。

## 2. 入口与调用链

- 入口：`TaskEditorScreen`（`app/src/main/java/com/easytodo/wang/ui/TaskEditorScreen.kt:TaskEditorScreen`）的新增标题输入框。
- 画布新建入口：画布「新建待办」经 `TaskScreens.onCanvasAddTask`（`app/src/main/java/com/easytodo/wang/ui/TaskScreens.kt:reminder`）调用 `QuickTaskParser.parse`（`app/src/main/java/com/easytodo/wang/data/time/QuickTaskParser.kt:parse`），把输入里的中文时间词解析成截止时间、提醒和重复规则后再 `addTask`，因此画布直接输入“明天3点”也会带时间，与编辑纸使用同一套规则。
- 解析：每次标题变化调用 `NaturalTimeParser.parse`（`app/src/main/java/com/easytodo/wang/data/time/NaturalTimeParser.kt:parse`），默认日期时间使用当前时分。
- 识别片段：解析器用 `origins` 记录剩余文本每个字符在原始输入中的下标，每次移除匹配词时向 `segments` 追加一条 `ParsedSegment`（`app/src/main/java/com/easytodo/wang/data/time/NaturalTimeParser.kt:ParsedSegment`，范围为原始输入的左闭右开下标）；`app/src/main/java/com/easytodo/wang/data/time/NaturalTimeParser.kt:splitParsedText` 再把原文切成“普通文本 / 片段”序列，供界面着色。
- 规则：`TimeRules` 按重复词、提醒词、相对日、星期、节日、绝对日期、时刻的顺序匹配。
- 结果：`NaturalTimeResult` 返回 `time`、`matchedText`、`status`、`cleanedText`、`reminder`、`recurrence`、`hasExplicitTime` 和 `segments`。
- 标题清理：保存时使用 `cleanedText`；若清理后为空，解析器回退为原始输入。
- 时间填充：解析到时间时填充截止时间；用户手动选择或清除时间后，以手动选择为准。
- 提醒与重复：解析到提醒/重复词时自动填入详情页对应格子；用户手动选择后以手动值为准。
- 提示：编辑纸在标题输入框内按片段类型高亮（时间蓝、提醒黄铜、重复绿），不再显示“已识别”和“任务标题”两行；“提醒”“重复”格仍回显当前规则。
- 过去时间：返回 `PastTime` 时保存按钮禁用，用户确认“设为下周同时刻”后才可保存。
- 失败路径：无法识别的输入保留原文和原截止时间；无效日期或时刻返回 `NotRecognized` 和错误原因。
- AI 降级：AI 配置缺失、请求失败或返回内容不合格时，`AiTaskGenerator` 使用同一解析器创建单条任务，并保留输入细节、提醒和重复规则。

## 3. 涉及文件

| 文件 | 角色 | 关键符号 | 依赖与备注 |
|---|---|---|
| `app/src/main/java/com/easytodo/wang/data/time/NaturalTimeParser.kt` | 解析器与规则表 | `NaturalTimeStatus` | 日期、时刻、提醒、重复、标题清理和识别片段下标 |
| `app/src/main/java/com/easytodo/wang/data/time/QuickTaskParser.kt` | 画布新建解析封装 | `QuickTaskInput` | 包装 `NaturalTimeParser`，输出标题、截止时间、提醒和重复规则 |
| `app/src/main/java/com/easytodo/wang/ui/TaskEditorScreen.kt` | 输入与保存 | `TaskEditorDraft` | 实时解析、标题就地高亮、过去时间确认和手动覆盖 |
| `app/src/main/java/com/easytodo/wang/data/TodoTask.kt` | 任务模型 | `ReminderMode` | 保存标题、备注、截止时间、提醒规则和重复规则 |

## 4. 数据流 / 关键流程

1. 用户输入标题，解析器生成 `NaturalTimeResult`，其中 `segments` 指向原始输入中的识别词。
2. 编辑纸在输入框内高亮识别片段，并更新截止时间、提醒和重复规则。
3. 用户可继续修改标题，也可用日期、时间、提醒或重复选择器覆盖解析结果。
4. 保存时优先使用未覆盖的解析结果，再调用 `TaskViewModel.addTask`。
5. Repository 持久化标题、备注、截止时间、提醒规则和重复规则。

## 5. 对外接口

- HTTP：无。
- 事件：无。
- 定时任务：无。
- 内部接口：`NaturalTimeParser.parse(input, now, dateOnlyTime)`、`splitParsedText(text, segments)` 与 `QuickTaskParser.parse(raw, now, dateOnlyTime)` 均为纯函数，不访问文件或网络。

## 6. 配置与依赖

- 环境变量：空。
- 第三方：空。
- 数据表：空。

## 7. 已知限制与注意事项

- 解析出的提醒规则写入任务并进入应用内通知中心；到达提醒时间的“任务提醒”会按 `usesSystemPopup` 走 Android 系统弹窗，其余通知类型仍只在应用内提示。
- 重复规则已参与完成任务推进和日期视图展开；当前采用滚动实例模型。
- 农历节日只内置 2026—2028 年对照数据。
- “早上”“上午”“晚上”单独出现时不识别；裸时刻取今天起下一个到来时间。
- 只解析到日期时，编辑纸使用当前时分，不要求用户再次选择时间。
- 不支持“下个月”“有空的时候”等表达。
- 每类词只解析第一次匹配：同一输入里再次出现的时间、提醒或重复词不会高亮，仍保留在清理后的标题中。

## 8. 业务规则

> 空 —— 本功能暂无专属硬约束。

## 9. 设计理由

- [编辑标题就地高亮识别片段](decisions/编辑标题就地高亮识别片段.md) —— 标题识别词就地高亮，片段保留原始输入下标。

## 10. 已知坑点

> 空 —— 本功能暂无专属坑点记录。
