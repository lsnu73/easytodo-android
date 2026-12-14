# AI 提示词与电脑端保持一致

- 状态：已采纳
- 关联约束：INV-027
- 关联坑点：[多级参数路径写入丢失导致thinking缺少type](../pitfalls/多级参数路径写入丢失导致thinking缺少type.md)、[多级参数路径写入丢失导致thinking缺少type](../pitfalls/多级参数路径写入丢失导致thinking缺少type.md)

## 背景

手机端和电脑端共用同一类 OpenAI 兼容服务与厂商配置，但两端的系统提示词和结构化输出 Schema 曾经分别维护：手机端的字段说明更少、Schema 缺少 `recurrence`，用户在同一模型上得到的结果和电脑端不一致。电脑端已经通过固定的 电脑端 PromptBuilder 输出提示词与 Schema。

## 候选方案

| 方案 | 优点 | 缺点 |
|---|---|---|
| A（最终采用）：手机端系统提示词、字段说明和 Schema 以电脑端 PromptBuilder.cs 为准，保持同一份文本与字段 | 两端结果一致；用户切换设备不需要重新理解输出差异；字段变更只需对照一处 | 修改提示词时必须双端同步，存在跨仓库维护成本 |
| B：两端各自优化提示词 | 可针对手机端交互单独调整 | 同一模型输出不一致，问题难复现，Schema 容易继续分叉 |
| C：手机端只发送简单指令，由服务商默认行为决定 | 实现最少 | 无法稳定得到 `tasks/recurrence/steps` 结构，解析和降级都不可控 |

## 结论与理由

采用 A。提示词和 Schema 属于请求契约的一部分，不是界面文案；两端共用模型配置时，必须保证同一输入得到同结构输出。`recurrence` 字段、`details` 的“原文依据”要求和东八区时间规则都按电脑端文本实现，手机端只做日期本地化展示。

未来需要重新评估的条件：电脑端更换提示词或 Schema、引入多层步骤树、需要按平台使用不同模型能力，或服务商对结构化输出提出新的必填字段。届时先改电脑端 PromptBuilder.cs，再同步手机端并重新跑组装测试。


## 修订缘由

手机端增加 `prerequisiteIndexes` 与禁止汇总父任务规则，顺序发生的多件独立事情改为前置链。基础时间、`details` 和 `recurrence` 规则仍与电脑端一致，但两端提示词不再完全相同。详见 [2026-12-06-AI顺序任务改用前置链并禁止汇总父任务](AI顺序任务改用前置链并禁止汇总父任务.md)。

## 相关功能代码

- 功能文档：[../README.md](../README.md)
- 核心文件：`app/src/main/java/com/easytodo/wang/data/ai/AiRequestBodyComposer.kt:AiPromptBuilder`）；电脑端参考 easyTodo 仓库的 src/easyTodo.App/Ai/PromptBuilder.cs（不在本仓库）
