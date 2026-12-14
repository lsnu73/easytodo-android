# 木纹桌面与活页纸外观

- 最后校验：2026-12-14
- 状态：开发中

## 1. 业务需求

安卓端保留电脑端 easyTodo 的木纹桌面、暖白活页纸、横格、装订线、打孔、叠页阴影和黄铜色操作区。中央纸左右留白，非中央纸使用完整纸面并按桌面槽位缩放；控件尺寸按桌面窄屏规则缩小。活页纸的红色装订线和三枚打孔整体左移，正文起始边距随之左移，增加每行可用宽度。回收站纸不使用横格和打孔，改为四边带破损缺口的素色纸面。

## 2. 入口与调用链

- 根背景：`MainActivity` 使用 `Modifier.deskBackground()`（`app/src/main/java/com/easytodo/wang/ui/theme/PaperVisuals.kt:deskBackground`）绘制木桌渐变、暖光、暗角、6dp 细纹、96dp 板缝和确定性噪点。
- 主题：`EasyTodoTheme`（`app/src/main/java/com/easytodo/wang/ui/theme/Theme.kt:EasyTodoTheme`）应用桌面色板、衬线标题和 4dp 小圆角。
- 纸张：`PaperSheet`（`app/src/main/java/com/easytodo/wang/ui/theme/PaperVisuals.kt:PaperSheet`）绘制两张衬纸、阴影和主纸；七张主纸使用相同尺寸，由舞台统一缩放。
- 回收站纸面：`DamagedPaperSheet`（`app/src/main/java/com/easytodo/wang/ui/theme/PaperVisuals.kt:DamagedPaperSheet`）不绘制横格、装订线和打孔，使用 `app/src/main/java/com/easytodo/wang/ui/theme/PaperVisuals.kt:damagedPaperPolygon` 按固定种子沿四边生成缺口，裁剪为不规则边缘，再叠加纸面渐变、噪点和 0.5dp 描边；`PaperPileStage` 仅在 `PaperView.TRASH` 选择该纸面。
- 纸面纹理：`Modifier.paperBackground()`（`app/src/main/java/com/easytodo/wang/ui/theme/PaperVisuals.kt:paperBackground`）绘制暖白渐变、横格、装订线、三枚打孔和噪点；装订线横坐标使用 `PaperBindingLineX`（`app/src/main/java/com/easytodo/wang/ui/theme/PaperVisuals.kt:PaperBindingLineX`，30dp），打孔横坐标使用 `PaperPunchHoleX`（`app/src/main/java/com/easytodo/wang/ui/theme/PaperVisuals.kt:PaperPunchHoleX`，13dp）。
- 页眉：`PaperHeader` 支持紧凑布局，编辑纸和当日纸使用 50dp 最小高度、`PaperBindingLineX` 左边距，起始边距由 52dp 调整为 30dp。
- 主纸标题：`PaperView.glyph` 为七张纸提供单字标题；`TaskPaperHeader`（`app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt:TaskPaperHeader`）与 `PaperPreviewHeading` 使用“大号红字 + 右侧标题 + 下方日期或说明”的两列结构。回收站显示“篓 / 已删除 / 30天内可恢复”。
- 日历标题：`CalendarPaper` 保留红色页头和浅色文字，使用大号“历”字，右侧显示“日历”和当前年月；它不是普通任务纸页眉的复用入口。
- 设置外观：`ArchivePaper` 保留四孔、档号签和回形针，新增资料标签、底部条码和关于页专用章；预览档案纸也绘制四孔，并显示资料标签与示意正文线。设置标题使用加粗大字。
- 任务行：`TaskRow` 使用 42dp 最小高度、单行标题、20dp 完成圆和 28dp 删除按钮。
- 状态样式：完成任务标题使用灰色和删除线，完成圆使用桌面绿色，未完成圆使用墨色描边。
- 编辑纸反馈：完成和删除使用“已完成”“已删除”文字印章；删除后等待 800ms 再执行删除，正文红线和元信息虚线保持纸面风格。

## 3. 涉及文件

| 文件 | 角色 | 关键符号 | 依赖与备注 |
|---|---|---|
| `app/src/main/java/com/easytodo/wang/MainActivity.kt` | 根背景宿主 | `MainActivity` | 木纹桌面覆盖整个窗口 |
| `app/src/main/java/com/easytodo/wang/ui/theme/Theme.kt` | 色板、字体和形状 | `EasyTodoColors` | 桌面颜色与衬线标题 |
| `app/src/main/java/com/easytodo/wang/ui/theme/PaperVisuals.kt` | 程序化视觉资源 | `PaperSheet` | 木桌、活页纸、装订线与打孔位置常量、破损素纸、紧凑页眉和控件配色 |
| `app/src/main/java/com/easytodo/wang/ui/PaperPileScreen.kt` | 中央纸、预览纸和任务行 | `SearchResultRow` | 槽位、单字标题、完成圆、删除按钮和空状态 |
| `app/src/main/java/com/easytodo/wang/ui/PaperView.kt` | 七纸标题字形 | `PaperView` | 每张纸的单字标题与筛选映射 |
| `app/src/main/java/com/easytodo/wang/ui/CalendarPaper.kt` | 日历标题 | `CalendarPaper` | 大号“历”字、日历名称、当前年月和 WiFi 按钮 |
| `app/src/main/java/com/easytodo/wang/ui/TaskEditorScreen.kt` | 编辑纸张 | `TaskEditorDraft` | 紧凑表单和纸面控件 |
| `app/src/main/java/com/easytodo/wang/ui/theme/ArchivePaper.kt` | 设置档案纸 | `ArchivePaper` | 牛皮纸、打孔、回形针、资料标签、条码、预览四孔和关于页资料章 |
| `app/src/main/java/com/easytodo/wang/ui/theme/SettingsVisuals.kt` | 设置表单视觉 | `SettingsBrown` | 红色分块标记、延伸横线、方格表单和纸片按钮 |

## 4. 数据流 / 关键流程

1. `MainActivity` 先绘制木纹桌面，再显示 Compose 页面。
2. 纸堆和设置层使用透明背景，保留木纹可见；设置打开时只模糊待办内容层，不模糊标题栏和设置纸。
3. `PaperSheet` 先绘制衬纸和阴影，再绘制主纸纹理与内容。
4. 舞台只改变纸张的位置、旋转和缩放，不修改任务数据。
5. 日间与夜间模式分别使用木桌和纸面配色，任务状态色保持一致。

## 5. 对外接口

- HTTP：无。
- 事件：无。
- 定时任务：无。
- 图片资源：无新增位图文件，纹理由 Compose 在运行时绘制。

## 6. 配置与依赖

- 环境变量：空 —— 外观不读取配置。
- 第三方：空 —— 不访问网络服务，也不引入图片加载库。
- 数据表：空 —— 视觉层不访问任务存储。

## 7. 已知限制与注意事项

- 日历使用红色台历头、双线圈和斜纹空白格；非中央日历纸的预览同样使用台历外观（红色页头、星期行和静态日期格），不使用活页纸横格和打孔；画布使用蓝灰页头、铝框点阵白板和可拖动卡片。
- 尚未移植电脑端的废纸团、污渍、铅笔等桌面装饰。
- 噪点使用 Kotlin 随机数生成器，像素序列与 .NET 随机数生成器不同。

## 8. 业务规则

> 空 —— 本功能暂无专属硬约束。

## 9. 设计理由

- [视觉资源使用程序化绘制](decisions/视觉资源使用程序化绘制.md) —— 木桌、纸张与控件全部程序化绘制，不引入位图资源。
- [回收站纸面改用破损素纸](decisions/回收站纸面改用破损素纸.md) —— 回收站用无横线无打孔的破损纸面与普通活页纸区分。

## 10. 已知坑点

> 空 —— 本功能暂无专属坑点记录。
