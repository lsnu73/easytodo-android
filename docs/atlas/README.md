# EasyTodo Android · 项目地图（atlas）

> 录「代码做什么、在哪、为什么」：功能正文 + 规则 + 理由 + 坑点 + 隐性依赖。
> 最后校验：2026-12-14
> 状态：开发中

## 一句话

EasyTodo Android 是 Windows 版 easyTodo 的安卓本地待办应用，用于在手机上记录、完成、恢复和同步任务。

## 解决什么问题

电脑端 easyTodo 的核心待办流程不依赖网络，但覆盖不到手机使用场景。安卓端提供相同的本地任务管理能力，并按电脑端规则保留七张纸、固定槽位、纸张移动动画和级联关闭，不使用底部导航栏；任务可经局域网同步到用户自己的 Windows 主机。

## 使用方

- 个人用户：在手机上添加任务、设置时间、完成任务和管理回收站。
- 同一个人在自己的 Windows 电脑上：通过局域网同步把手机待办与电脑端对账。
- 桌面小组件：在手机桌面直接查看今日/一周待办并勾选完成。

## 业务边界（明确不做什么）

- 局域网同步已实现：手机作为客户端连接同一局域网内的 Windows 主机，只同步待办任务；不开发账号、云端存储、公网中转或跨网段同步。同步采用发件箱与主机确认模型，连接后自动合并，不提供首次连接选择。
- 同步前台服务必须保留常驻通知；主界面默认从最近任务列表隐藏（可在权限页关闭），减少被用户清理的风险。
- AI 任务生成已实现；仅在用户主动配置并发起拆解时，将任务标题和细节发送到指定服务商。
- 不开发桌面端托盘和全局快捷键；安卓桌面小组件已实现。
- 重复任务、应用内通知、Android 系统通知、精确/近似闹钟和后台补救已实现；系统权限被拒绝时相应能力会降级。
- 日历刷新会访问第三方节假日 API；设置、通知和画布布局只保存在本机，待办任务在启用局域网同步后会上传到用户自己的 Windows 主机。

## 核心术语

术语三件（标准词 / 用户说法 / 代码锚点）统一见 [glossary.md](glossary.md)，不复制。

任务是一条可完成、可定时、可设置提醒和重复规则、可软删除的本地记录；回收站保存被删除的任务，恢复后回到原视图。纸张（活页纸、破损纸、档案纸）是界面层概念，与任务数据一一对应但不是数据本身；步骤是任务的一种（`TaskKind.STEP`），由 `parentId` 归属主任务。

## 怎么读

1. 本文「一句话」「业务边界」「核心术语」——业务背景
2. [architecture.md](architecture.md)——技术栈、分层与目录职责
3. [getting-started.md](getting-started.md)——跑起来、发版
4. [features/_index.md](features/_index.md)——功能清单；各功能目录另有 `decisions/`、`pitfalls/` 与 `README.md`
5. [interfaces.md](interfaces.md)——节假日 API、OpenAI 兼容模型、GitHub Releases 与局域网同步主机契约
6. [system-resources.md](system-resources.md)——应用私有数据、权限与前台服务
7. [invariants.md](invariants.md)——跨功能硬约束
8. [map.md](map.md)——模块拓扑与「改 A 会牵连谁」
9. [file-map.md](file-map.md)——文件 → 功能
10. [playbook/playbook.md](playbook/playbook.md)——可复用的实现经验
11. 仓库既有文档：[仓库根 README](../../README.md)——面向普通用户的功能介绍与截图

## 我要改 X，该看哪里（task-router）

| 我的意图 | 先看 |
|---|---|
| 改任务字段、提醒、重复或持久化 | [features/本地任务管理/README.md](features/本地任务管理/README.md) |
| 改列表、搜索、筛选或编辑页面 | [features/手机端任务列表与编辑/README.md](features/手机端任务列表与编辑/README.md) |
| 改纸堆切换、槽位、时间线、级联关闭 | [features/纸堆舞台与窄屏排列/README.md](features/纸堆舞台与窄屏排列/README.md) |
| 改日历、节假日、WiFi 刷新或当日纸 | [features/日历视图/README.md](features/日历视图/README.md) |
| 改中文日期、提醒或重复词解析 | [features/中文时间解析/README.md](features/中文时间解析/README.md) |
| 改设置项或设置持久化 | [features/设置资料卷/README.md](features/设置资料卷/README.md) |
| 改版本号、Git 标签或发布流程 | [getting-started.md](getting-started.md) |
| 改 AI 厂商、模型、密钥或任务拆解 | [features/AI任务生成/README.md](features/AI任务生成/README.md) |
| 改步骤、父子关系或前置依赖 | [features/分步任务与依赖/README.md](features/分步任务与依赖/README.md) |
| 改确认弹窗的标题、正文或按钮 | [features/分步任务与依赖/README.md](features/分步任务与依赖/README.md) |
| 改画布放置、拖动、连线或布局持久化 | [features/画布视图/README.md](features/画布视图/README.md) |
| 改通知列表、未读、任务提醒或任务动作 | [features/通知中心/README.md](features/通知中心/README.md) |
| 改桌面小组件、今日/一周待办或小组件添加弹窗 | [features/桌面小组件/README.md](features/桌面小组件/README.md) |
| 改局域网同步、配对、发现、SSE 或同步资料页 | [features/局域网同步/README.md](features/局域网同步/README.md) |
| 改同步状态通知、离线提醒或连接重试 | [features/局域网同步/README.md](features/局域网同步/README.md) |
| 改权限页、通知权限或测试入口 | [features/设置资料卷/README.md](features/设置资料卷/README.md) |
| 改木纹、纸张、阴影或控件外观 | [features/木纹桌面与活页纸外观/README.md](features/木纹桌面与活页纸外观/README.md) |
| 改完成、删除或恢复规则 | [invariants.md](invariants.md) |
| 项目跑不起来 | [getting-started.md](getting-started.md) |
| 不知道某文件干嘛的 | [file-map.md](file-map.md) |
| 查应用数据目录与卸载残留 | [system-resources.md](system-resources.md) |

## 读完还卡住怎么办

- 结构问题先看 [file-map.md](file-map.md) 与 [map.md](map.md)，仍不能定位时在仓库 Issue 中记录文件与预期行为。
- 理由类先查功能正文「设计理由 / 已知坑点」与同目录 `decisions/`、`pitfalls/`，共用条目在顶层，仍无再问。
- 协议类问题以 [interfaces.md](interfaces.md) 与 Windows 仓库的同步契约为准，双端必须同时改。

## 规则、理由与坑点在哪里

硬约束见 [invariants.md](invariants.md)；取舍见各功能目录下的 `decisions/`，坑见 `pitfalls/`，隐性依赖见 [map.md](map.md)。功能正文的这三节只放链接 + 一句话结论。约束编号 INV-001…INV-039 全局唯一、只增不复用。

## 协作约定

- AI 不得修改 `local.properties`、签名密钥和本机 SDK 配置。
- 提交信息与提交粒度遵循仓库根 `AGENTS.md` 与既有提交历史；文档与对应代码一起提交。
- 局域网同步以 Windows 仓库 `docs/atlas/features/局域网同步/README.md` 为协议真源（版本 3）；修改任务 DTO、端点、发件箱确认或配对流程时必须同时更新双端契约与 [interfaces.md](interfaces.md)。
