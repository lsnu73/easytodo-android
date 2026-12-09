# EasyTodo Android · 项目地图（atlas）

> 本目录回答「代码做了什么、在哪里」。回答「为什么这样写」请看 [../lore/](../lore/)。
> 最后校验：2026-12-09
> 状态：开发中

## 一句话

EasyTodo Android 是 Windows 版 easyTodo 的安卓本地待办应用，用于在手机上记录、完成和恢复任务。

## 解决什么问题

电脑端 easyTodo 的核心待办流程不依赖网络，但无法直接覆盖手机使用场景。安卓端提供相同的本地任务管理能力，并按电脑端规则保留七张纸、固定槽位、纸张移动动画和级联关闭，不使用底部导航栏。

## 使用方

- 个人用户：在手机上添加任务、设置时间、完成任务和管理回收站。

## 业务边界（明确不做什么）

- 局域网同步已实现：手机作为客户端连接同一局域网内的 Windows 主机，只同步待办任务；不开发账号、云端存储、公网中转或跨网段同步。同步采用发件箱与主机确认模型，连接后自动合并，不提供首次连接选择。
- 同步前台服务必须保留常驻通知；主界面默认从最近任务列表隐藏（可在权限页关闭），减少被用户清理的风险。
- AI 任务生成已实现；仅在用户主动配置并发起拆解时，将任务标题和细节发送到指定服务商。
- 不开发桌面端托盘和全局快捷键；安卓桌面小组件已实现。
- 重复任务、应用内通知、Android 系统通知、精确/近似闹钟和后台补救已实现；系统权限被拒绝时相应能力会降级。
- 日历刷新会访问第三方节假日 API；设置、通知和画布布局只保存在本机，待办任务在启用局域网同步后会上传到用户自己的 Windows 主机。

## 核心术语

术语（标准词、用户说法、代码锚点）统一登记在 [glossary.md](glossary.md)，此处不复制。

任务是一条可完成、可定时、可设置提醒和重复规则、可软删除的本地记录；回收站保存被删除的任务，恢复后回到原视图。

## 怎么读

1. 本文「一句话」「业务边界」「核心术语」—— 业务背景与术语
2. [architecture.md](architecture.md) —— 技术栈与目录职责
3. [getting-started.md](getting-started.md) —— 跑起来
4. [features/_index.md](features/_index.md) —— 功能清单
5. [file-map.md](file-map.md) —— 按目录树浏览、按文件反查功能
6. [system-resources.md](system-resources.md) —— 应用私有数据与系统资源
7. [interfaces.md](interfaces.md) —— 第三方节假日、OpenAI 兼容模型与局域网同步主机接口
8. [playbook/playbook.md](playbook/playbook.md) —— 可复用的实现经验
9. 仓库既有文档：[Git 工作流](../git-workflow.md) —— 提交信息、钩子与提交粒度要求
10. 用户功能说明：[仓库根 README](../../README.md) —— 面向普通用户的功能介绍与截图

## 我要改 X，该看哪里（task-router）

| 我的意图 | 先看 |
|---|---|
| 改任务字段、提醒、重复或持久化 | [features/本地任务管理.md](features/本地任务管理.md) |
| 改列表、搜索、筛选或编辑页面 | [features/手机端任务列表与编辑.md](features/手机端任务列表与编辑.md) |
| 改纸堆切换、槽位、时间线、级联关闭或画布 | [features/纸堆舞台与窄屏排列.md](features/纸堆舞台与窄屏排列.md) |
| 改日历、节假日、WiFi 刷新或当日纸 | [features/日历视图.md](features/日历视图.md) |
| 改中文日期、提醒或重复词解析 | [features/中文时间解析.md](features/中文时间解析.md) |
| 改设置项或设置持久化 | [features/设置资料卷.md](features/设置资料卷.md) |
| 改版本号、Git 标签或发布流程 | [getting-started.md](getting-started.md) |
| 改 AI 厂商、模型、密钥或任务拆解 | [features/AI任务生成.md](features/AI任务生成.md) |
| 改步骤、父子关系或前置依赖 | [features/分步任务与依赖.md](features/分步任务与依赖.md) |
| 改确认弹窗的标题、正文或按钮 | [features/分步任务与依赖.md](features/分步任务与依赖.md) |
| 改画布放置、拖动、连线或布局持久化 | [features/画布视图.md](features/画布视图.md) |
| 改通知列表、未读、任务提醒或任务动作 | [features/通知中心.md](features/通知中心.md) |
| 改桌面小组件、今日/一周待办或小组件添加弹窗 | [features/桌面小组件.md](features/桌面小组件.md) |
| 改局域网同步、配对、发现、SSE 或同步资料页 | [features/局域网同步.md](features/局域网同步.md) |
| 改同步状态通知、离线提醒或连接重试 | [features/局域网同步.md](features/局域网同步.md) |
| 改权限页、通知权限或测试入口 | [features/设置资料卷.md](features/设置资料卷.md) |
| 改木纹、纸张、阴影或控件外观 | [features/木纹桌面与活页纸外观.md](features/木纹桌面与活页纸外观.md) |
| 改完成、删除或恢复规则 | [../lore/invariants.md](../lore/invariants.md) |
| 项目跑不起来 | [getting-started.md](getting-started.md) |
| 不知道某文件干嘛的 | [file-map.md](file-map.md) |
| 查应用数据目录与卸载残留 | [system-resources.md](system-resources.md) |

## 读完还卡住怎么办

- 结构问题先看 [file-map.md](file-map.md)，仍不能定位时在仓库 Issue 中记录文件与预期行为。
- 理由类问题先搜 [../lore/](../lore/)，没有再问。

## 与 lore 的关系

业务规则的硬约束见 [../lore/invariants.md](../lore/invariants.md)。
设计取舍与坑点见 [../lore/README.md](../lore/README.md)。

## 协作约定

- AI 不得修改 `local.properties`、签名密钥和本机 SDK 配置。
- 提交信息遵循 [Git 工作流](../git-workflow.md)，文档与对应代码一起提交。
- 局域网同步以 Windows 仓库 `docs/atlas/features/局域网同步.md` 为协议真源（版本 3）；修改任务 DTO、端点、发件箱确认或配对流程时必须同时更新双端契约与 [interfaces.md](interfaces.md)。
