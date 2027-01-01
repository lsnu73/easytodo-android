# 本地任务管理

- 最后校验：2027-01-01（@ `main`）
- 状态：开发中

## 1. 业务需求

用户需要在安卓手机上保存任务标题、备注、截止时间、提醒规则、延期提醒和重复规则，并完成、编辑、删除和恢复任务。任务支持一层父子步骤和前置依赖；任务数据只保存在本机，重复任务完成时推进到下一次并另存一条本次完成记录，工作日/节假日规则复用日历功能的节假日数据。启用局域网同步后，本地新增、修改、删除先写入持久化发件箱，再写任务表；同步应用远端结果时不产生发件箱操作。

## 2. 入口与调用链

- 入口：`MainActivity` → `EasyTodoApp` → `TaskViewModel` → `TaskRepository`；页面入口详见 [手机端任务列表与编辑](../手机端任务列表与编辑/README.md)。
- 加载：`TaskRepository.load`（`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:load`）从 `TaskStorage.read` 读取任务，并在 `app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:loadOutboxLocked` 中加载发件箱、在首次升级时把现有任务登记为待发、把发件箱中任务表尚未体现的操作补写回任务表；排序后写入 `StateFlow`。
- 新增：`addTask`（`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:addTask`）校验标题、生成 UUID 和时间戳，连同提醒/重复规则经 `mutate` 持久化后发布状态。
- 编辑：`updateTask`（`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:updateTask`）只更新未删除任务，保留 ID 与创建时间；修改时间或提醒规则时清除延期提醒。
- 完成：`setCompleted`（`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:setCompleted`）对普通任务写入或清空完成时间；重复任务由 `app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:completeTask` 先调用 `RecurrenceCalculator.nextOccurrence` 算出下一时间，再交给 `TaskCompletion.complete`（`app/src/main/java/com/easytodo/wang/data/TaskCompletion.kt:TaskCompletion.complete`）生成两条结果：原任务改写截止时间、清空完成时间与延期提醒并保持活动，本次完成另存一条已完成任务记录，记录沿用本次截止时间与完成时间并清除重复规则、提醒、延期提醒和前置关系。
- 条件完成：`completeTaskIfDueAt`（`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:completeTaskIfDueAt`）只在任务截止时间与系统通知携带的预期值一致时完成，避免旧通知重复操作。
- 延期：`snoozeReminder`（`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:snoozeReminder`）按当前提醒时间加指定分钟；`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:snoozeReminderIfCurrent` 只在预期提醒时间仍一致时写入，重复任务完成后清除延期值。
- 删除：`deleteTask`（`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:deleteTask`）软删除任务并级联软删除直接步骤；`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:restoreTask` 清除删除时间并级联恢复步骤。`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:deleteTaskWithFollowingSteps` 在一次写入中软删除当前任务、同父级后续步骤和沿前置链可达的后置任务。
- 重复删除：`skipOccurrence`（`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:skipOccurrence`）只把截止时间推进到下一次发生并清除延期提醒，重复规则保留；`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:stopRecurrence` 保留当前截止时间，把重复规则清为 `NONE`。
- 关系：`addPrerequisite`（`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:addPrerequisite`）和 `app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:removePrerequisite` 用于逐条追加或删除前置关系；重复追加会去重，不覆盖其他前置。`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:setPrerequisites` 和 `app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:setParent` 校验循环、缺失任务和父任务后串行写盘；规则详见 [分步任务与依赖](../分步任务与依赖/README.md)。
- AI 写入：`addGeneratedTasks`（`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:addGeneratedTasks`）把草稿临时 ID 映射为真实 UUID，在一次写入中保存主任务、一层步骤和草稿声明的前置关系。
- 清空回收站：`emptyTrash`（`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:emptyTrash`）从存储中移除所有已删除任务。
- 同步写入：远端结果通过 `applySyncResponse`（`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:applySyncResponse`）应用：`resetRequired` 时用主机集合替换本地并叠回未发送的发件箱操作，否则按 `updatedAt` 做记录级 LWW；保留远端 `updatedAtMillis` 与删除标记，不产生新的发件箱操作。发件箱读取与确认见 `app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:pendingOperations` 和 `app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:acknowledgeOperations`；详见 [局域网同步](../局域网同步/README.md)。
- 本地写入顺序：`mutate`（`app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:mutate`）先比较新旧任务，由 `app/src/main/java/com/easytodo/wang/data/TaskRepository.kt:enqueueLocalChanges` 写 sync-outbox.json，成功后再写任务表；发件箱写失败时任务表不变。
- 查询：`TaskQueries.filterTasks`（`app/src/main/java/com/easytodo/wang/data/TaskQueries.kt:filterTasks`）按今天、明天、近 7 天、未定时、已完成、回收站和关键词筛选；日期视图会展开重复任务的未来实例。`app/src/main/java/com/easytodo/wang/data/TaskQueries.kt:overdueTasks` 取出更早日期未完成且当前步骤可执行的逾期任务，`app/src/main/java/com/easytodo/wang/data/TaskQueries.kt:dayPaperTasks` 在选中今天时把逾期任务并入当日纸并按任务 ID 去重。`TaskQueries.pastCalendarTasksByDay`（`app/src/main/java/com/easytodo/wang/data/TaskQueries.kt:pastCalendarTasksByDay`）取结束日期与昨天中的较早者，逐日调用 `tasksOnDate` 返回过去日期的任务集合，包含已完成任务和重复实例，跳过已删除任务，区间没有过去日期时返回空表。
- 完成日期归属：`TaskQueries.completedOn`（`app/src/main/java/com/easytodo/wang/data/TaskQueries.kt:completedOn`）对有截止时间的任务按截止日期判断，对未定时任务按完成日期判断；`tasksOnDate` 使用同一规则生成当日已完成记录。
- 日历范围：`TaskQueries.expandCalendarTasks`（`app/src/main/java/com/easytodo/wang/data/TaskQueries.kt:expandCalendarTasks`）按日期区间生成虚拟实例，不修改原始任务记录。
- 失败路径：空白标题抛出 `IllegalArgumentException`；损坏 JSON 会备份并返回空列表；写入失败不会更新 `StateFlow`。

## 3. 涉及文件

| 文件 | 角色 | 关键符号 | 依赖与备注 |
|---|---|---|
| `app/src/main/java/com/easytodo/wang/data/TodoTask.kt` | 任务模型 | `ReminderMode` | 标题、备注、截止时间、提醒、延期、重复、父子与前置关系 |
| `app/src/main/java/com/easytodo/wang/data/TaskRepository.kt` | 状态与写入编排 | `TaskRepository` | `Mutex` 保证串行修改，先写发件箱再写任务表，重复推进、跳过实例、终止重复、条件完成/延期、级联删除/恢复、删除当前及后续步骤、AI 批量写入和同步结果应用 |
| `app/src/main/java/com/easytodo/wang/data/TaskOutbox.kt` | 发件箱模型与持久化 | `TaskOutboxOperation` | 操作 ID、完整任务快照、入队时间，JSON 原子读写 |
| `app/src/main/java/com/easytodo/wang/data/TaskRelations.kt` | 关系纯函数 | `TaskRelations` | 阻塞判断、步骤族、循环与时间冲突校验 |
| `app/src/main/java/com/easytodo/wang/data/AiTaskDraft.kt` | AI 写入草稿 | `AiTaskDraft` | 临时 ID 关联主任务、一层步骤和前置任务 |
| `app/src/main/java/com/easytodo/wang/data/TaskStorage.kt` | JSON 持久化 | `TaskStorage` | 临时文件同步后替换正式文件 |
| `app/src/main/java/com/easytodo/wang/data/TaskQueries.kt` | 筛选、排序与重复展开 | `TaskFilter` | 日期视图返回带实例时间的任务副本；提供逾期任务、当日纸任务合并和过去日历任务集合 |
| `app/src/main/java/com/easytodo/wang/data/RecurrenceCalculator.kt` | 重复规则纯函数 | `WeekendHolidayCalendar` | 下一次发生、指定日匹配和区间展开 |
| `app/src/main/java/com/easytodo/wang/data/TaskCompletion.kt` | 完成结果纯函数 | `TaskCompletion.complete` | 普通任务就地写完成时间；重复任务返回推进后的任务与本次完成记录，记录清空重复规则、提醒、延期提醒和前置关系 |
| `app/src/main/java/com/easytodo/wang/data/TaskListPresentation.kt` | 列表展示与任务芯片 | `TaskChip` | 分组、逾期拆分、阻塞过滤、芯片类型和紧凑标签纯函数 |
| `app/src/main/java/com/easytodo/wang/data/holiday/HolidayCalendar.kt` | 工作日/节假日判定 | `HolidayKind` | 通过 `HolidayCalendar` 接口注入 Repository 与查询层 |

## 4. 数据流 / 关键流程

1. 调用方触发新增、编辑、完成或删除。
2. Repository 在 `Mutex` 中生成新的完整任务列表。
3. 完成重复任务时，`RecurrenceCalculator` 根据规则和节假日日历计算下一时间，原任务回到活动状态并清除延期提醒；`TaskCompletion.complete` 同时把本次完成写成一条独立的已完成任务，因此一次完成会产出两条记录。
4. 删除未完成的重复任务时，界面先让用户选择范围：仅删本次调用 `skipOccurrence` 推进实例；仅删未来调用 `stopRecurrence` 清除重复规则并保留当前任务；全部删除调用 `deleteTask`。
5. 启用同步时，`TaskRepository` 先把变化任务写入发件箱，再调用 `JsonTaskStorage.write` 写任务表；发件箱写入失败时任务表保持不变。
6. `JsonTaskStorage.write` 先写临时文件，刷新文件描述符，再尝试原子替换正式任务文件。
7. 持久化成功后，Repository 更新 `StateFlow`，查询层从最新列表计算视图。
8. 今天、明天、近 7 天和日历按日期展开重复实例；列表 key 使用 `id + dueAtMillis` 区分同一任务的多个实例。
9. 已完成任务按截止日期或未定时任务的完成日期归组，历史完成记录可从对应当日纸查看。
10. 同步应用远端结果时走 `applySyncResponse`，不写发件箱；发送成功后只确认本次发送的操作 ID。

## 5. 对外接口

- HTTP：无；节假日网络请求由日历功能负责，本功能只消费工作日判定接口。
- 事件：无。
- 定时任务：无。
- 进程内接口：`TaskRepository.tasks`、各挂起操作函数、`TaskQueries` 纯函数和 `RecurrenceCalculator`。

## 6. 配置与依赖

- 环境变量：空 —— 当前版本不读取环境变量。
- 第三方：空 —— 本功能不直接访问网络服务。
- 数据表：空 —— 使用应用私有目录中的 JSON 文件。

## 7. 已知限制与注意事项

- 重复任务采用滚动实例模型，完成当前实例会直接改写原任务的截止时间，同时另存一条本次完成记录；删除范围由界面选择，Repository 不保存每次删除的范围记录。
- 完成记录是普通已完成任务，会出现在已完成筛选、搜索结果和画布选卡列表，并随发件箱同步到主机；例如每天重复的任务每完成一天就多一条记录。
- 工作日/节假日重复依赖日历缓存；离线时使用内置 2026/2027 数据或周末降级。
- 只支持一层父子步骤；前置关系可以形成有向无环图。
- JSON 文件适合当前小规模本地数据；数据量或同步需求增长时需重新评估存储方案。
- 界面已接入，本轮只验证编译，未在设备上验证交互。

## 8. 业务规则

- [INV-001](../../invariants.md) —— 任务标题去首尾空格后不得为空，空标题直接拒绝。
- [INV-002](../../invariants.md) —— 所有任务修改在 `Mutex` 内串行，持久化成功后才发布状态。
- [INV-003](../../invariants.md) —— 普通删除只软删除，只有清空回收站才永久移除。
- [INV-021](../../invariants.md) —— 启用同步时先写发件箱再写任务表，启动用发件箱补写任务表。
- [INV-028](../../invariants.md) —— 未完成重复任务删除必须先选范围，再分别推进、终止或整条删除。
- [INV-040](../../invariants.md) —— 完成重复任务时推进实例并另存一条完成记录，只推进不留记录视为未完成。

## 9. 设计理由

- [首版使用JSON文件存储](decisions/首版使用JSON文件存储.md) —— 首版用 JSON 文件 + 原子替换保存任务，不引入数据库。
- [重复任务完成另存完成记录](decisions/重复任务完成另存完成记录.md) —— 本次完成写成独立的已完成任务，复用现有归组与同步规则，不新增任务字段和第二套数据源。
- [安卓同步改为发件箱确认模型](../局域网同步/decisions/安卓同步改为发件箱确认模型.md) —— 本地变化先入发件箱、按操作确认，远端结果不写发件箱。

## 10. 已知坑点

> 空 —— 本功能暂无专属坑点记录。
