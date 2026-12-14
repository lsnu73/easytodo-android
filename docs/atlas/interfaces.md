# 对外接口契约与第三方对接

- 最后校验：2026-12-08

> 本文件只登记契约级信息；实现细节与调用链见 `features/`。
> 当前项目接入 apisbo 节假日 API、用户配置的 OpenAI 兼容模型端点、用户自有局域网同步主机和 GitHub Releases 发布查询。设置、通知和画布布局默认不上传；待办任务仅在启用局域网同步后上传到用户自己的 Windows 主机，AI 拆解只在用户主动触发时发送标题和细节，检查更新只读取公开的发布信息。

## 对外 API

空 —— 应用不提供供外部调用的 HTTP API。

## 消息队列

空 —— 当前项目不使用消息队列。

## 第三方服务对接

### apisbo 节假日 API

- 用途：获取指定年份的法定放假日和调休上班日，用于日历“假/班”角标、工作日/节假日重复规则。
- 文档地址：? 未提供可核实的官方文档地址；契约以现有请求/响应实现和电脑端同源逻辑为准。
- 认证与密钥管理：无需认证，不保存密钥或令牌。
- 路由 / 方法：`GET https://api.apisbo.com/holidays/year/{year}`。
- 关键请求字段：路径参数 `year`，取值范围 1—9999。
- 关键响应字段：`code` 必须为 0；`msg` 为说明；`data` 为数组，条目包含 `date`、`name`、`type`，其中 `type=holiday` 表示放假，`type=workday` 表示调休上班。
- 错误码约定：HTTP 非 2xx、`code` 非 0、响应为空、JSON 结构错误或返回空数据均视为失败。
- 超时 / 重试 / 限流约定：OkHttp 连接、读取、写入和整次调用超时均为 10 秒；自动加载失败后有 60 秒冷却；手动刷新不受冷却影响，但每天最多一次，成功或失败都消耗当天额度。服务端限流策略?，未做自动退避重试。
- 已知怪癖：坏日期、未知 `type` 和坏条目会被逐条丢弃；API 返回空数据时保留现有数据，不用空结果覆盖缓存。
- 降级方案：优先使用磁盘缓存；其次使用内置 2026/2027 数据；未知年份降级为周一至周五/周末判断且不显示角标。缓存损坏时忽略缓存内容，不崩溃。
- 对接的功能：[features/日历视图](features/日历视图/README.md)、[features/本地任务管理](features/本地任务管理/README.md)
- 修订缘由：2026-11-29 手机端首次接入，增加 API 客户端、缓存、自动加载、每日手动刷新额度和“假/班”角标。

### OpenAI 兼容模型接口

- 用途：测试连接、获取模型列表和生成结构化任务。
- 文档地址：? 未提供适用于所有厂商的统一官方文档；契约以仓内请求实现和电脑端同源逻辑为准，尚未用真实厂商端到端验证。
- 认证与密钥管理：支持 `Authorization: Bearer <key>`、自定义 `x-api-key` 请求头和无鉴权。API Key 使用 Android Keystore 中的 AES-GCM 密钥加密，providers.json 只保存密文；文档和日志不记录密钥值。
- 路由 / 方法：`GET {baseUrl}/models`；`POST {baseUrl}/chat/completions`。`baseUrl` 由用户配置，只接受 http/https。
- 模型列表关键字段：响应 `data` 为数组，条目 `id` 为模型 ID；重复 ID 去重后按名称排序。
- 生成关键请求字段：`model`、`messages`、`stream=false`、`response_format`；系统提示词和输出 Schema 以电脑端 PromptBuilder.cs 为基础，手机端额外增加 `prerequisiteIndexes` 和禁止汇总父任务规则。用户消息包含东八区当前时间和任务标题，可选任务细节。厂商参数、模型参数和思考档位在此基础上合并，多级路径逐层写入；`model`、`messages`、`stream`、`response_format` 等传输字段不可被用户参数覆盖，用户自定义参数不得删除。厂商要求 `thinking.type` 时，若用户只配置了 `thinking` 子字段，应用补齐 `type=enabled`。
- 生成关键响应字段：`choices[0].message.content`（兼容 `choices[0].text`）为 JSON 字符串，可包 Markdown 代码围栏或前后说明文字；内容包含 `tasks[].title/details/dueAt/recurrence/steps/prerequisiteIndexes`，`recurrence` 取 `none/daily/weekly/monthly/yearly/workdays/holidays`。`prerequisiteIndexes` 为前置任务在当前 `tasks` 数组中的下标，只接受小于当前任务下标且标题有效的项。
- 错误码约定：模型列表 404 表示端点不提供列表，可手工填写模型 ID；401/403 表示鉴权失败；其他非 2xx 显示 HTTP 错误，并附厂商错误摘要。生成 HTTP 400/422 且错误文本明确包含 `response_format` 或 `json_schema` 时，按 `json_schema → json_object → 移除 response_format` 降级。
- 超时 / 重试 / 限流约定：模型列表和连接测试整次调用 15 秒；任务生成 30 秒。只做上述格式降级，不自动重试其他网络错误，不跨厂商切换。服务端限流策略?，以厂商实际返回为准。
- 已知怪癖：部分端点不支持 JSON Schema 或 `/models`；思考参数和认证头因厂商而异。安卓明文流量策略可能拦截 http 端点。
- 降级方案：模型列表失败时保留手工模型编辑；生成配置缺失、网络失败或内容不合格时，使用本地中文时间规则创建单条任务。
- 对接的功能：[features/AI任务生成](features/AI任务生成/README.md)、[features/设置资料卷](features/设置资料卷/README.md)
- 修订缘由：2026-11-29 新增 OpenAI 兼容模型列表、连接测试和任务生成契约，登记密钥管理与格式降级规则；2026-12-03 提示词与 Schema 对齐电脑端，补充 `recurrence` 解析、多级参数路径和 `thinking.type` 补齐，错误码范围扩展到 422；2026-12-06 手机端增加 `prerequisiteIndexes` 与禁止汇总父任务规则，两端提示词不再完全一致。

### GitHub Releases API

- 用途：关于页手动检查更新，读取仓库最新发布版本、比较当前版本并下载 Release 附带的安装包。
- 文档地址：GitHub REST API 的 Releases 接口；仓库 `https://github.com/lsnu73/easytodo-android`。
- 认证与密钥管理：公开仓库只读接口，无需认证，不保存密钥；检查请求带固定 `User-Agent`。安装包下载由系统 DownloadManager 发起，不使用额外凭据。
- 路由 / 方法：`GET https://api.github.com/repos/lsnu73/easytodo-android/releases/latest`；安装包从响应资产中的 `browser_download_url` 下载。
- 关键响应字段：`tag_name` 为发布标签，`name` 为发布名称，`html_url` 为发布页地址，客户端去掉标签的 V/v 前缀后按 `x.y.z` 比较。`assets[]` 中 `name` 以 `.apk` 结尾或 `content_type=application/vnd.android.package-archive` 的条目作为安装包，读取 `browser_download_url`、`digest`（`sha256:` 前缀）和 `size`；安装包地址只接受 HTTPS。
- 错误码约定：404 表示仓库尚无发布；其他非 2xx 显示 HTTP 状态；网络超时或异常显示错误摘要。响应缺少标签或发布页地址时按格式异常处理；没有 APK 资产时回退发布页。
- 超时 / 重试 / 限流约定：检查请求整次调用 10 秒；不自动重试；匿名请求和安装包下载受 GitHub 限流约束，具体额度以服务端返回为准 ?。下载由 DownloadManager 执行，不受页面关闭影响。
- 已知怪癖：空仓库返回 404；标签不按 `x.y.z` 命名时无法可靠比较；预发布标签只按数字部分比较；部分发布不附带 APK 资产或 `digest`，没有 `digest` 时跳过哈希校验。
- 降级方案：检查失败只在设置页提示，不影响其他功能；没有 APK 或无法启动下载时打开发布页手动下载；下载失败、文件丢失或哈希不一致时清理本地安装包并要求重新检查。
- 对接的功能：[features/设置资料卷](features/设置资料卷/README.md)
- 修订缘由：2026-12-06 新增手动检查更新查询；2026-12-08 增加 APK 资产、`digest` 与 `size` 解析，应用改为自动下载并校验安装包。

### 局域网同步主机（Windows）

- 用途：同一局域网内作为权威待办数据源，提供配对、发件箱同步和 SSE revision 通知。
- 文档地址：Windows 仓库 `docs/atlas/features/局域网同步.md`（v3 实现）；协议版本 3，不在本仓库内。
- 认证与密钥管理：六位 PIN 只用于一次性 HMAC-SHA256 挑战（原文前缀 `easytodo-pair-v2`）；配对成功后主机签发 32 字节设备令牌，客户端以 `Authorization: Bearer <token>` 发送。令牌保存在本机同步状态文件中，不写入日志；服务端只保存令牌哈希（主机侧要求）。
- 路由 / 方法：默认 HTTP 端口 58080、UDP 发现端口 58082。
  - `GET /api/v1/health`：协议版本、主机/数据空间身份与 revision。
  - `POST /api/v1/pair/challenge`、`POST /api/v1/pair/confirm`：配对挑战与令牌签发。
  - `GET /api/v1/events`：客户端主动建立的 SSE，只推送 revision。
  - `POST /api/v1/sync`：上传变更并拉取权威结果。
  - `POST /api/v1/heartbeat`、`POST /api/v1/disconnect`：心跳与主动断开。
- 关键请求 / 响应字段：`SyncRequest` 为 `deviceId/storeId/cursor/fullSync/mergeLocal/changes`；`SyncResponse` 为 `storeId/cursor/applied/rejected/changes/resetRequired`。`changes` 为客户端发件箱中的任务快照，单次最多 1000 条；客户端只确认本次发送的操作 ID。`resetRequired` 或 `storeId` 变化时用主机集合替换本地并保留未发送操作。被拒绝任务的主机权威版本会随 `changes` 下发。任务按 Windows `TodoTask` 契约使用 camelCase、ISO 8601 时间和枚举字符串。
- 错误码约定：错误响应为 `{"error","message"}`；401 令牌失效，403 设备撤销或协议不兼容，409 数据空间变化（客户端回读 health、清空游标并改走全量），413 变更过多。
- 超时 / 重试 / 限流约定：API 连接 5 秒、整次 20 秒；SSE 不设读超时。本地变更 30 秒防抖；失败 15 秒后重试；SSE 重连退避 2 秒（前 5 分钟）、60 秒（5–15 分钟）、120 秒（15 分钟后），超过 15 分钟停止自动重连；心跳 30 秒。配对失败限流由主机执行（IP 与设备各 5 次、冷却 15 分钟、全局 30 次/分钟）。
- 已知怪癖：Windows 完成态只有 `status` 字段，安卓回填 `completedAtMillis=updatedAt`，完成时间精度会丢失；明文 HTTP 仅适用于可信局域网；主机重启后的操作日志由主机侧重放，客户端只按游标对账。
- 降级方案：主机不可达时保留发件箱并显示离线；鉴权失败停止自动重连并提示重新配对；主机数据空间变化或超过 30 天未同步时全量对账；SSE 停止自动重连后写入应用内离线通知。
- 对接的功能：[features/局域网同步](features/局域网同步/README.md)
- 修订缘由：2026-12-02 安卓客户端按 v2 协议接入发现、六位 PIN 配对、SSE 与增量/全量对账端点；2026-12-03 升级到 v3：发件箱上传与按操作确认、单次 1000 条、409 数据空间变化处理、被拒绝任务下发权威版本、全量保留未发送操作。
