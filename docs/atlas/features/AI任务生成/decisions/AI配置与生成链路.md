# AI 配置与生成链路

- 状态：已采纳
- 关联约束：INV-008、INV-009

## 背景

手机端需要复刻电脑端的 AI 任务拆解，同时满足本地待办应用的存储和隐私边界。功能涉及厂商配置、API Key、模型列表、参数合并、结构化结果和失败降级，不能只做页面开关。

## 候选方案

| 方案 | 优点 | 缺点 |
|---|---|---|
| A（最终采用） | 配置保存在 providers.json，Key 使用 Android Keystore 加密；OkHttp 直连 OpenAI 兼容端点；成功和失败都通过 TaskRepository 写入 | 需要维护请求合并、结果校验和本地降级 |
| B | API Key 明文保存在配置文件中 | 实现简单，但配置文件泄露时会泄露密钥 |
| C | 只调用固定厂商和固定模型 | 接入成本低 | 无法复刻桌面端多厂商和模型配置 |

## 结论与理由

采用 A。Keystore 密钥不可导出，配置文件只保存 AES-GCM 密文，符合安卓本地凭据管理方式；明文旧配置加载时自动迁移。请求层固定 `model`、`messages`、`stream`、`response_format` 等传输字段，再合并厂商、模型和思考档位，避免用户参数破坏请求结构。生成结果只保留一层步骤，因为当前任务模型和界面只支持一层父子关系。配置缺失、网络失败或内容不合格时使用本地中文时间规则创建任务，不能让 AI 阻断原有保存流程。

未来如果需要多层步骤树、备用模型自动切换或跨厂商故障转移，应重新评估任务模型、生成结果 schema 和请求编排。若 Android Keystore 的备份/恢复行为无法满足跨设备迁移，需要增加独立的密钥恢复方案，不能改成明文存储。

## 修订缘由

空 —— 未修订。

## 相关功能代码

- 功能文档：[../README.md](../README.md)
- 核心文件：`app/src/main/java/com/easytodo/wang/data/ai/AiConfigRepository.kt:AiConfigRepository`、`app/src/main/java/com/easytodo/wang/data/ai/AiTaskGenerator.kt:generate`
