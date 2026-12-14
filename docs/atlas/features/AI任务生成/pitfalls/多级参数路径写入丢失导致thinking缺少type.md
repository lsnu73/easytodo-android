# 多级参数路径写入丢失导致 thinking 缺少 type

- 影响范围：AI 任务生成；配置了 `thinking.type` 等含点号的参数路径或思考档位
- 复现条件：在 AI 设置中使用多级参数路径（如 `thinking.type`），或只配置 `thinking` 的子字段

## 表象

生成请求返回 HTTP 422：`Failed to deserialize the JSON body into the target type: thinking: missing field \`type\` at line 1 column 2975 (request_)`。设置中已经填写了 `thinking.type`，但请求体里的 `thinking` 是空对象。

## 根因

`AiRequestBodyComposer.applyAtPath` 先把父级键写成空对象的副本，再修改与请求体脱离的临时 Map。多级路径写入 `thinking.type` 时，`type` 被写进临时 Map，请求体中的 `thinking` 始终是空对象 `{}`。嵌套层级越深，丢失越明显。

## 已采用的修复

- 改为递归 `setAtPath`：先修改子对象，再把修改后的完整对象写回父级，任意层级都不会丢值。
- 用户只配置 `thinking` 子字段时，由 `completeThinkingShape` 补齐厂商要求的 `type=enabled`，不删除任何自定义参数。

## 复发防护

- 新增 INV-027：用户自定义参数必须原样发送，只允许补齐必填子字段，不允许删除。
- 组装测试 `nestedLadderPathKeepsAllFields` 断言 `thinking.type` 与 `thinking.budget_tokens` 同时出现在请求体；集成测试 `nestedThinkingTypeIsSentWithCustomParams` 断言实际请求包含 `"thinking":{"type":"enabled"}`。
- 修改参数合并逻辑后必须检查含点号路径、同名父级与多个子字段的组合，不能只测单层键。

## 修订缘由

空 —— 未修订。

## 相关功能代码

- 功能文档：[../README.md](../README.md)
- 触发位置：`app/src/main/java/com/easytodo/wang/data/ai/AiRequestBodyComposer.kt:applyAtPath`）、`app/src/main/java/com/easytodo/wang/data/ai/AiRequestBodyComposer.kt:setAtPath`）、`app/src/main/java/com/easytodo/wang/data/ai/AiRequestBodyComposer.kt:completeThinkingShape`）
