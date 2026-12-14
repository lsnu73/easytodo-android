# 未开启明文流量导致局域网同步的 HTTP 请求被拦截

- 影响范围：局域网同步的全部 HTTP 与 SSE 请求；节假日 API 使用 HTTPS，不受影响
- 复现条件：`targetSdk >= 28`、应用未声明允许明文流量，且同步主机地址是 `http://`（而非 HTTPS）

## 表象

连接 `http://<主机>:58080` 时，OkHttp 在建立请求前抛出类似 `java.net.UnknownServiceException: CLEARTEXT communication to <host> not permitted by network security policy` 的异常，同步立即失败。具体异常文案未在本项目真机复现，标记为 `?`。

## 根因

Android 9（API 28）起默认禁止明文 HTTP：`targetSdk >= 28` 的应用在未配置 Network Security Config 或 `usesCleartextTraffic` 时，系统会在网络层拒绝 cleartext 请求。本项目同步主机按开发文档使用可信局域网 HTTP，而已有的节假日 API 是 HTTPS，因此此前没有暴露这个默认策略。

## 已采用的修复

- 在 `app/src/main/AndroidManifest.xml` 的 `<application>` 上声明 `android:usesCleartextTraffic="true"`，允许访问局域网 HTTP 同步主机。
- 在系统资源清单与同步功能文档中登记该开关和“仅可信局域网”的边界。

## 复发防护

- 约束：明文 HTTP 只用于用户自有、可信的局域网主机；若未来支持不可信网络，必须先引入 TLS 或应用层加密，不能沿用当前开关。
- 检查项：`app/src/main/AndroidManifest.xml` 的 `usesCleartextTraffic` 必须保持开启；若改用 Network Security Config，需确认同步主机地址段仍被允许。
- 新增任何外部 HTTP 依赖时，先确认其是否也是明文；不要因为同步已开启明文就把其他敏感端点也改成 HTTP。

## 修订缘由

空 —— 未修订。

## 相关功能代码

- 功能文档：[../README.md](../README.md)
- 触发位置：`app/src/main/AndroidManifest.xml`、`app/src/main/java/com/easytodo/wang/sync/SyncApi.kt:SyncApi`
