# EasyTodo Android · 项目记忆地图（lore）

> 本目录回答「代码为什么这样写、为什么不能那样写」。代码做了什么见 [../atlas/README.md](../atlas/README.md)。
> 面向没有任何前期上下文的接手者；只写非技术读者也能读懂的内容。

## 一句话

为单用户提供以本地存储为主的安卓待办管理，作为电脑端 easyTodo 的手机端延伸；核心待办流程不依赖网络，AI 拆解由用户主动配置和触发。

## 核心业务概念（最多 3 个）

- 任务：手机上保存的一条待办记录。
- 回收站：暂时保留删除任务，允许恢复。
- 本地优先：当前数据只保存在本机，不开发同步。

## 阅读顺序

1. [invariants.md](invariants.md) —— 不可违反的硬约束
2. [map.md](map.md) —— 模块拓扑与隐性依赖
3. [decisions/](decisions/) —— 关键取舍及其理由
4. [pitfalls/](pitfalls/) —— 踩过的坑与复发防护
5. [../atlas/README.md](../atlas/README.md) —— 代码做了什么、在哪、怎么跑
6. [../atlas/glossary.md](../atlas/glossary.md) —— 用户说法与代码术语的映射

## 读完仍卡住

- 先检查 atlas 的功能文档和文件反查表；涉及设计理由时再查本目录。

## 与 atlas 的边界

- 业务规则、决策理由、坑点在本目录；功能、文件映射、术语、环境与构建在 `docs/atlas/`。
