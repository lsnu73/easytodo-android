# 开发指南

- 最后校验：2026-12-06

## 前置要求

- JDK 21 或项目工具链自动下载的 JDK。
- Android SDK Platform 37.1。
- Git Bash、PowerShell 或 CMD。

## 一次性初始化

```bash
git config core.hooksPath .githooks
git config commit.template .gitmessage
```

本机还需存在 `local.properties`，其中配置 Android SDK 路径；该文件不提交。

## 启动

在 Android Studio 中打开仓库根目录，选择 `app` 配置并连接 Android 9 或更高版本设备。启动后显示任务列表，可搜索、筛选、添加和编辑任务。

## 常用命令

| 用途 | 命令 |
|---|---|
| 构建 Debug APK | `./gradlew :app:assembleDebug` |
| 编译单元测试源码 | `./gradlew :app:compileDebugUnitTestKotlin` |
| 运行单元测试 | `./gradlew :app:testDebugUnitTest` |
| Lint | `./gradlew :app:lintDebug` |
| 运行 Compose UI 测试 | `ANDROID_SERIAL=emulator-5554 ./gradlew :app:connectedDebugAndroidTest` |
| 安装到设备 | `./gradlew :app:installDebug` |
| 只更新版本号 | `node scripts/release-version.mjs --patch` |
| 更新版本并提交、打标签 | `node scripts/release-version.mjs --patch --commit` |
| 检查版本文件与标签 | `node scripts/release-version.mjs --check v1.0.0` |

Windows CMD 使用 `gradlew.bat`。

## 调试

- 断点方式：在 Android Studio 中调试 `app`。
- 日志位置：Logcat。
- 日志级别开关：空 —— 当前没有自定义日志开关。

## 部署发布

- 版本号统一由 `node scripts/release-version.mjs` 维护，同时写入 `gradle.properties` 的 `appVersionName` 和 `appVersionCode`；`versionCode = major * 10000 + minor * 100 + patch`，不要手改任一字段。
- 只改版本：`node scripts/release-version.mjs 1.2.3` 或 `--patch/--minor/--major`。
- 改版本并打标签：加 `--tag`；标签为 `v<版本>`，不提交版本文件。
- 改版本、提交并打标签：加 `--commit`；脚本要求工作区干净，只提交 `gradle.properties`。
- 版本号支持 V/v 前缀，必须是 `x.y.z`，且大于当前版本和已有最高标签；无参数运行进入交互菜单。
- 推送 `v<版本>` 标签会触发 `.github/workflows/release.yml`。工作流在构建前运行 `node scripts/release-version.mjs --check "$GITHUB_REF_NAME"`，标签与版本文件不一致时构建失败。
- 构建命令：`./gradlew :app:assembleDebug`。
- 部署流程：当前仅验证 Debug 构建。
- 所需凭据：Debug 使用本地调试签名；Release 签名尚未配置。
- 回滚方式：重新安装上一个已签名的 APK。

## 环境问题排查

| 症状 | 原因 | 解决 |
|---|---|---|
| `SDK location not found` | 缺少 `local.properties` | 配置本机 Android SDK 路径 |
| 工具链自动下载失败 | 无法访问 JDK 下载源 | 安装所需 JDK 并配置 Gradle 工具链 |
| SDK 37.1 不存在 | 本机 SDK 未安装对应平台 | 在 SDK Manager 中安装 |

## 已知环境坑

- Release 尚未配置签名，不能直接作为发布包。
- 只打标签不提交版本文件时，发布工作流的 `--check` 会失败；正式发布使用 `--commit`。
- 手动修改 `gradle.properties` 的版本号或 `appVersionCode` 会造成版本不同步；统一使用版本脚本。
- 仓库预置了网络、WorkManager 和 Hilt 依赖；当前网络用于节假日和用户配置的 AI 模型端点，WorkManager 与 Hilt 尚未接入业务。
