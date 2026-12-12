# AI 任务生成

- 最后校验：2026-12-13（@ `main`）
- 状态：开发中
- 关联 lore：[2026-11-29-AI配置与生成链路](../../lore/decisions/2026-11-29-AI配置与生成链路.md)、[2026-12-03-AI提示词与电脑端保持一致](../../lore/decisions/2026-12-03-AI提示词与电脑端保持一致.md)、[2026-12-06-AI顺序任务改用前置链并禁止汇总父任务](../../lore/decisions/2026-12-06-AI顺序任务改用前置链并禁止汇总父任务.md)、[2026-12-13-AI拆解默认准时提醒](../../lore/decisions/2026-12-13-AI拆解默认准时提醒.md)、[INV-008](../../lore/invariants.md#inv-008)、[INV-009](../../lore/invariants.md#inv-009)、[INV-027](../../lore/invariants.md#inv-027)、[INV-038](../../lore/invariants.md#inv-038)
- 关联坑点：[2026-12-03-多级参数路径写入丢失导致thinking缺少type](../../lore/pitfalls/2026-12-03-多级参数路径写入丢失导致thinking缺少type.md)
- 第三方契约：[OpenAI 兼容模型接口](../interfaces.md#openai-兼容模型接口)

## 1. 业务需求

用户在设置的“AI 任务生成”卷管理 OpenAI 兼容厂商、API Key、模型、自定义参数和思考档位，并在新建任务时点击“AI 拆解”。生成器把标题和细节发送到当前生效厂商，将返回内容转换为一条或多条任务及一层步骤；标题为空、自然语言全部写在细节里也可以发起拆解。系统提示词和结构化输出 Schema 以电脑端 PromptBuilder.cs 为基础，手机端增加 `prerequisiteIndexes`，并把顺序发生的多件独立事情输出为带前置关系的独立任务；禁止生成“任务总结”等只用于汇总其他任务的父任务。任务有截止时间且用户没有明确说明提醒方式时，提醒默认为“准时”；用户明确表示不需要提醒时才不提醒。配置缺失、网络失败或返回内容不合格时，使用本地中文时间规则创建任务，不阻断保存。

## 2. 入口与调用链

- 设置入口：顶部齿轮 → “AI 任务生成”卷 → `SettingsAiDocument`（`app/src/main/java/com/easytodo/wang/ui/SettingsAiDocument.kt:68`）。厂商返回的模型显示在“可获取模型”块，已添加的模型显示在“可用模型”块，两个列表都是无边框行；API Key 输入框固定单行，不随内容换行；高级设置不包含“全部模型高级设置”块。
- 设置提示：连接测试、获取模型等结果不再显示在纸张底部，由 `SettingsScreen` 的 `SettingsToast`（`app/src/main/java/com/easytodo/wang/ui/SettingsScreen.kt:469`）显示在屏幕下方，3 秒后自动消失；浮层不拦截点击。
- 厂商管理：添加按钮打开内置厂商菜单；厂商卡片默认折叠，展开后可修改名称、Base URL、鉴权方式、API Key，测试连接、获取模型、添加模型和打开高级设置。
- 配置保存：`AiSettingsViewModel`（`app/src/main/java/com/easytodo/wang/ui/AiSettingsViewModel.kt:34`）调用 `AiConfigRepository.saveProvider`；文本失焦保存，按钮操作立即保存。删除厂商、模型、参数和档位需要二次确认。
- 密钥保存：`AiConfigRepository`（`app/src/main/java/com/easytodo/wang/data/ai/AiConfigRepository.kt:80`）通过 `AndroidAiKeyCipher` 加密 API Key，只把密文写入 providers.json；明文旧配置加载时自动迁移。
- 模型编辑：点击模型“修改”后，`SettingsScreen` 从 AI 主纸右侧级联展开模型纸；模型 ID、显示名称、参数和思考档位在同一层编辑。点击 AI 主纸、返回按钮或系统返回键会播放收回动画。
- 生成入口：新建任务纸点击“AI 拆解” → 标题或细节任一有内容即可点击，生成期间按钮显示转圈和“AI 处理中…” → 首次使用弹出共用确认弹窗 `PaperConfirmDialog`（标题「AI 任务拆解」，按钮「同意并继续」为金色、「取消」，正文由 `ConfirmDialogCopy.aiPrivacyMessage` 生成）→ `TaskViewModel.generateWithAi`（`app/src/main/java/com/easytodo/wang/ui/TaskViewModel.kt:181`）→ `AiTaskGenerator.generate`（`app/src/main/java/com/easytodo/wang/data/ai/AiTaskGenerator.kt:41`）。标题为空时把细节当作待办输入，本地降级仍保留细节原文。
- 请求构造：`AiPromptBuilder`（`app/src/main/java/com/easytodo/wang/data/ai/AiRequestBodyComposer.kt:161`）使用东八区时间和包含 `reminder`、`recurrence`、`prerequisiteIndexes` 的结构化输出 Schema。系统提示词共 12 条：第 5 条要求未明确提醒方式时写 `on_time`（默认为准时），只有用户明确说不需要提醒时才写 `none`；第 10 条要求顺序发生的多件独立事情输出为独立任务并写入前序下标；第 11 条禁止生成“任务总结”“总任务”“汇总”“安排”等只用于汇总其他任务的父任务。`reminder` 的 Schema 枚举为 `on_time`、`before_5_minutes`、`before_1_hour`、`before_1_day`、`none`。`AiRequestBodyComposer` 按厂商参数、模型参数、思考档位合并请求，多级路径（如 `thinking.type`）逐层写入，并阻止覆盖 `model`、`messages`、`stream`、`response_format` 等传输字段。用户只配置 `thinking` 子字段时补齐必需的 `type`，不删除任何自定义参数。
- 网络请求：向 `{baseUrl}/chat/completions` 发送非流式 POST，整次调用超时 30 秒。HTTP 400/422 且错误文本明确指向 `response_format` 或 `json_schema` 时，依次降级为 `json_object` 和不带该字段；响应体只读取一次，失败时把厂商返回的错误摘要写入结果文案。
- 结果转换：解析 `choices[0].message.content` 或 `choices[0].text`，去掉 Markdown 代码围栏和 JSON 前后的说明文字，读取 `tasks[].title/details/dueAt/reminder/recurrence/steps/prerequisiteIndexes`；提醒枚举映射为 `ReminderRule`，字段缺失、取值未知或任务有截止时间但模型未给提醒时回落为“准时”，任务没有截止时间时回落为“不提醒”；重复规则映射到本地枚举，步骤只保留一层。`prerequisiteIndexes` 只接受小于当前任务下标且标题有效的前置项，去重后映射为草稿的 `prerequisiteClientIds`。
- 写入：`TaskRepository.addGeneratedTasks`（`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:412`）在一次串行写入中保存主任务和步骤，并把草稿中的前置客户端 ID 映射为任务 ID 写入 `prerequisiteIds`；持久化成功后才发布任务列表。
- 失败路径：未配置厂商、密钥不可用、模型缺失、URL 无效、HTTP 错误、响应结构错误或任务标题全部非法时，调用 `NaturalTimeParser` 创建一条本地任务，并保留细节、提醒和重复规则。

## 3. 涉及文件

| 文件 | 角色 | 备注 |
|---|---|---|
| `app/src/main/java/com/easytodo/wang/data/ai/AiModels.kt` | 配置模型 | 厂商、模型、参数、思考阶梯、内置厂商模板 |
| `app/src/main/java/com/easytodo/wang/data/ai/AiConfigRepository.kt` | 配置状态与持久化 | 明文迁移、厂商/模型选择、串行保存 |
| `app/src/main/java/com/easytodo/wang/data/ai/AiKeyCipher.kt` | 密钥加密 | Android Keystore AES-GCM |
| `app/src/main/java/com/easytodo/wang/data/ai/AiModelListClient.kt` | 模型列表与连接测试 | `/models` 请求、15 秒超时、鉴权与错误处理 |
| `app/src/main/java/com/easytodo/wang/data/ai/AiRequestBodyComposer.kt` | 请求合并与提示词 | 受保护字段、多级参数路径、thinking 结构补齐、东八区时间与结构化输出 Schema（含 `reminder`、`prerequisiteIndexes` 和禁止汇总父任务规则） |
| `app/src/main/java/com/easytodo/wang/data/ai/AiTaskGenerator.kt` | 生成编排 | 标题/细节任一输入、格式降级、错误摘要、reminder/recurrence 与前置下标解析、本地降级 |
| `app/src/main/java/com/easytodo/wang/data/AiTaskDraft.kt` | 生成任务草稿 | 用临时客户端 ID 关联一层步骤和前置任务 |
| `app/src/main/java/com/easytodo/wang/data/TaskRepository.kt` | 生成结果写入 | `addGeneratedTasks` 一次写入主任务、步骤和前置关系 |
| `app/src/main/java/com/easytodo/wang/ui/AiSettingsViewModel.kt` | 设置状态 | 配置编辑、连接测试、模型列表代次 |
| `app/src/main/java/com/easytodo/wang/ui/SettingsAiDocument.kt` | AI 设置界面 | 厂商卡片、可获取/可用模型两个无边框列表、单行 API Key、高级设置、模型级联纸 |
| `app/src/main/java/com/easytodo/wang/ui/SettingsScreen.kt` | 设置提示 | 屏幕下方 `SettingsToast`，不拦截点击 |
| `app/src/main/java/com/easytodo/wang/ui/TaskEditorScreen.kt` | 生成入口 | 隐私确认、处理中转圈、只填细节也可拆解 |
| `app/src/main/java/com/easytodo/wang/EasyTodoApplication.kt` | 应用装配 | 提供配置 Repository 和生成器单例 |

## 4. 数据流 / 关键流程

1. 设置页读取 providers.json，迁移明文 Key，并发布当前厂商、模型和档位；连接测试和模型列表结果显示为屏幕下方提示。
2. 用户点击“AI 拆解”，标题或细节任一有内容即可继续；生成器读取同一份生效配置，不另存模型选择。
3. 请求体由传输字段、厂商参数、模型参数和思考档位合成；多级参数路径逐层合并，`thinking` 子字段缺少 `type` 时补齐，用户参数不能覆盖传输字段。
4. 请求失败或内容不合格时，本地解析器根据系统时区创建单条任务；失败文案包含厂商返回的错误摘要。
5. AI 成功时，主任务、一层步骤和前置关系通过 Repository 一次写入；步骤不进入普通任务列表，前置关系决定列表阻塞、时间线分支和画布连线。
6. 返回结果通过 Snackbar 显示；失败结果提供“AI 设置”操作。

## 5. 对外接口

- HTTP：OpenAI 兼容 `GET {baseUrl}/models` 与 `POST {baseUrl}/chat/completions`，契约见 [interfaces.md](../interfaces.md#openai-兼容模型接口)。
- 事件：无。
- 定时任务：无。
- 页面入口：设置页“AI 任务生成”卷；新建任务纸“AI 拆解”。

## 6. 配置与依赖

- 环境变量：空 —— 端点、鉴权和模型来自用户配置。
- 第三方：OkHttp、用户配置的 OpenAI 兼容服务。
- 数据表：空 —— 使用应用私有目录中的 providers.json。
- 系统密钥：Android Keystore 别名 `easytodo_ai_api_key`。

## 7. 已知限制与注意事项

- 只支持一层步骤；前置关系只按模型返回的 `prerequisiteIndexes` 建立，不能为步骤推断时间、提醒或重复。
- `prerequisiteIndexes` 只能引用本次 `tasks` 数组中更靠前的任务；越界、指向自身、标题无效或前向引用会被忽略，模型必须按执行顺序输出任务。
- 手机端提示词在电脑端文本基础上增加了前置链、禁止汇总父任务和默认准时提醒规则，两端提示词不再完全一致；前两项电脑端尚未同步，提醒规则在电脑端的状态未在本仓库验证。
- 没有截止时间的任务保持不提醒，“准时”无法应用于无时间任务；用户明确说不需要提醒时保留 `none`。
- 模型返回未知提醒枚举时按“有截止时间则准时、无截止时间则不提醒”回落，不中断生成。
- 不提供备用模型自动切换，也不跨厂商重试。
- `/models` 是可选能力；端点不提供列表时仍可手工填写模型 ID。
- API Key 密文依赖本机 Keystore，恢复应用数据到其他设备后需要重新录入。
- 思考强度的“参数路径”决定请求结构；只配置 `thinking` 子字段时应用会补 `type=enabled`，不能覆盖厂商的其他必填子字段。
- 已用模拟 HTTP 响应覆盖请求、解析和降级；尚未用真实厂商端到端验证。

## 8. 变更记录（功能级）

- 2026-11-29 新增 AI 厂商配置、密钥加密、模型列表、请求合并、任务生成、本地降级和一层步骤写入。
- 2026-11-29 新厂商不再预置思考路径或档位；模型编辑改为档案纸级联，并补齐点击主纸、返回按钮和系统返回键的关闭动画。
- 2026-12-03 系统提示词和 Schema 与电脑端 PromptBuilder.cs 对齐并解析 `recurrence`；允许只填细节发起拆解，生成按钮增加等待动画；修复多级参数路径丢失子字段的问题，补齐 `thinking.type`；模型列表拆为“可获取模型/可用模型”且改为无边框，删除“全部模型高级设置”，API Key 固定单行；设置提示改为屏幕下方 Toast。
- 2026-12-06 手机端提示词增加 `prerequisiteIndexes` 和禁止汇总父任务规则：顺序发生的多件独立事情输出为独立任务并建立前置链，解析时把前置下标映射为任务 ID；更新结果写入与已知限制说明。
- 2026-12-09 首次使用的隐私确认改用共用确认弹窗 `PaperConfirmDialog`，标题「AI 任务拆解」，按钮「同意并继续/取消」。
- 2026-12-13 结构化输出新增 `reminder` 枚举并写入提示词：用户未明确提醒方式时默认“准时”，明确说不需要提醒时才写 `none`；解析结果映射为任务的提醒规则，无截止时间的任务保持不提醒。新增提示词与解析测试。
