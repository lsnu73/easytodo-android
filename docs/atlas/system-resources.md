# 系统资源清单

- 最后校验：2026-11-29
- 适用项目类型：C 端客户端（桌面 App、移动 App、CLI 工具、浏览器扩展）

## 环境变量

空 —— 应用不读取或设置环境变量。

## 注册表（仅 Windows）

空 —— 安卓应用不访问 Windows 注册表。

## 文件与目录

| 路径 | 内容 | 何时创建 | 是否必须保留 | 卸载 / 退出时是否清除 |
|---|---|---|---|---|
| /data/user/0/com.easytodo.wang/files/tasks.json | 本地任务列表 | 首次保存或修改任务时 | 是 | 卸载时由系统清除 |
| /data/user/0/com.easytodo.wang/files/tasks.json.tmp | 写入临时文件 | 每次保存时 | 否 | 正常替换后删除 |
| /data/user/0/com.easytodo.wang/files/tasks.corrupt-*.json | 损坏任务文件备份 | 检测到 JSON 损坏时 | 建议保留用于恢复 | 卸载时由系统清除 |
| /data/user/0/com.easytodo.wang/files/settings.json | 本地设置 | 首次修改设置时 | 是 | 卸载时由系统清除 |
| /data/user/0/com.easytodo.wang/files/settings.json.tmp | 设置写入临时文件 | 每次保存设置时 | 否 | 正常替换后删除 |
| /data/user/0/com.easytodo.wang/files/settings.corrupt-*.json | 损坏设置文件备份 | 检测到 JSON 损坏时 | 建议保留用于恢复 | 卸载时由系统清除 |
| /data/user/0/com.easytodo.wang/files/notifications.json | 本地通知 | 首次生成通知时 | 是 | 卸载时由系统清除 |
| /data/user/0/com.easytodo.wang/files/notifications.json.tmp | 通知写入临时文件 | 每次保存通知时 | 否 | 正常替换后删除 |
| /data/user/0/com.easytodo.wang/files/notifications.corrupt-*.json | 损坏通知文件备份 | 检测到 JSON 损坏时 | 建议保留用于恢复 | 卸载时由系统清除 |

## 持久化数据

| 数据 | 存放位置 | 格式 | 备份 / 迁移方式 | 版本兼容策略 |
|---|---|---|---|---|
| 任务 | 应用私有目录中的任务 JSON 文件 | JSON 数组 | 暂无导入导出 | 忽略未知字段；损坏文件先备份 |
| 设置 | 应用私有目录中的设置 JSON 文件 | JSON 对象 | 暂无导入导出 | 忽略未知字段；损坏文件先备份 |
| 通知 | 应用私有目录中的通知 JSON 文件 | JSON 数组 | 暂无导入导出 | 只保留近 7 天；损坏文件先备份 |

## 缓存与日志

空 —— 当前没有自定义缓存或业务日志。

## 系统服务 / 计划任务 / 开机自启

空 —— 当前没有服务、计划任务或开机自启。

## 网络监听与端口

空 —— 当前不监听端口。Manifest 预置的网络权限尚未使用。

## 凭据与密钥

空 —— 当前没有账号、令牌或加密密钥。

## 卸载与残留清单

- 卸载时应当删除：应用私有目录中的任务、设置、通知文件，以及临时文件和损坏备份。
- 按设计保留：空 —— 当前没有应用卸载后仍保留的数据。
- 已知残留：暂无。

## 已知限制

- 应用启动不会创建任务、设置或通知文件，首次保存或修改时创建。
- 没有云端备份；卸载或清除应用数据会丢失本地任务、设置和通知。
