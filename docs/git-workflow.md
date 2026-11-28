# Git 规范

本项目遵循 Google 的提交与评审惯例（来源：Google Engineering Practices 与 Google 开发者文档中的 Git Commit Guidelines），并针对 Android 工程做了适配。

## 一次性配置

钩子随仓库分发，但 Git 默认读 `.git/hooks`，克隆后需手动开启一次：

```sh
git config core.hooksPath .githooks
git config commit.template .gitmessage
```

## 提交信息格式

```
<Component>: <祈使句摘要，不超过 50 字符>

<正文：说明改了什么、以及为什么这样改。每行不超过 72 字符。>
<diff 已经体现"怎么改的"，正文不要再复述实现细节。>

Bug: <对应 issue 编号，没有就整行删掉>
Test: <如何验证，例如 ./gradlew :app:assembleDebug>
```

规则（由 `.githooks/commit-msg` 强制）：

1. 摘要与正文之间空一行。
2. 摘要不超过 50 字符（含 `Component:` 前缀）。
3. 前缀之后的描述首字母大写；无前缀时摘要首字母大写。
4. 摘要结尾不加句号。
5. 摘要使用祈使语气：写 `Add`、`Fix`、`Remove`，不写 `Added`、`Fixes`、`Updating`。
6. 正文每行不超过 72 字符（URL 与 `Bug:` / `Test:` 尾注除外）。
7. 全文不允许行尾空格。

`Component` 取值：

| Component | 覆盖范围 |
|---|---|
| `sync` | 增量同步、游标、冲突与脏标记处理 |
| `ui` | Compose 界面、导航、主题 |
| `data` | JSON 存储、模型、`Mutex` 单写者 |
| `net` | OkHttp / Retrofit / SSE 客户端 |
| `di` | Hilt 模块与绑定 |
| `build` | Gradle、版本目录、AGP、签名配置 |
| `docs` | 文档与注释 |
| `infra` | `.gitignore`、`.gitattributes`、钩子、CI |

省略前缀的两种情况：跨模块的仓库级整理（如全量格式化），以及 Git 自己生成的 `Merge` / `Revert` 提交。

### 反例与正例

```
fix bug                                   ✗ 没有组件、没有信息量、首字母未大写
Updated the sync client to handle SSE     ✗ 过去式，应为 Handle / Retry
sync: Retry full pull when SSE drops.     ✗ 结尾有句号
sync: retry full pull when SSE drops      ✗ 前缀后的首字母未大写
sync: Fall back to a full /sync pull whenever the SSE stream closes   ✗ 摘要 58 字符，超了
```

```
sync: Retry full pull when SSE drops

The phone trusted the last known revision after a socket error and
skipped the /sync call, so edits made while offline on the PC never
arrived. Always fetch a full diff once the stream closes.

Test: ./gradlew :app:assembleDebug; manual airplane-mode toggle
```

## 提交粒度

- 一次提交只做一件事。功能实现与无关重构不混在同一次提交里。
- 目标规模约 100 行改动，超过 1000 行的提交应拆分。
- 每次提交都必须能独立编译通过，不允许出现"下一个提交修好它"的中间态。
- 提交前自检：`./gradlew :app:assembleDebug` 与 `./gradlew :app:lintDebug`。

## 工作区卫生

`.githooks/pre-commit` 拦截四类问题：未解决的冲突标记、行尾空格、Kotlin 源码用制表符缩进（应为 4 空格）、文件末尾缺少换行。

`.gitattributes` 统一以 LF 存库，`gradlew` 与 `*.sh` 强制 LF（CRLF 会让脚本在 Linux CI 上直接崩掉），`*.bat` / `*.cmd` 保留 CRLF。

## 分支与合并

- `main`：始终可发布，只接受评审通过的改动。
- `feature/<scope>-<short-name>`、`fix/<scope>-<short-name>`、`release/<version>`。全小写，连字符分词。
- 同步上游用 `git fetch` + `git rebase origin/main`，不在共享分支上使用 `git pull` 产生 merge 提交。
- **已推送到远端的提交禁止 `rebase -i` 或 `commit --amend`**，需要修正就加新提交。
- 本地未推送的提交可以自由 squash。

## 评审流程

- 提交前先自读一遍 `git diff --staged`，自己发现的问题自己先改。
- 通过 PR 合并，至少一人放行；改动涉及同步协议或数据落盘格式时，必须确认 PC 端 `SyncContracts` 同步更新。
- 回应评审意见时不要只回 `Done`，写清改了什么、或说明为什么不改。
- 有分歧且讨论两轮未果，转为线下/语音决定，结论以文字补回评审记录。

## 什么不能提交

`local.properties`（含本机 SDK 路径）、`*.jks` / `*.keystore` / `keystore.properties`（签名密钥）、`build/`、`.gradle/`、`.kotlin/`、`.idea/`、任何真实 token 或配对码。上线用的密钥走 CI 环境变量或 Android Keystore，不落仓库。
