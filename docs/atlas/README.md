# EasyTodo Android · 项目地图（atlas）

> 本目录回答「代码做了什么、在哪里」。回答「为什么这样写」请看 [../lore/](../lore/)。
> 最后校验：2026-11-29
> 状态：开发中

## 一句话

EasyTodo Android 是 Windows 版 easyTodo 的安卓本地待办应用，用于在手机上记录、完成和恢复任务。

## 解决什么问题

电脑端 easyTodo 的核心待办流程不依赖网络，但无法直接覆盖手机使用场景。安卓端提供相同的本地任务管理能力，并按电脑端规则保留七张纸、固定槽位、纸张移动动画和级联关闭，不使用底部导航栏。

## 使用方

- 个人用户：在手机上添加任务、设置时间、完成任务和管理回收站。

## 业务边界（明确不做什么）

- 当前不开发电脑与手机同步，也不开发账号、云端存储或局域网连接。
- 当前不开发 AI 生成、桌面组件、托盘和全局快捷键。
- 重复任务、系统提醒和分步依赖尚未实现。

## 核心术语

术语（标准词、用户说法、代码锚点）统一登记在 [glossary.md](glossary.md)，此处不复制。

任务是一条可完成、可定时、可软删除的本地记录；回收站保存被删除的任务，恢复后回到原视图。

## 怎么读

1. 本文「一句话」「业务边界」「核心术语」—— 业务背景与术语
2. [architecture.md](architecture.md) —— 技术栈与目录职责
3. [getting-started.md](getting-started.md) —— 跑起来
4. [features/_index.md](features/_index.md) —— 功能清单
5. [file-map.md](file-map.md) —— 按目录树浏览、按文件反查功能
6. [system-resources.md](system-resources.md) —— 应用私有数据与系统资源
7. 仓库既有文档：[Git 工作流](../git-workflow.md) —— 提交信息、钩子与提交粒度要求

## 我要改 X，该看哪里（task-router）

| 我的意图 | 先看 |
|---|---|
| 改任务字段或持久化 | [features/本地任务管理.md](features/本地任务管理.md) |
| 改列表、搜索、筛选或编辑页面 | [features/手机端任务列表与编辑.md](features/手机端任务列表与编辑.md) |
| 改纸堆切换、槽位或级联关闭 | [features/纸堆舞台与窄屏排列.md](features/纸堆舞台与窄屏排列.md) |
| 改日历、日期点击或当日纸 | [features/日历视图.md](features/日历视图.md) |
| 改中文日期、提醒或重复词解析 | [features/中文时间解析.md](features/中文时间解析.md) |
| 改设置项或设置持久化 | [features/设置资料卷.md](features/设置资料卷.md) |
| 改通知列表、未读或任务动作 | [features/通知中心.md](features/通知中心.md) |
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
- 同步功能在用户给出方案前不开发。
