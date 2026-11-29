# 文件 → 功能 反查表

> 只收录有业务含义的源文件。自动生成文件、测试、构建脚本、纯配置不在此列。
> 表格是唯一数据源；目录树由 project-atlas-write 的 render-file-map-tree.sh 生成，不要手改。
> 树只包含表格登记的文件与路径上的中间目录，不是全量目录树。
> 一个文件只登记一行；主归属放第二列，其余放第三列。
> 功能文档名用中文，链接必须与实际文件名一致；单元格内避免半角 |，需要时用全角 ｜。

## 按目录浏览

<!-- file-tree:start -->
```text
app/
└── src/
    └── main/
        └── java/
            └── com/
                └── easytodo/
                    └── wang/
                        ├── EasyTodoApplication.kt — [手机端任务列表与编辑] 提供本地 Repository（次：本地任务管理）
                        ├── MainActivity.kt — [手机端任务列表与编辑] 创建 ViewModel 和根页面
                        ├── data/
                        │   ├── AppNotification.kt — [通知中心] 通知类型、动作和来源键
                        │   ├── AppSettings.kt — [设置资料卷] 即时通知与动画档位
                        │   ├── NotificationRepository.kt — [通知中心] 去重、已读、7 天清理和串行写入
                        │   ├── NotificationStorage.kt — [通知中心] 通知 JSON 持久化
                        │   ├── SettingsRepository.kt — [设置资料卷] 设置状态与串行更新
                        │   ├── SettingsStorage.kt — [设置资料卷] 设置 JSON 持久化
                        │   ├── TaskQueries.kt — [本地任务管理] 筛选、搜索与排序
                        │   ├── TaskRepository.kt — [本地任务管理] 状态发布与串行写入
                        │   ├── TaskStorage.kt — [本地任务管理] JSON 文件持久化与损坏备份
                        │   ├── TodoTask.kt — [本地任务管理] 任务字段与状态判断
                        │   └── time/
                        │       └── NaturalTimeParser.kt — [中文时间解析] 中文日期、时刻、提醒和重复词规则（次：手机端任务列表与编辑）
                        └── ui/
                            ├── CalendarPaper.kt — [日历视图] 月视图、翻月、日期格和任务点（次：纸堆舞台与窄屏排列）
                            ├── NotificationCenterScreen.kt — [通知中心] 信封列表、筛选和信纸
                            ├── NotificationViewModel.kt — [通知中心] 任务扫描、未读统计和动作
                            ├── PaperMotion.kt — [纸堆舞台与窄屏排列] 纸张动画时长与缓动曲线
                            ├── PaperPileScreen.kt — [纸堆舞台与窄屏排列] 七纸槽位、移动动画、任务行、当日纸和级联关闭（次：手机端任务列表与编辑、日历视图）
                            ├── PaperView.kt — [纸堆舞台与窄屏排列] 七纸顺序与筛选映射
                            ├── SettingsScreen.kt — [设置资料卷] 四卷档案纸、表单和预览纸
                            ├── SettingsViewModel.kt — [设置资料卷] 设置加载、更新和发布
                            ├── TaskEditorScreen.kt — [手机端任务列表与编辑] 级联编辑纸、中文解析提示和时间选择（次：中文时间解析）
                            ├── TaskScreens.kt — [纸堆舞台与窄屏排列] 管理纸堆、设置、通知和编辑纸状态（次：手机端任务列表与编辑）
                            ├── TaskViewModel.kt — [纸堆舞台与窄屏排列] 合并纸张、任务、数量和搜索状态（次：本地任务管理）
                            └── theme/
                                ├── ArchivePaper.kt — [设置资料卷] 牛皮纸、四孔、档号和回形针（次：木纹桌面与活页纸外观）
                                ├── PaperVisuals.kt — [木纹桌面与活页纸外观] 程序化木桌、活页纸、紧凑页眉和控件配色（次：手机端任务列表与编辑）
                                └── Theme.kt — [手机端任务列表与编辑] 色板、字体和形状（次：木纹桌面与活页纸外观）
```
<!-- file-tree:end -->

## 文件 → 功能 反查表（唯一数据源）

| 文件 | 主归属功能 | 次要归属 | 说明 |
|---|---|---|---|
| `app/src/main/java/com/easytodo/wang/data/TodoTask.kt` | [本地任务管理](features/本地任务管理.md) | — | 任务字段与状态判断 |
| `app/src/main/java/com/easytodo/wang/data/TaskRepository.kt` | [本地任务管理](features/本地任务管理.md) | — | 状态发布与串行写入 |
| `app/src/main/java/com/easytodo/wang/data/TaskStorage.kt` | [本地任务管理](features/本地任务管理.md) | — | JSON 文件持久化与损坏备份 |
| `app/src/main/java/com/easytodo/wang/data/TaskQueries.kt` | [本地任务管理](features/本地任务管理.md) | — | 筛选、搜索与排序 |
| `app/src/main/java/com/easytodo/wang/data/AppSettings.kt` | [设置资料卷](features/设置资料卷.md) | — | 即时通知与动画档位 |
| `app/src/main/java/com/easytodo/wang/data/AppNotification.kt` | [通知中心](features/通知中心.md) | — | 通知类型、动作和来源键 |
| `app/src/main/java/com/easytodo/wang/data/NotificationRepository.kt` | [通知中心](features/通知中心.md) | — | 去重、已读、7 天清理和串行写入 |
| `app/src/main/java/com/easytodo/wang/data/NotificationStorage.kt` | [通知中心](features/通知中心.md) | — | 通知 JSON 持久化 |
| `app/src/main/java/com/easytodo/wang/data/SettingsRepository.kt` | [设置资料卷](features/设置资料卷.md) | — | 设置状态与串行更新 |
| `app/src/main/java/com/easytodo/wang/data/SettingsStorage.kt` | [设置资料卷](features/设置资料卷.md) | — | 设置 JSON 持久化 |
| `app/src/main/java/com/easytodo/wang/EasyTodoApplication.kt` | [手机端任务列表与编辑](features/手机端任务列表与编辑.md) | 本地任务管理 | 提供本地 Repository |
| `app/src/main/java/com/easytodo/wang/MainActivity.kt` | [手机端任务列表与编辑](features/手机端任务列表与编辑.md) | — | 创建 ViewModel 和根页面 |
| `app/src/main/java/com/easytodo/wang/ui/TaskViewModel.kt` | [纸堆舞台与窄屏排列](features/纸堆舞台与窄屏排列.md) | 本地任务管理 | 合并纸张、任务、数量和搜索状态 |
| `app/src/main/java/com/easytodo/wang/ui/TaskScreens.kt` | [纸堆舞台与窄屏排列](features/纸堆舞台与窄屏排列.md) | 手机端任务列表与编辑 | 管理纸堆、设置、通知和编辑纸状态 |
| `app/src/main/java/com/easytodo/wang/ui/PaperView.kt` | [纸堆舞台与窄屏排列](features/纸堆舞台与窄屏排列.md) | — | 七纸顺序与筛选映射 |
| `app/src/main/java/com/easytodo/wang/ui/SettingsViewModel.kt` | [设置资料卷](features/设置资料卷.md) | — | 设置加载、更新和发布 |
| `app/src/main/java/com/easytodo/wang/ui/SettingsScreen.kt` | [设置资料卷](features/设置资料卷.md) | — | 四卷档案纸、表单和预览纸 |
| `app/src/main/java/com/easytodo/wang/ui/NotificationViewModel.kt` | [通知中心](features/通知中心.md) | — | 任务扫描、未读统计和动作 |
| `app/src/main/java/com/easytodo/wang/ui/NotificationCenterScreen.kt` | [通知中心](features/通知中心.md) | — | 信封列表、筛选和信纸 |
| `app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt` | [纸堆舞台与窄屏排列](features/纸堆舞台与窄屏排列.md) | 手机端任务列表与编辑、日历视图 | 七纸槽位、移动动画、任务行、当日纸和级联关闭 |
| `app/src/main/java/com/easytodo/wang/ui/PaperMotion.kt` | [纸堆舞台与窄屏排列](features/纸堆舞台与窄屏排列.md) | — | 纸张动画时长与缓动曲线 |
| `app/src/main/java/com/easytodo/wang/ui/CalendarPaper.kt` | [日历视图](features/日历视图.md) | 纸堆舞台与窄屏排列 | 月视图、翻月、日期格和任务点 |
| `app/src/main/java/com/easytodo/wang/ui/TaskEditorScreen.kt` | [手机端任务列表与编辑](features/手机端任务列表与编辑.md) | 中文时间解析 | 级联编辑纸、中文解析提示和时间选择 |
| `app/src/main/java/com/easytodo/wang/data/time/NaturalTimeParser.kt` | [中文时间解析](features/中文时间解析.md) | 手机端任务列表与编辑 | 中文日期、时刻、提醒和重复词规则 |
| `app/src/main/java/com/easytodo/wang/ui/theme/Theme.kt` | [手机端任务列表与编辑](features/手机端任务列表与编辑.md) | 木纹桌面与活页纸外观 | 色板、字体和形状 |
| `app/src/main/java/com/easytodo/wang/ui/theme/PaperVisuals.kt` | [木纹桌面与活页纸外观](features/木纹桌面与活页纸外观.md) | 手机端任务列表与编辑 | 程序化木桌、活页纸、紧凑页眉和控件配色 |
| `app/src/main/java/com/easytodo/wang/ui/theme/ArchivePaper.kt` | [设置资料卷](features/设置资料卷.md) | 木纹桌面与活页纸外观 | 牛皮纸、四孔、档号和回形针 |
