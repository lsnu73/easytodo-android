# 开发指南

- 最后校验：2026-12-16

> 新人照做即可跑；未在本机验证的命令标 `?未经本机验证`。

## 前置要求

- JDK 21：`app/build.gradle.kts` 通过 `jvmToolchain(21)` 指定，需要 Gradle 能找到本机 JDK 21。
- Android SDK Platform 37.1、对应 Build-Tools 与 Platform-Tools。
- 仓库根目录存在 `local.properties`，其中 `sdk.dir` 指向本机 Android SDK；该文件不入库。
- Node.js 18 以上：仅 `scripts/release-version.mjs` 版本脚本使用。
- 运行应用与 UI 测试需要 Android 9 及以上设备或模拟器。
- Git Bash、PowerShell 或 CMD。下文命令以 Git Bash 为例，Windows CMD 或 PowerShell 把 `./gradlew` 换成 `gradlew.bat`。

## 生命周期命令

### 一次性初始化

拿到仓库后执行一次，启用仓库自带的提交检查与提交信息模板。

```bash
git config core.hooksPath .githooks  # 启用提交前检查，检查冲突标记、行尾空格、Kotlin/Gradle 文件的 Tab 缩进与文件末尾换行
git config commit.template .gitmessage  # 让 git commit 默认带入仓库的提交信息模板
```

影响：两条命令只写当前仓库的 `.git/config`，不改全局 Git 配置，不改系统环境变量。项目没有依赖安装命令；首次构建时 Gradle 会自行把工具链与依赖下载到用户目录 `~/.gradle`。

补充：`local.properties` 需要写入 `sdk.dir=<本机 Android SDK 路径>`。用 Android Studio 打开仓库根目录会自动生成，也可以手动创建。

### 构建

构建 Debug APK，日常开发和安装运行前使用。

```bash
./gradlew :app:assembleDebug  # 编译 Debug APK，产物在 app/build/outputs/apk/debug/app-debug.apk
```

或

```bash
gradlew.bat :app:assembleDebug  # Windows CMD 或 PowerShell 的等价写法
```

影响：只写 `build/`、`app/build/` 以及项目内 `.gradle/`、`.kotlin/`；首次执行会把 Gradle 9.5.0、daemon JDK 25 与依赖下载到 `~/.gradle`，不改项目源码、`gradle.properties` 与全局配置。

### 运行

#### 调试构建

连接 Android 9 以上设备或启动模拟器后，安装并启动 Debug 版。

```bash
./gradlew :app:installDebug  # 构建 Debug APK 并安装到已连接的设备或模拟器 ?未经本机验证
adb shell am start -n com.easytodo.wang/.MainActivity  # 启动主界面；-n 指定包名与 Activity 名 ?未经本机验证
```

影响：构建产物写入 `app/build/`；应用安装到设备并写入应用私有数据目录；不改项目源码与版本文件。也可以直接在 Android Studio 中打开仓库根目录，选择 `app` 配置后点击运行。

预期：设备上打开 EasyTodo，默认显示“今天”纸堆任务列表，可以搜索、筛选、添加和编辑待办。

#### 发布构建

先在打包阶段构建 Release APK，再安装到设备验证。

```bash
adb install -r app/build/outputs/apk/release/app-release.apk  # 安装 Release APK；-r 表示覆盖安装并保留应用私有数据 ?未经本机验证
```

影响：只覆盖安装设备上的应用，不改项目文件；设备上已安装应用的签名必须与本 APK 一致，否则安装失败。

预期：应用以 Release 构建启动，界面与功能同调试构建一致。

### 测试

```bash
./gradlew :app:testDebugUnitTest  # 运行 app/src/test 下的 JVM 单元测试，不需要设备
ANDROID_SERIAL=emulator-5554 ./gradlew :app:connectedDebugAndroidTest  # 在已连接设备或模拟器上运行 app/src/androidTest 下的 Compose UI 测试；ANDROID_SERIAL 指定目标设备序列号，只有一台设备时可省略 ?未经本机验证
```

影响：只写 `app/build/`；UI 测试会向设备安装应用与测试 APK。

2026-12-16 本机运行 `testDebugUnitTest`：334 个用例中 329 个通过，`HolidayCalendarTest` 有 5 个断言失败，原因是内置 2026 年节假日数据条数与测试期望不一致，与运行环境无关。

### 代码检查

```bash
./gradlew :app:lintDebug  # 运行 Android Lint 检查，报告输出到 app/build/reports/lint-results-debug.html
```

影响：只写 `app/build/`，只报告问题，不改源码。

当前运行会因 4 个 Error 失败，另有 45 个 Warning；Error 分别位于 `SyncService.kt:106` 缺少权限检查、`HolidayCalendar.kt:228` 与 `MainActivity.kt:166` 使用高于 minSdk 28 的 API、`GhostSnackbarTest.kt:45` 未使用 Scaffold 内容边距参数。

### 打包

构建 Release APK，用于设备验证与发布。

```bash
./gradlew :app:assembleRelease  # 构建 Release APK，产物在 app/build/outputs/apk/release/app-release.apk
```

影响：只写 `build/`、`app/build/` 与 Gradle 本地缓存；不创建提交、不推送、不改版本文件。Release 签名读取本机 `~/.gradle/gradle.properties` 中的 `EASYTODO_RELEASE_STORE_FILE`、`EASYTODO_RELEASE_STORE_PASSWORD`、`EASYTODO_RELEASE_KEY_ALIAS`、`EASYTODO_RELEASE_KEY_PASSWORD`，这些配置不在仓库内；配置了 `EASYTODO_RELEASE_STORE_FILE` 时其余三项必须同时配置，否则构建报错；四项都未配置时回退 debug 签名，只能本地验证，不能正式分发。

### 发布部署

版本号统一由 `scripts/release-version.mjs` 维护，同时改写 `gradle.properties` 中的 `appVersionName` 和 `appVersionCode`，其中 `versionCode = major * 10000 + minor * 100 + patch`。

按指定版本发布，改版本、提交 `gradle.properties` 并打标签：

```bash
node scripts/release-version.mjs 1.2.3 --commit  # 写入版本 1.2.3、提交 gradle.properties 并创建标签 v1.2.3；--commit 表示同时提交和打标签，包含 --tag，要求工作区干净，不推送远端
```

或按当前版本累加，小版本加 1 后提交并打标签：

```bash
node scripts/release-version.mjs --patch --commit  # 小版本加 1，其余行为同 --commit；--patch 表示小版本加 1，--commit 表示提交并打标签，不推送远端
```

完成版本提交与打标签后，推送提交和标签，触发 CI 发布：

```bash
git push --follow-tags  # 推送提交及当前提交上的标签；--follow-tags 表示连同带注释标签一起推送，标签触发 .github/workflows/release.yml 构建并发布 GitHub Release
```

如需只校验版本文件与标签是否一致：

```bash
node scripts/release-version.mjs --check v1.2.3  # 只校验 gradle.properties 中的版本、versionCode 与标签 v1.2.3 是否一致，不改任何文件
```

影响：默认模式只改 `gradle.properties`；`--commit` 还会提交 `gradle.properties` 并创建标签，不推送远端；`git push --follow-tags` 才写入远端。版本号必须是 `x.y.z`，可带 `v` 或 `V` 前缀，且必须大于当前版本与已有最高版本标签；中版本和小版本取值 0 到 99；`--major`、`--minor` 分别按大版本、中版本累加；不带参数运行进入交互菜单。

- 流程：推送 `v` 开头或数字开头的版本标签会触发 `.github/workflows/release.yml`。工作流先取同一提交上的最大版本标签，只有最大标签继续；再用 `node scripts/release-version.mjs --check "$GITHUB_REF_NAME"` 校验标签与 `gradle.properties` 版本一致，随后运行 `./gradlew :app:assembleRelease` 构建并用 `apksigner` 校验，最后上传 APK 到 GitHub Release。
- 凭据：CI 从仓库 Secrets 读取 `ANDROID_KEYSTORE_BASE64`、`ANDROID_KEYSTORE_PASSWORD`、`ANDROID_KEY_ALIAS`、`ANDROID_KEY_PASSWORD`；没有 `ANDROID_KEYSTORE_BASE64` 时回退 debug 签名。密钥值不写入文档。
- 回滚：设备端用 `adb install -r` 重新安装上一个已签名 APK；不要删除或复用已推送的版本标签，线上回滚应发布新的更高版本号。

### 清理与重置

清理构建产物，排查编译缓存问题时使用。

```bash
./gradlew clean  # 删除 build/ 与 app/build/ 下的构建产物 ?未经本机验证
```

影响：只删除 `build/` 与 `app/build/`；不删源码、`gradle.properties`、`~/.gradle` 依赖缓存，也不删设备上的应用数据。

## 调试

- 断点：在 Android Studio 中以 Debug 模式运行或附加调试 `app` 进程。
- 日志位置：Android Studio 的 Logcat，或命令行 `adb logcat`。
- 日志级别开关：空 —— 当前没有自定义日志开关。

## 环境问题排查

| 症状 | 原因 | 解决 |
|---|---|---|
| `SDK location not found` | 缺少 `local.properties` 或未配置 `sdk.dir` | 在仓库根目录创建 `local.properties` 并写入 `sdk.dir=<Android SDK 路径>`，或用 Android Studio 打开仓库根目录自动生成 |
| 找不到 Android SDK Platform 37.1 | 本机 SDK 未安装对应平台 | 在 Android Studio 的 SDK Manager 中安装 Android SDK Platform 37.1 与 Build-Tools |
| 找不到 JDK 21 或 `jvmToolchain(21)` 失败 | 本机缺少 JDK 21 或 Gradle 未检测到 | 安装 JDK 21，并运行 `./gradlew javaToolchains` 确认 Gradle 能检测到 |
| Gradle wrapper 或 daemon JDK 下载失败 | 首次构建需从 `services.gradle.org` 下载 Gradle 9.5.0，并按 `gradle/gradle-daemon-jvm.properties` 下载 daemon JDK 25 | 检查网络后重试，或按该文件指定的版本在本机预装工具链 |
| `no devices/emulators found` | 没有已连接设备或模拟器 | 连接 Android 9 以上设备或启动模拟器，用 `adb devices` 确认状态为 `device`；多台设备时设置 `ANDROID_SERIAL=<设备序列号>` |
| `INSTALL_FAILED_UPDATE_INCOMPATIBLE` | 设备上已安装应用的签名与本次 APK 不一致 | 先运行 `adb uninstall com.easytodo.wang` 再安装；该命令会删除设备上的应用私有数据 |
| `提交发布版本前工作区必须干净` | `--commit` 要求工作区没有未提交改动 | 先提交或暂存其他改动，再重新运行版本脚本 |
| `标签 vX 与版本 Y 不一致` | 标签指向提交中的 `gradle.properties` 版本与标签不一致，常见于只用了 `--tag` 而没有提交版本文件 | 使用 `--commit` 重新发布版本标签 |

## 已知环境坑

- 未配置 `EASYTODO_RELEASE_*` 四项属性时，Release 构建回退 debug 签名；CI 每次生成的 debug 签名不同，用户无法覆盖升级。正式发布必须配置仓库 Secrets 或本机 `~/.gradle/gradle.properties`。
- 只运行 `node scripts/release-version.mjs --tag` 时版本文件没有提交，标签指向旧版本提交，发布工作流的 `--check` 必然失败；正式发布使用 `--commit`。
- 手动修改 `gradle.properties` 的 `appVersionName` 或 `appVersionCode` 会造成版本不同步；统一使用 `node scripts/release-version.mjs` 修改。
- 已安装调试构建的设备直接安装发布构建会因签名不同失败，需要先卸载再安装；卸载会删除应用私有数据。
