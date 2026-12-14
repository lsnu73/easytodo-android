# AI 顺序任务改用前置链并禁止汇总父任务

- 状态：已采纳
- 关联约束：INV-009
- 关联坑点：空 —— 未产生记录

## 背景

用户输入“到工商银行换手机号，换完之后去建设银行换，建设银行换完去邮政银行换，都换完之后去骑自行车”时，模型习惯生成一个“任务总结”父任务，把四件事作为步骤挂在下面。用户期望得到四条按先后顺序排列的独立待办，在列表和时间线里表现为一条前置链，而不是一个汇总父任务加步骤。原有结构化输出 Schema 只有 `steps`，没有表达“任务之间先后关系”的字段。

## 候选方案

| 方案 | 优点 | 缺点 |
|---|---|---|
| A（最终采用）：Schema 增加 `prerequisiteIndexes`，提示词要求顺序发生的独立事情输出为独立任务并指向前序下标；同时禁止生成“任务总结”等汇总父任务 | 输出与用户期望的链条一致；前置关系进入现有 `prerequisiteIds`，列表、时间线和画布直接复用 | 手机端提示词与电脑端 PromptBuilder.cs 出现分叉；模型必须按执行顺序输出任务 |
| B：只修改提示词，不增加 Schema 字段 | 改动小 | 模型仍可能生成汇总父任务；即使输出多条任务，也无法表达先后关系 |
| C：保留父任务加步骤 | 与旧解析逻辑一致 | 用户明确要求禁止汇总父任务；步骤不能表达链式依赖 |

## 结论与理由

采用 A。把“先后关系”放进结构化字段，解析器才能稳定建立前置边；只靠提示词无法保证模型不生成汇总任务。`prerequisiteIndexes` 只接受小于当前任务下标的前置项，越界、自引用和前向引用会被忽略，避免形成环。生成结果仍通过 `TaskRepository.addGeneratedTasks` 一次串行写入（INV-009）。

这是对 [2026-12-03-AI提示词与电脑端保持一致](AI提示词与电脑端保持一致.md) 的部分修订：基础时间、`details` 和 `recurrence` 规则继续与电脑端一致，但手机端额外增加了前置链和禁止汇总父任务规则。电脑端尚未同步该规则。

未来需要重新评估的条件：电脑端增加等价的前置链字段与提示词；模型对下标引用不稳定，需要改为结构化 ID；或引入多层步骤树后，需要重新定义步骤与前置边的边界。

## 修订缘由

空 —— 未修订。

## 相关功能代码

- 功能文档：[../README.md](../README.md)
- 核心文件：`app/src/main/java/com/easytodo/wang/data/ai/AiRequestBodyComposer.kt:AiPromptBuilder`）、`app/src/main/java/com/easytodo/wang/data/ai/AiTaskGenerator.kt:localFallback`（`parseTasks`）、`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:addGeneratedTasks`）
