package com.easytodo.wang.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.easytodo.wang.data.AnimationMode
import com.easytodo.wang.data.CanvasLayoutStore
import com.easytodo.wang.data.RecurrenceRule
import com.easytodo.wang.data.ReminderRule
import com.easytodo.wang.data.TaskRelations
import com.easytodo.wang.data.TodoTask
import com.easytodo.wang.data.holiday.HolidayCalendar
import com.easytodo.wang.ui.theme.DamagedPaperSheet
import com.easytodo.wang.ui.theme.EasyTodoColors
import com.easytodo.wang.ui.theme.PaperHeader
import com.easytodo.wang.ui.theme.PaperBindingLineX
import com.easytodo.wang.ui.theme.PaperSheet
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val TopBarActionSize = 36.dp
private val TrashContentStart = 14.dp
private const val MobileCascadeLeft = 0.12f
private const val MobileCascadeWidth = 1f - MobileCascadeLeft
private const val MobileCascadePreviousLeft = 0.02f
private const val MobileCascadeRootOffset = 0.10f
private const val MobileCascadeRootDeepOffset = 0.30f

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaperPileScreen(
    state: TaskUiState,
    animationMode: AnimationMode,
    backgroundObscured: Boolean = false,
    editorOpen: Boolean,
    editorTask: TodoTask?,
    onView: (PaperView) -> Unit,
    onQuery: (String) -> Unit,
    onToggle: (TodoTask) -> Unit,
    onDelete: (TodoTask) -> Unit,
    onDeleteFollowingSteps: (TodoTask) -> Unit = {},
    onDeleteScoped: (TodoTask, RecurrenceDeleteScope) -> Unit = { _, _ -> },
    onRestore: (TodoTask) -> Unit,
    onEmptyTrash: () -> Unit,
    onEdit: (TodoTask) -> Unit,
    onEditDetails: (TodoTask) -> Unit = onEdit,
    timelineTask: TodoTask? = null,
    onTimelineEdit: (TodoTask) -> Unit = onEdit,
    onTimelineDismiss: () -> Unit = {},
    onAdd: () -> Unit,
    onEditorSave: (String, String, Long?, ReminderRule, RecurrenceRule) -> Unit,
    onEditorDelete: (TodoTask) -> Unit,
    onEditorDeleteFollowingSteps: (TodoTask) -> Unit = {},
    onEditorDeleteScoped: (TodoTask, RecurrenceDeleteScope) -> Unit = { _, _ -> },
    onEditorDismiss: () -> Unit,
    onStepTimeChange: (TodoTask, Long?) -> Unit = { _, _ -> },
    onSettings: () -> Unit,
    onNotifications: () -> Unit,
    onSyncNow: () -> Unit = {},
    syncMessage: String? = null,
    onSyncMessageConsumed: () -> Unit = {},
    unreadCount: Int,
    aiGenerating: Boolean = false,
    aiPrivacyConfirmed: Boolean = false,
    onConfirmAiPrivacy: () -> Unit = {},
    onAiGenerate: (String, String) -> Unit = { _, _ -> },
    onOpenAiSettings: () -> Unit = {},
    aiMessage: String? = null,
    onAiMessageConsumed: () -> Unit = {},
    holidayCalendar: HolidayCalendar? = null,
    canvasLayoutStore: CanvasLayoutStore? = null,
    onCanvasAddTask: (String, (TodoTask) -> Unit) -> Unit = { _, _ -> },
    onCanvasConnect: (String, String) -> Unit = { _, _ -> },
    onCanvasDisconnect: (String, String?, String?) -> Unit = { _, _, _ -> },
    onCanvasRemove: (String, Set<String>) -> Unit = { _, _ -> },
    onSettingsSection: (SettingsSection) -> Unit = {},
    settingsContent: (@Composable () -> Unit)? = null,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var showEmptyTrashDialog by remember { mutableStateOf(false) }
    var searchExpanded by remember { mutableStateOf(false) }
    var selectedSearchIndex by remember { mutableStateOf(0) }
    val searchResults = remember(state.allTasks, state.query, backgroundObscured) {
        buildSearchResults(state.allTasks, state.query, backgroundObscured)
    }
    LaunchedEffect(state.query, backgroundObscured) { selectedSearchIndex = 0 }
    aiMessage?.let { message ->
        LaunchedEffect(message) {
            val result = snackbarHostState.showTimedSnackbar(message, actionLabel = if (!message.contains("AI 已")) "AI 设置" else null)
            if (result == SnackbarResult.ActionPerformed) onOpenAiSettings()
            onAiMessageConsumed()
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(TopBarActionSize)
                            .background(Color(0x59000000), RoundedCornerShape(4.dp))
                            .border(1.dp, EasyTodoColors.Brass, RoundedCornerShape(4.dp))
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Default.Search,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = EasyTodoColors.BrassLight,
                            )
                            Box(
                                modifier = Modifier.padding(start = 8.dp).weight(1f),
                            ) {
                                BasicTextField(
                                    value = state.query,
                                    onValueChange = {
                                        onQuery(it)
                                        if (it.isNotBlank()) searchExpanded = true
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                        .onFocusChanged { if (it.isFocused) searchExpanded = true }
                                        .testTag("paper-search"),
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        color = EasyTodoColors.PaperText,
                                    ),
                                    cursorBrush = SolidColor(EasyTodoColors.BrassLight),
                                )
                                if (state.query.isEmpty()) {
                                    Text(
                                        if (backgroundObscured) "搜索设置项…" else "搜索待办…",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = EasyTodoColors.PaperText.copy(alpha = 0.6f),
                                    )
                                }
                            }
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = onSyncNow,
                        modifier = Modifier.size(TopBarActionSize).testTag("sync-button"),
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "立即同步", modifier = Modifier.size(19.dp), tint = EasyTodoColors.BrassLight)
                    }
                    Box {
                        IconButton(
                            onClick = onNotifications,
                            modifier = Modifier.size(TopBarActionSize),
                        ) {
                            Icon(Icons.Default.Notifications, contentDescription = "通知", modifier = Modifier.size(19.dp), tint = EasyTodoColors.BrassLight)
                        }
                        if (unreadCount > 0) {
                            Text(
                                text = if (unreadCount > 9) "9+" else unreadCount.toString(),
                                modifier = Modifier.align(Alignment.TopEnd).padding(2.dp)
                                    .background(EasyTodoColors.Red, CircleShape).padding(horizontal = 3.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                            )
                        }
                    }
                    IconButton(onClick = onSettings, modifier = Modifier.size(TopBarActionSize).testTag("settings-button")) {
                        Icon(Icons.Default.Settings, contentDescription = "设置", modifier = Modifier.size(19.dp), tint = EasyTodoColors.BrassLight)
                    }
                },
                colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xE0301F0D),
                    titleContentColor = EasyTodoColors.PaperText,
                    actionIconContentColor = EasyTodoColors.BrassLight,
                ),
            )
        },
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.testTag("snackbar-host"),
                snackbar = { data -> GhostSnackbar(data) }
            )
        },
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            Box(
                modifier = Modifier.fillMaxSize()
                    .then(if (backgroundObscured) Modifier.blur(5.dp) else Modifier)
                    .testTag("settings-blurred-background"),
            ) {
                PaperPileStage(
                    state = state,
                    animationMode = animationMode,
                    editorOpen = editorOpen,
                    editorTask = editorTask,
                    timelineTask = timelineTask,
                    onEditDetails = onEditDetails,
                    onTimelineEdit = onTimelineEdit,
                    onTimelineDismiss = onTimelineDismiss,
                    aiGenerating = aiGenerating,
                    aiPrivacyConfirmed = aiPrivacyConfirmed,
                    onConfirmAiPrivacy = onConfirmAiPrivacy,
                    onAiGenerate = onAiGenerate,
                    modifier = Modifier.fillMaxSize(),
                    onView = onView,
                    onToggle = onToggle,
                    onDelete = onDelete,
                    onDeleteFollowingSteps = onDeleteFollowingSteps,
                    onDeleteScoped = onDeleteScoped,
                    onRestore = onRestore,
                    onEdit = onEdit,
                    onAdd = onAdd,
                    onEditorSave = onEditorSave,
                    onEditorDelete = onEditorDelete,
                    onEditorDeleteFollowingSteps = onEditorDeleteFollowingSteps,
                    onEditorDeleteScoped = onEditorDeleteScoped,
                    onEditorDismiss = onEditorDismiss,
                    onStepTimeChange = onStepTimeChange,
                    onUndoDelete = { task ->
                        coroutineScope.launch {
                            val result = snackbarHostState.showTimedSnackbar("已移到回收站", actionLabel = "撤销")
                            if (result == SnackbarResult.ActionPerformed) onRestore(task)
                        }
                    },
                    onMessage = { message -> coroutineScope.launch { snackbarHostState.showTimedSnackbar(message) } },
                    holidayCalendar = holidayCalendar,
                    canvasLayoutStore = canvasLayoutStore,
                    onCanvasAddTask = onCanvasAddTask,
                    onCanvasConnect = onCanvasConnect,
                    onCanvasDisconnect = onCanvasDisconnect,
                    onCanvasRemove = onCanvasRemove,
                    onRequestEmptyTrash = { showEmptyTrashDialog = true },
                )
            }
            if (backgroundObscured) {
                Box(
                    modifier = Modifier.fillMaxSize().testTag("settings-backdrop"),
                ) {
                    settingsContent?.invoke()
                }
            }
            if (searchExpanded && state.query.isNotBlank()) {
                Box(
                    modifier = Modifier.fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures(onTap = { searchExpanded = false })
                        }
                        .zIndex(90f),
                )
                SearchResultsDropdown(
                    results = searchResults,
                    selectedIndex = selectedSearchIndex,
                    onSelect = { index ->
                        val result = searchResults.getOrNull(index)
                        when {
                            result?.task != null -> {
                                onView(result.task.searchPaper())
                                onEdit(result.task)
                            }
                            result?.section != null -> onSettingsSection(result.section)
                        }
                        onQuery("")
                        searchExpanded = false
                    },
                    modifier = Modifier.align(Alignment.TopCenter).padding(horizontal = 12.dp, vertical = 6.dp)
                        .fillMaxWidth().zIndex(100f),
                )
            }
            syncMessage?.let { message ->
                SettingsToast(message)
                LaunchedEffect(message) {
                    delay(FeedbackSnackbarMillis)
                    onSyncMessageConsumed()
                }
            }
        }
    }

    if (showEmptyTrashDialog) {
        PaperConfirmDialog(
            title = ConfirmDialogCopy.EmptyTrashTitle,
            message = ConfirmDialogCopy.EmptyTrashMessage,
            actions = listOf(
                PaperDialogAction(
                    label = ConfirmDialogCopy.EmptyTrashConfirm,
                    primary = true,
                    onClick = { onEmptyTrash(); showEmptyTrashDialog = false },
                ),
                PaperDialogAction(
                    label = ConfirmDialogCopy.Cancel,
                    onClick = { showEmptyTrashDialog = false },
                ),
            ),
            onDismiss = { showEmptyTrashDialog = false },
        )
    }
}

private data class SearchResultRow(
    val group: String,
    val title: String,
    val detail: String,
    val task: TodoTask? = null,
    val section: SettingsSection? = null,
)

private val SettingsSearchEntries = mapOf(
    SettingsSection.AI to listOf(
        "添加模型厂商",
        "模型厂商",
        "Base URL",
        "API Key",
        "获取模型列表",
        "自定义参数",
        "思考强度",
        "高级设置",
        "重新加载配置文件",
    ),
    SettingsSection.PERMISSIONS to listOf("通知", "即时弹出", "通知权限", "精确提醒", "最近任务", "最近任务隐藏", "隐藏最近任务", "电池优化", "省电", "自启动", "后台运行"),
    SettingsSection.ABOUT to listOf("纸张过渡", "版本"),
)

private fun buildSearchResults(
    tasks: List<TodoTask>,
    query: String,
    settingsMode: Boolean,
): List<SearchResultRow> {
    val keyword = query.trim()
    if (keyword.isEmpty()) return emptyList()
    if (settingsMode) {
        return SettingsSection.entries.flatMap { section ->
            val entries = SettingsSearchEntries[section].orEmpty()
            val matches = if (section.title.contains(keyword, ignoreCase = true)) entries else entries.filter {
                it.contains(keyword, ignoreCase = true)
            }
            matches.map { SearchResultRow(section.title, it, section.title, section = section) }
        }.take(8)
    }
    val zoneId = java.time.ZoneId.systemDefault()
    return tasks.filter { !it.isDeleted && it.title.contains(keyword, ignoreCase = true) }.take(8).map { task ->
        val detail = task.dueAtMillis?.let {
            java.time.Instant.ofEpochMilli(it).atZone(zoneId)
                .format(DateTimeFormatter.ofPattern("M/d HH:mm"))
        } ?: "未定时"
        SearchResultRow(task.searchPaper().title, task.title, detail, task = task)
    }
}

private fun TodoTask.searchPaper(): PaperView {
    val zoneId = java.time.ZoneId.systemDefault()
    val today = LocalDate.now(zoneId)
    val date = dueAtMillis?.let { java.time.Instant.ofEpochMilli(it).atZone(zoneId).toLocalDate() }
    return when (date) {
        null -> PaperView.UNDATED
        today -> PaperView.TODAY
        today.plusDays(1) -> PaperView.TOMORROW
        else -> if (date > today.plusDays(1) && date < today.plusDays(7)) PaperView.WEEK else PaperView.CALENDAR
    }
}

@Composable
private fun SearchResultsDropdown(
    results: List<SearchResultRow>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .background(EasyTodoColors.Paper, RoundedCornerShape(8.dp))
            .border(1.dp, EasyTodoColors.Brass, RoundedCornerShape(8.dp)),
    ) {
        if (results.isEmpty()) {
            Text(
                text = "无匹配结果",
                modifier = Modifier.padding(16.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = EasyTodoColors.Ink3,
            )
        } else {
            LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                itemsIndexed(results) { index, result ->
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .background(if (index == selectedIndex) EasyTodoColors.Brass.copy(alpha = 0.22f) else Color.Transparent)
                            .clickable { onSelect(index) }
                            .testTag("search-result-$index")
                            .padding(horizontal = 10.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier.background(EasyTodoColors.Brass.copy(alpha = 0.18f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                        ) {
                            Text(result.group, style = MaterialTheme.typography.labelSmall, color = EasyTodoColors.Ink2)
                        }
                        Text(
                            text = result.title,
                            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = EasyTodoColors.Ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(result.detail, style = MaterialTheme.typography.labelSmall, color = EasyTodoColors.Ink3)
                    }
                }
            }
        }
    }
}

@Composable
private fun PaperPileStage(
    state: TaskUiState,
    animationMode: AnimationMode,
    editorOpen: Boolean,
    editorTask: TodoTask?,
    timelineTask: TodoTask?,
    onEditDetails: (TodoTask) -> Unit,
    onTimelineEdit: (TodoTask) -> Unit,
    onTimelineDismiss: () -> Unit,
    aiGenerating: Boolean,
    aiPrivacyConfirmed: Boolean,
    onConfirmAiPrivacy: () -> Unit,
    onAiGenerate: (String, String) -> Unit,
    modifier: Modifier = Modifier,
    onView: (PaperView) -> Unit,
    onToggle: (TodoTask) -> Unit,
    onDelete: (TodoTask) -> Unit,
    onDeleteFollowingSteps: (TodoTask) -> Unit = {},
    onDeleteScoped: (TodoTask, RecurrenceDeleteScope) -> Unit = { _, _ -> },
    onRestore: (TodoTask) -> Unit,
    onEdit: (TodoTask) -> Unit,
    onAdd: () -> Unit,
    onEditorSave: (String, String, Long?, ReminderRule, RecurrenceRule) -> Unit,
    onEditorDelete: (TodoTask) -> Unit,
    onEditorDeleteFollowingSteps: (TodoTask) -> Unit = {},
    onEditorDeleteScoped: (TodoTask, RecurrenceDeleteScope) -> Unit = { _, _ -> },
    onEditorDismiss: () -> Unit,
    onStepTimeChange: (TodoTask, Long?) -> Unit = { _, _ -> },
    onUndoDelete: (TodoTask) -> Unit,
    onMessage: (String) -> Unit,
    holidayCalendar: HolidayCalendar?,
    canvasLayoutStore: CanvasLayoutStore?,
    onCanvasAddTask: (String, (TodoTask) -> Unit) -> Unit,
    onCanvasConnect: (String, String) -> Unit,
    onCanvasDisconnect: (String, String?, String?) -> Unit,
    onCanvasRemove: (String, Set<String>) -> Unit,
    onRequestEmptyTrash: () -> Unit = {},
) {
    var selectedDate by remember { mutableStateOf<LocalDate?>(null) }
    var canvasCardCount by remember { mutableStateOf(0) }
    var timelineCanvasMode by remember(timelineTask?.id) { mutableStateOf(false) }
    var previousView by remember { mutableStateOf(state.view) }
    var previousEditorTaskId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(canvasLayoutStore, state.allTasks.map { it.id to it.isDeleted }) {
        if (canvasLayoutStore != null) {
            val activeIds = state.allTasks.filterNot { it.isDeleted }.map { it.id }.toSet()
            canvasCardCount = canvasLayoutStore.load().cards.keys.count { it in activeIds }
        }
    }
    val queryHolidayCalendar = holidayCalendar?.let {
        com.easytodo.wang.data.HolidayCalendar { date -> it.isWorkday(date) }
    } ?: com.easytodo.wang.data.WeekendHolidayCalendar
    val dayTasks = selectedDate?.let { date ->
        com.easytodo.wang.data.TaskQueries.dayPaperTasks(
            tasks = state.allTasks,
            date = date,
            query = state.query,
            holidayCalendar = queryHolidayCalendar,
        )
    }.orEmpty()
    val daySelected = state.view == PaperView.CALENDAR && selectedDate != null && dayTasks.isNotEmpty()
    val dayVisible = daySelected && !editorOpen && timelineTask == null
    val paperCount = (if (daySelected) 1 else 0) + (if (timelineTask != null) 1 else 0) + (if (editorOpen) 1 else 0)
    val duration = paperMotionDuration(animationMode)
    val editorFollowingSteps = remember(editorTask?.id, state.allTasks) {
        val byId = state.allTasks.associateBy { it.id }
        editorTask
            ?.let { task -> TaskRelations.followingSteps(task, state.allTasks).mapNotNull(byId::get) }
            .orEmpty()
    }
    // 手势回调会被 Compose 记忆成首次组合时的实例，按值捕获的参数与带 key 的 remember 状态都会失效。
    // 关闭路径上的每个捕获都必须是身份稳定的 State，调用时再取值。
    val currentEditorOpen by rememberUpdatedState(editorOpen)
    val currentEditorTask by rememberUpdatedState(editorTask)
    val currentTimelineTask by rememberUpdatedState(timelineTask)
    var editorDraft by remember { mutableStateOf<TaskEditorDraft?>(null) }
    var recurringDeleteTask by remember { mutableStateOf<TodoTask?>(null) }
    var recurringDeleteWithUndo by remember { mutableStateOf(false) }
    var stepDeleteTask by remember { mutableStateOf<TodoTask?>(null) }
    var stepDeleteWithUndo by remember { mutableStateOf(false) }

    fun deleteRowNow(task: TodoTask, withUndo: Boolean) {
        if (!task.isCompleted && task.recurrence != RecurrenceRule.NONE) {
            recurringDeleteTask = task
            recurringDeleteWithUndo = withUndo
        } else {
            onDelete(task)
            if (withUndo) onUndoDelete(task)
        }
    }

    fun requestRowDelete(task: TodoTask, withUndo: Boolean) {
        if (TaskRelations.followingSteps(task, state.allTasks).isNotEmpty()) {
            stepDeleteTask = task
            stepDeleteWithUndo = withUndo
        } else {
            deleteRowNow(task, withUndo)
        }
    }

    fun saveAndDismissEditor() {
        val draft = editorDraft
        if (draft?.canSave == true) {
            onEditorSave(draft.title, draft.note, draft.dueAtMillis, draft.reminder, draft.recurrence)
        }
        onEditorDismiss()
    }

    fun closeRightPapers() {
        selectedDate = null
        onTimelineDismiss()
        if (currentEditorOpen) saveAndDismissEditor()
    }

    fun closeTopPaper() {
        if (currentEditorOpen) saveAndDismissEditor() else if (currentTimelineTask != null) onTimelineDismiss() else selectedDate = null
    }

    fun selectDate(date: LocalDate) {
        val tasks = com.easytodo.wang.data.TaskQueries.dayPaperTasks(
            tasks = state.allTasks,
            date = date,
            query = state.query,
            holidayCalendar = queryHolidayCalendar,
        )
        when {
            tasks.isEmpty() -> {
                closeRightPapers()
                onMessage("${date.monthValue}月${date.dayOfMonth}日没有安排")
            }
            selectedDate == date -> closeRightPapers()
            else -> {
                selectedDate = date
                onTimelineDismiss()
                if (currentEditorOpen) saveAndDismissEditor()
            }
        }
    }

    fun selectTask(task: TodoTask) {
        if (currentEditorOpen && currentEditorTask?.id == task.id) saveAndDismissEditor() else onEdit(task)
    }

    LaunchedEffect(state.view, editorTask?.id) {
        if (previousView != state.view) {
            selectedDate = null
            onTimelineDismiss()
            if (editorOpen && editorTask?.id == previousEditorTaskId) saveAndDismissEditor()
            previousView = state.view
        }
        previousEditorTaskId = editorTask?.id
    }
    BackHandler(enabled = editorOpen) { saveAndDismissEditor() }
    BackHandler(enabled = !editorOpen && timelineTask != null) { onTimelineDismiss() }
    BackHandler(enabled = !editorOpen && timelineTask == null && daySelected) { selectedDate = null }

    BoxWithConstraints(modifier = modifier) {
        val stageWidth = maxWidth
        val stageHeight = maxHeight
        val narrow = stageWidth < 760.dp
        Box(
            modifier = Modifier.fillMaxSize().then(
                if (narrow && paperCount > 0 && !timelineCanvasMode) Modifier.onHorizontalSwipeBack(::closeTopPaper) else Modifier,
            ),
        ) {
        val sheetWidth = paperWidth(narrow, stageWidth)
        val sheetHeight = paperHeight(narrow, stageHeight)
        val baseScale = paperBaseScale(narrow, stageWidth, stageHeight)
        val detailWidth = if (narrow) stageWidth * MobileCascadeWidth else minOf(stageWidth * 0.93f, 560.dp)
        val detailHeight = if (narrow) stageHeight * 0.78f else minOf(stageHeight * 0.84f, 660.dp)
        val detailX = if (narrow) stageWidth * MobileCascadeLeft else stageWidth * 0.03f
        val detailY = stageHeight * 0.02f
        val imeOverlap = with(LocalDensity.current) {
            (WindowInsets.ime.getBottom(this) - WindowInsets.navigationBars.getBottom(this))
                .coerceAtLeast(0)
                .toDp()
        }
        val editorHeight = if (imeOverlap > 0.dp) {
            minOf(detailHeight, (stageHeight - imeOverlap - detailY * 2).coerceAtLeast(1.dp))
        } else {
            detailHeight
        }
        val closedX = stageWidth * 0.78f
        val closedY = stageHeight * 0.10f

        PaperView.entries.forEachIndexed { index, view ->
            val isCenter = view == state.view
            val interactionSource = remember(view) { MutableInteractionSource() }
            val pose = paperPose(index, isCenter, narrow, stageWidth, stageHeight, sheetWidth, sheetHeight, baseScale, paperCount)
            val x by animateDpAsState(pose.x, tween(duration, easing = PaperMotionEasing), label = "paperX")
            val y by animateDpAsState(pose.y, tween(duration, easing = PaperMotionEasing), label = "paperY")
            val rotation by animateFloatAsState(pose.rotation, tween(duration, easing = PaperMotionEasing), label = "paperRotation")
            val scale by animateFloatAsState(pose.scale, tween(duration, easing = PaperMotionEasing), label = "paperScale")
            val sheetModifier = Modifier
                .align(Alignment.Center)
                .offset { IntOffset(x.roundToPx(), y.roundToPx()) }
                .rotate(rotation)
                .scale(scale)
                .zIndex(if (isCenter) 30f else 10f + index)
                .then(
                    if (isCenter) {
                        Modifier.onBlankPaperTap(paperCount > 0, ::closeRightPapers)
                    } else {
                        Modifier.clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = { onView(view) },
                        )
                    },
                )
                .testTag(if (isCenter) "central-paper" else "paper-preview-${view.name}")
                .width(sheetWidth)
                .height(sheetHeight)
            val sheetContent: @Composable ColumnScope.() -> Unit = {
                if (isCenter) {
                    TaskPaperContent(
                        state = state,
                        selectedDate = selectedDate,
                        onDateSelected = ::selectDate,
                        onToggle = onToggle,
                        onDelete = { task -> requestRowDelete(task, true) },
                        onRestore = onRestore,
                        onEdit = ::selectTask,
                        onAdd = onAdd,
                        onMessage = onMessage,
                        holidayCalendar = holidayCalendar,
                        canvasLayoutStore = canvasLayoutStore,
                        onCanvasAddTask = onCanvasAddTask,
                        onCanvasConnect = onCanvasConnect,
                        onCanvasDisconnect = onCanvasDisconnect,
                        onCanvasRemove = onCanvasRemove,
                        editorTask = editorTask,
                        onEditDetails = onEditDetails,
                        onCanvasCardCountChange = { canvasCardCount = it },
                        onRequestEmptyTrash = onRequestEmptyTrash,
                    )
                } else if (view == PaperView.CANVAS) {
                    CanvasPreview(canvasCardCount)
                } else if (view == PaperView.CALENDAR) {
                    CalendarPreview()
                } else {
                    PaperPreview(
                        view = view,
                        titleAtThreeQuarters = (if (narrow) MobileSlots else DesktopSlots)[index].y >= 0.4f,
                    )
                }
            }
            if (view == PaperView.CANVAS) {
                CanvasPaperSurface(modifier = sheetModifier, content = sheetContent)
            } else if (view == PaperView.CALENDAR && !isCenter) {
                CalendarPaperSurface(modifier = sheetModifier, content = sheetContent)
            } else if (view == PaperView.TRASH) {
                DamagedPaperSheet(modifier = sheetModifier, content = sheetContent)
            } else {
                PaperSheet(
                    modifier = sheetModifier,
                    pitch = if (isCenter && state.view != PaperView.CALENDAR) 0.dp else 42.dp,
                    content = sheetContent,
                )
            }
        }

        if (daySelected) {
            val progress = remember { Animatable(0f) }
            LaunchedEffect(Unit) {
                if (duration > 0) progress.animateTo(1f, tween(duration, easing = PaperMotionEasing)) else progress.snapTo(1f)
            }
            val target = if (dayVisible) 1f else 0f
            val visibility by animateFloatAsState(target, tween(duration, easing = PaperMotionEasing), label = "dayVisibility")
            val dayX = closedX + (detailX - closedX) * progress.value
            val dayY = closedY + (detailY - closedY) * progress.value
            PaperSheet(
                modifier = Modifier
                    .offset { IntOffset(dayX.roundToPx(), dayY.roundToPx()) }
                    .rotate(10f + (1.1f - 10f) * progress.value)
                    .alpha(visibility)
                    .zIndex(if (dayVisible) 36f else 5f)
                    .onBlankPaperTap(dayVisible) { if (currentEditorOpen) saveAndDismissEditor() }
                    .testTag("day-paper")
                    .width(detailWidth)
                    .height(detailHeight),
                pitch = 0.dp,
            ) {
                DayPaper(
                    date = requireNotNull(selectedDate),
                    tasks = dayTasks,
                    allTasks = state.allTasks,
                    onToggle = onToggle,
                    onDelete = { task -> requestRowDelete(task, false) },
                    onRestore = onRestore,
                    onEdit = ::selectTask,
                    onDismiss = ::closeRightPapers,
                )
            }
        }
        timelineTask?.let { timeline ->
            val progress = remember { Animatable(0f) }
            LaunchedEffect(Unit) {
                if (duration > 0) progress.animateTo(1f, tween(duration, easing = PaperMotionEasing)) else progress.snapTo(1f)
            }
            val targetX = if (editorOpen && narrow) stageWidth * MobileCascadePreviousLeft else detailX
            val timelineX = closedX + (targetX - closedX) * progress.value
            val timelineContent: @Composable ColumnScope.() -> Unit = {
                TaskTimelineScreen(
                    task = timeline,
                    allTasks = state.allTasks,
                    onEdit = onTimelineEdit,
                    onToggle = onToggle,
                    onDismiss = ::closeTopPaper,
                    canvasLayoutStore = canvasLayoutStore,
                    onCanvasAddTask = onCanvasAddTask,
                    onCanvasConnect = onCanvasConnect,
                    onCanvasDisconnect = onCanvasDisconnect,
                    onCanvasRemove = onCanvasRemove,
                    onMessage = onMessage,
                    canvasMode = timelineCanvasMode,
                    onCanvasModeChange = { timelineCanvasMode = it },
                )
            }
            val timelineModifier = Modifier.offset { IntOffset(timelineX.roundToPx(), detailY.roundToPx()) }
                .rotate(if (timelineCanvasMode) 0f else 10f + (1.1f - 10f) * progress.value)
                .alpha(progress.value).zIndex(if (editorOpen) 38f else 40f)
                .testTag("timeline-cascade-paper").width(detailWidth).height(detailHeight)
            if (timelineCanvasMode) {
                CanvasPaperSurface(modifier = timelineModifier.testTag("timeline-canvas-surface"), content = timelineContent)
            } else {
                TimelinePaperSurface(modifier = timelineModifier, content = timelineContent)
            }
        }
        if (editorOpen) {
            val progress = remember { Animatable(0f) }
            LaunchedEffect(Unit) {
                if (duration > 0) progress.animateTo(1f, tween(duration, easing = PaperMotionEasing)) else progress.snapTo(1f)
            }
            val editorX = closedX + (detailX - closedX) * progress.value
            val editorY = closedY + (detailY - closedY) * progress.value
            PaperSheet(
                modifier = Modifier
                    .offset { IntOffset(editorX.roundToPx(), editorY.roundToPx()) }
                    .rotate(10f + (1.1f - 10f) * progress.value)
                    .alpha(progress.value)
                    .zIndex(40f)
                    .testTag("editor-paper")
                    .width(detailWidth)
                    .height(editorHeight),
            ) {
                TaskEditorScreen(
                    task = editorTask,
                    steps = state.allTasks.filter { it.parentId == editorTask?.id && !it.isDeleted },
                    followingSteps = editorFollowingSteps,
                    aiGenerating = aiGenerating,
                    aiPrivacyConfirmed = aiPrivacyConfirmed,
                    onConfirmAiPrivacy = onConfirmAiPrivacy,
                    onAiGenerate = onAiGenerate,
                    onSave = onEditorSave,
                    onToggle = onToggle,
                    onDelete = onEditorDelete,
                    onDeleteFollowingSteps = onEditorDeleteFollowingSteps,
                    onDeleteScoped = onEditorDeleteScoped,
                    onStepTimeChange = onStepTimeChange,
                    onDismiss = ::saveAndDismissEditor,
                    onDraftChange = { editorDraft = it },
                )
            }
        }
        recurringDeleteTask?.let { task ->
            RecurringDeleteDialog(
                title = task.title,
                onDismiss = { recurringDeleteTask = null },
                onSelect = { scope ->
                    recurringDeleteTask = null
                    if (scope == RecurrenceDeleteScope.ALL) {
                        onDelete(task)
                        if (recurringDeleteWithUndo) onUndoDelete(task)
                    } else {
                        onDeleteScoped(task, scope)
                    }
                },
            )
        }
        stepDeleteTask?.let { task ->
            val followingCount = TaskRelations.followingSteps(task, state.allTasks).size
            StepDeleteDialog(
                title = task.title,
                followingCount = followingCount,
                onDismiss = { stepDeleteTask = null },
                onDeleteCurrent = {
                    val withUndo = stepDeleteWithUndo
                    stepDeleteTask = null
                    stepDeleteWithUndo = false
                    deleteRowNow(task, withUndo)
                },
                onDeleteFollowing = {
                    stepDeleteTask = null
                    stepDeleteWithUndo = false
                    onDeleteFollowingSteps(task)
                    onMessage("已删除当前及之后步骤")
                },
            )
        }
        }
    }
}

@Composable
internal fun GhostSnackbar(data: SnackbarData) {
    Row(
        modifier = Modifier.testTag("ghost-snackbar")
            .semantics { liveRegion = LiveRegionMode.Polite }
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.inverseSurface, RoundedCornerShape(4.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = data.visuals.message,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.inverseOnSurface,
        )
        data.visuals.actionLabel?.let { label ->
            TextButton(onClick = data::performAction, contentPadding = PaddingValues(horizontal = 8.dp)) {
                Text(label, color = MaterialTheme.colorScheme.inversePrimary)
            }
        }
    }
}

@Composable
private fun PaperPreview(view: PaperView, titleAtThreeQuarters: Boolean) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        if (titleAtThreeQuarters) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = maxHeight * 0.34f)
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val widths = listOf(0.78f, 0.82f, 0.64f, 0.73f)
                widths.forEach { width ->
                    Box(
                        Modifier.fillMaxWidth(width).height(8.dp)
                            .background(EasyTodoColors.Ink3.copy(alpha = 0.22f), CircleShape),
                    )
                }
            }
            PaperPreviewHeading(
                view = view,
                modifier = Modifier.align(Alignment.Center).offset(y = maxHeight * (1f / 6f)),
            )
        } else {
            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                PaperPreviewHeading(view = view)
                Column(
                    modifier = Modifier.padding(top = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val widths = listOf(0.78f, 0.82f, 0.64f, 0.73f)
                    widths.forEach { width ->
                        Box(
                            Modifier.fillMaxWidth(width).height(8.dp)
                                .background(EasyTodoColors.Ink3.copy(alpha = 0.22f), CircleShape),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PaperPreviewHeading(view: PaperView, modifier: Modifier = Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(view.glyph, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Black, style = MaterialTheme.typography.displaySmall, color = EasyTodoColors.Red)
        Column(modifier = Modifier.padding(start = 8.dp)) {
            Text(view.title, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge, color = EasyTodoColors.Ink, maxLines = 1)
            if (view == PaperView.TRASH) {
                Text("30天内可恢复", style = MaterialTheme.typography.labelSmall, color = EasyTodoColors.Ink3, maxLines = 1)
            }
        }
    }
}

@Composable
private fun TaskPaperContent(
    state: TaskUiState,
    selectedDate: LocalDate?,
    onDateSelected: (LocalDate) -> Unit,
    onToggle: (TodoTask) -> Unit,
    onDelete: (TodoTask) -> Unit,
    onRestore: (TodoTask) -> Unit,
    onEdit: (TodoTask) -> Unit,
    onAdd: () -> Unit,
    onMessage: (String) -> Unit,
    holidayCalendar: HolidayCalendar?,
    canvasLayoutStore: CanvasLayoutStore?,
    onCanvasAddTask: (String, (TodoTask) -> Unit) -> Unit,
    onCanvasConnect: (String, String) -> Unit,
    onCanvasDisconnect: (String, String?, String?) -> Unit,
    onCanvasRemove: (String, Set<String>) -> Unit,
    editorTask: TodoTask?,
    onEditDetails: (TodoTask) -> Unit,
    onCanvasCardCountChange: (Int) -> Unit,
    onRequestEmptyTrash: () -> Unit = {},
) {
    if (state.view == PaperView.CALENDAR) {
        CalendarPaper(
            tasks = state.tasks,
            selectedDate = selectedDate,
            onDateSelected = onDateSelected,
            holidayCalendar = holidayCalendar,
            onMessage = onMessage,
            allTasks = state.allTasks,
        )
        return
    }
    if (state.view != PaperView.CANVAS) {
        TaskPaperHeader(state.view, state.counts[state.view] ?: state.tasks.size, state.view != PaperView.TRASH, onAdd)
    }
    when (state.view) {
        PaperView.CANVAS -> CanvasPaper(
            allTasks = state.allTasks,
            layoutStore = requireNotNull(canvasLayoutStore),
            onEdit = onEditDetails,
            onAddTask = onCanvasAddTask,
            onConnect = onCanvasConnect,
            onDisconnect = onCanvasDisconnect,
            onRemove = onCanvasRemove,
            onMessage = onMessage,
            onCardCountChange = onCanvasCardCountChange,
        )
        else -> Box(modifier = Modifier.fillMaxSize()) {
            TaskListPaper(state, onToggle, onDelete, onRestore, onEdit, onAdd, editorTask?.id)
            if (state.view == PaperView.TRASH && state.tasks.isNotEmpty()) {
                IconButton(
                    onClick = onRequestEmptyTrash,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(16.dp)
                        .size(48.dp)
                        .background(EasyTodoColors.Paper, CircleShape)
                        .border(1.5.dp, EasyTodoColors.Red, CircleShape)
                        .testTag("empty-trash-button"),
                ) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = "清空回收站",
                        modifier = Modifier.size(22.dp),
                        tint = EasyTodoColors.Red,
                    )
                }
            }
        }
    }
}

@Composable
private fun TaskPaperHeader(view: PaperView, count: Int, canAdd: Boolean, onAdd: () -> Unit) {
    val today = LocalDate.now()
    val calendar = view == PaperView.CALENDAR
    val subtitle = when (view) {
        PaperView.TODAY -> today.format(DateTimeFormatter.ofPattern("yyyy年M月d日 EEEE", Locale.CHINA))
        PaperView.TOMORROW -> today.plusDays(1).format(DateTimeFormatter.ofPattern("yyyy年M月d日", Locale.CHINA))
        PaperView.WEEK -> "${today.format(DateTimeFormatter.ofPattern("M月d日", Locale.CHINA))} — ${today.plusDays(6).format(DateTimeFormatter.ofPattern("M月d日", Locale.CHINA))}"
        PaperView.TRASH -> "删除后 30 天内可恢复"
        PaperView.CALENDAR -> today.format(DateTimeFormatter.ofPattern("yyyy年M月", Locale.CHINA))
        PaperView.CANVAS -> "拖动卡片 · 连线表达先后"
        PaperView.UNDATED -> "没有指定时间的待办"
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)
                .background(if (calendar) EasyTodoColors.Red else Color.Transparent)
                .padding(
                    start = if (view == PaperView.TRASH) TrashContentStart else PaperBindingLineX,
                    end = 8.dp,
                    top = 4.dp,
                    bottom = 4.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = view.glyph,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Black,
                style = MaterialTheme.typography.displayMedium,
                color = if (calendar) EasyTodoColors.PaperText else EasyTodoColors.Red,
            )
            Column(modifier = Modifier.weight(1f).padding(start = 10.dp)) {
                Text(
                    text = view.title,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (calendar) EasyTodoColors.PaperText else EasyTodoColors.Ink,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (calendar) EasyTodoColors.PaperText.copy(alpha = 0.8f) else EasyTodoColors.Ink2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!calendar) {
                Text("$count 项", style = MaterialTheme.typography.labelSmall, color = EasyTodoColors.Ink3)
                if (canAdd) {
                    IconButton(onClick = onAdd, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Add, contentDescription = "添加任务", modifier = Modifier.size(17.dp), tint = EasyTodoColors.Red)
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.5.dp).background(if (calendar) Color(0x66000000) else EasyTodoColors.Red.copy(alpha = 0.45f)))
    }
}

@Composable
private fun TaskListPaper(
    state: TaskUiState,
    onToggle: (TodoTask) -> Unit,
    onDelete: (TodoTask) -> Unit,
    onRestore: (TodoTask) -> Unit,
    onEdit: (TodoTask) -> Unit,
    onAdd: () -> Unit,
    selectedTaskId: String?,
) {
    val presentation = remember(state.tasks, state.allTasks, state.filter, state.query) {
        com.easytodo.wang.data.TaskListPresentation.build(state.allTasks, state.filter, state.query)
    }
    val trash = state.view == PaperView.TRASH
    val contentStart = if (trash) TrashContentStart else PaperBindingLineX
    if (presentation.items.isEmpty()) {
        Box(Modifier.fillMaxSize().then(if (trash) Modifier else Modifier.listRuling())) {
            EmptyPaperState(
                message = when (state.view) {
                    PaperView.TRASH -> "回收站为空"
                    else -> if (state.query.isBlank()) "${state.view.title}暂无安排，写下第一件事" else "没有匹配的任务"
                },
                hint = if (state.view == PaperView.TRASH) "回收站为空" else "点击添加待办",
                canAdd = state.view != PaperView.TRASH,
                onAdd = onAdd,
                contentStart = contentStart,
            )
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize().then(if (trash) Modifier else Modifier.listRuling()),
            contentPadding = PaddingValues(start = contentStart, end = if (trash) 12.dp else 0.dp, bottom = 16.dp),
        ) {
            items(presentation.items.size, key = { index ->
                when (val item = presentation.items[index]) {
                    is com.easytodo.wang.data.TaskListItem.Group -> "group-${item.title}"
                    is com.easytodo.wang.data.TaskListItem.Task -> "${item.task.id}:${item.task.dueAtMillis}"
                }
            }) { index ->
                when (val item = presentation.items[index]) {
                    is com.easytodo.wang.data.TaskListItem.Group -> Text(
                        text = "${item.title}:",
                        modifier = Modifier.fillMaxWidth().height(42.dp).padding(top = 10.dp),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (item.completed) EasyTodoColors.Ink3 else EasyTodoColors.Ink,
                    )
                    is com.easytodo.wang.data.TaskListItem.Task -> TaskRow(
                        task = item.task,
                        chips = presentation.chips["${item.task.id}:${item.task.dueAtMillis}"].orEmpty(),
                        selected = item.task.id == selectedTaskId,
                        showRestore = state.view == PaperView.TRASH,
                        onToggle = { onToggle(item.task) },
                        onDelete = { onDelete(item.task) },
                        onRestore = { onRestore(item.task) },
                        onEdit = { onEdit(item.task) },
                    )
                }
            }
        }
    }
}

@Composable
private fun DayPaper(
    date: LocalDate,
    tasks: List<TodoTask>,
    allTasks: List<TodoTask>,
    onToggle: (TodoTask) -> Unit,
    onDelete: (TodoTask) -> Unit,
    onRestore: (TodoTask) -> Unit,
    onEdit: (TodoTask) -> Unit,
    onDismiss: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        PaperHeader(
            title = "${date.monthValue}月${date.dayOfMonth}日 · ${date.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, Locale.CHINA)}",
            count = "${tasks.size} 项",
            compact = true,
            actions = {
                IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "收起当日纸", modifier = Modifier.size(16.dp), tint = EasyTodoColors.Ink2)
                }
            },
        )
        val (overdue, remaining) = com.easytodo.wang.data.TaskListPresentation.splitOverdue(
            tasks,
            System.currentTimeMillis(),
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize().listRuling(),
            contentPadding = PaddingValues(start = PaperBindingLineX, end = 0.dp, bottom = 16.dp),
        ) {
            if (overdue.isNotEmpty()) {
                item(key = "day-group-overdue") {
                    Text(
                        text = "逾期:",
                        modifier = Modifier.fillMaxWidth().height(42.dp).padding(top = 10.dp)
                            .testTag("day-paper-overdue"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = EasyTodoColors.Red,
                    )
                }
                items(overdue.size, key = { "overdue-${overdue[it].id}:${overdue[it].dueAtMillis}" }) { index ->
                    DayPaperTaskRow(
                        task = overdue[index],
                        allTasks = allTasks,
                        onToggle = onToggle,
                        onDelete = onDelete,
                        onRestore = onRestore,
                        onEdit = onEdit,
                    )
                }
            }
            items(remaining.size, key = { "${remaining[it].id}:${remaining[it].dueAtMillis}" }) { index ->
                DayPaperTaskRow(
                    task = remaining[index],
                    allTasks = allTasks,
                    onToggle = onToggle,
                    onDelete = onDelete,
                    onRestore = onRestore,
                    onEdit = onEdit,
                )
            }
        }
    }
}

@Composable
private fun DayPaperTaskRow(
    task: TodoTask,
    allTasks: List<TodoTask>,
    onToggle: (TodoTask) -> Unit,
    onDelete: (TodoTask) -> Unit,
    onRestore: (TodoTask) -> Unit,
    onEdit: (TodoTask) -> Unit,
) {
    TaskRow(
        task = task,
        chips = com.easytodo.wang.data.TaskListPresentation.chips(
            task,
            allTasks,
            System.currentTimeMillis(),
            java.time.ZoneId.systemDefault(),
            timeOnly = true,
        ),
        selected = false,
        showRestore = false,
        onToggle = { onToggle(task) },
        onDelete = { onDelete(task) },
        onRestore = { onRestore(task) },
        onEdit = { onEdit(task) },
    )
}

@Composable
private fun TaskRow(
    task: TodoTask,
    chips: List<com.easytodo.wang.data.TaskChip>,
    selected: Boolean,
    showRestore: Boolean,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    onRestore: () -> Unit,
    onEdit: () -> Unit,
) {
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val titleStyle = MaterialTheme.typography.bodyMedium
    val chipStyle = MaterialTheme.typography.labelSmall
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val rowWidthPx = constraints.maxWidth.toFloat()
        val fixedWidthPx = with(density) {
            (if (showRestore) 44.dp.toPx() else 26.dp.toPx()) +
                (if (showRestore) 0f else 28.dp.toPx()) +
                8.dp.toPx()
        }
        val chipOverheadPx = with(density) { 10.dp.toPx() }
        val minTitleWidthPx = with(density) { 48.dp.toPx() }
        val compact = remember(rowWidthPx, task.title, chips, showRestore, density, titleStyle, chipStyle) {
            if (chips.isEmpty()) {
                false
            } else {
                val titleWidthPx = textMeasurer.measure(
                    text = task.title,
                    style = titleStyle,
                    maxLines = 1,
                    softWrap = false,
                ).size.width.toFloat()
                val fullChipWidths = chips.map { chip ->
                    textMeasurer.measure(
                        text = chip.text,
                        style = chipStyle,
                        maxLines = 1,
                        softWrap = false,
                    ).size.width.toFloat() + chipOverheadPx
                }
                com.easytodo.wang.data.TaskListPresentation.useCompactChips(
                    rowWidth = rowWidthPx,
                    fixedWidth = fixedWidthPx,
                    titleWidth = titleWidthPx,
                    fullChipWidths = fullChipWidths,
                )
            }
        }
        val displayedChips = if (compact) {
            com.easytodo.wang.data.TaskListPresentation.compactChips(chips)
        } else {
            chips
        }
        val chipsMaxWidth = with(density) {
            (rowWidthPx - fixedWidthPx - minTitleWidthPx).coerceAtLeast(0f).toDp()
        }
        Row(
            modifier = Modifier.fillMaxWidth().height(42.dp)
                .background(if (selected) Color(0x332F5D8A) else Color.Transparent)
                .drawBehind {
                    if (selected) drawRect(EasyTodoColors.Blue, size = androidx.compose.ui.geometry.Size(3.dp.toPx(), size.height))
                }
                .clickable(onClick = onEdit)
                .testTag("task-row-${task.id}"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showRestore) {
                TextButton(onClick = onRestore, modifier = Modifier.height(30.dp), contentPadding = PaddingValues(horizontal = 4.dp)) {
                    Text("恢复", style = MaterialTheme.typography.labelMedium)
                }
            } else {
                TaskCompletionCircle(task.isCompleted, onToggle)
            }
            Text(
                text = task.title,
                modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
                style = titleStyle,
                color = if (task.isCompleted) EasyTodoColors.Red else EasyTodoColors.Ink,
                textDecoration = if (task.isCompleted) TextDecoration.LineThrough else null,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                modifier = Modifier.widthIn(max = chipsMaxWidth).horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                displayedChips.forEach { chip ->
                    Text(
                        text = chip.text,
                        modifier = Modifier.padding(horizontal = 2.dp)
                            .background(chipBackground(chip), RoundedCornerShape(2.dp))
                            .padding(horizontal = 3.dp, vertical = 1.dp),
                        style = chipStyle,
                        color = chipContentColor(chip),
                        maxLines = 1,
                    )
                }
            }
            if (!showRestore) {
                IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.Delete, contentDescription = "删除任务", modifier = Modifier.size(15.dp), tint = EasyTodoColors.Ink3)
                }
            }
        }
    }
}

private fun chipBackground(chip: com.easytodo.wang.data.TaskChip): Color = when {
    chip.overdue -> Color(0x26B03A3A)
    chip.kind == com.easytodo.wang.data.TaskChipKind.REMINDER -> Color(0x30C9A227)
    chip.kind == com.easytodo.wang.data.TaskChipKind.RECURRENCE -> Color(0x2E3E7A5E)
    chip.kind == com.easytodo.wang.data.TaskChipKind.TIME -> Color(0x14587898)
    chip.kind == com.easytodo.wang.data.TaskChipKind.STEP_INDEX -> Color(0x262F5D8A)
    else -> Color(0x14587898)
}

private fun chipContentColor(chip: com.easytodo.wang.data.TaskChip): Color = when {
    chip.overdue -> EasyTodoColors.Red
    chip.kind == com.easytodo.wang.data.TaskChipKind.REMINDER -> Color(0xFF8A6D1F)
    chip.kind == com.easytodo.wang.data.TaskChipKind.RECURRENCE -> EasyTodoColors.Green
    chip.kind == com.easytodo.wang.data.TaskChipKind.STEP_INDEX -> EasyTodoColors.Blue
    else -> EasyTodoColors.Ink2
}

@Composable
private fun TaskCompletionCircle(completed: Boolean, onToggle: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier.size(26.dp).clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onToggle,
        ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(20.dp)) {
            val stroke = 1.5.dp.toPx()
            drawCircle(
                color = if (completed) EasyTodoColors.Green else EasyTodoColors.Ink2,
                radius = (size.minDimension - stroke) / 2f,
                style = Stroke(stroke),
            )
            if (completed) {
                drawLine(EasyTodoColors.Green, Offset(size.width * 0.25f, size.height * 0.52f), Offset(size.width * 0.44f, size.height * 0.70f), stroke)
                drawLine(EasyTodoColors.Green, Offset(size.width * 0.44f, size.height * 0.70f), Offset(size.width * 0.76f, size.height * 0.30f), stroke)
            }
        }
    }
}

@Composable
private fun EmptyPaperState(
    message: String,
    hint: String,
    canAdd: Boolean,
    onAdd: () -> Unit,
    contentStart: Dp = PaperBindingLineX,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(start = contentStart, end = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CoffeeCup()
        Text(message, modifier = Modifier.padding(top = 10.dp), style = MaterialTheme.typography.bodyMedium, color = EasyTodoColors.Ink2)
        if (canAdd) {
            Text(
                text = hint,
                modifier = Modifier.padding(top = 6.dp).clickable(onClick = onAdd),
                style = MaterialTheme.typography.labelMedium,
                color = EasyTodoColors.Red,
            )
        }
    }
}

@Composable
private fun CoffeeCup() {
    Canvas(modifier = Modifier.size(34.dp)) {
        drawRoundRect(
            color = EasyTodoColors.Ink2,
            topLeft = Offset(6.dp.toPx(), 11.dp.toPx()),
            size = Size(20.dp.toPx(), 15.dp.toPx()),
            cornerRadius = CornerRadius(4.dp.toPx()),
            style = Stroke(1.5.dp.toPx()),
        )
        drawArc(
            color = EasyTodoColors.Ink2,
            startAngle = -90f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(22.dp.toPx(), 13.dp.toPx()),
            size = Size(9.dp.toPx(), 10.dp.toPx()),
            style = Stroke(1.5.dp.toPx()),
        )
        drawLine(EasyTodoColors.Ink2, Offset(4.dp.toPx(), 29.dp.toPx()), Offset(30.dp.toPx(), 29.dp.toPx()), 1.5.dp.toPx())
    }
}

private fun Modifier.listRuling(): Modifier = drawBehind {
    val pitch = 42.dp.toPx()
    var y = pitch - 1f
    while (y < size.height) {
        drawLine(Color(0x57587898), Offset(0f, y), Offset(size.width, y), 1f)
        y += pitch
    }
}

@Composable
private fun Modifier.onHorizontalSwipeBack(onSwipeBack: () -> Unit): Modifier {
    val currentOnSwipeBack by rememberUpdatedState(onSwipeBack)
    return pointerInput(Unit) {
        val threshold = 48.dp.toPx()
        val touchSlop = viewConfiguration.touchSlop
        awaitEachGesture {
            // Claim the swipe before child scrolling and month gestures receive it.
            var pointerId: PointerId? = null
            var downPosition = Offset.Zero
            while (pointerId == null) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                event.changes.firstOrNull { it.changedToDown() }?.let {
                    pointerId = it.id
                    downPosition = it.position
                }
            }
            var rightSwipe = false
            var swipeDistance = 0f
            var cancelled = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.singleOrNull { it.id == pointerId } ?: break
                if (event.changes.size != 1) {
                    cancelled = true
                    break
                }
                if (!change.pressed) break
                val distance = change.position - downPosition
                if (!rightSwipe && (kotlin.math.abs(distance.x) > touchSlop || kotlin.math.abs(distance.y) > touchSlop)) {
                    if (distance.x > 0f && kotlin.math.abs(distance.x) > kotlin.math.abs(distance.y)) {
                        rightSwipe = true
                    } else if (kotlin.math.abs(distance.y) >= kotlin.math.abs(distance.x)) {
                        cancelled = true
                        break
                    }
                }
                swipeDistance = distance.x
                if (rightSwipe && swipeDistance >= threshold) change.consume()
            }
            if (!cancelled && swipeDistance >= threshold) currentOnSwipeBack()
        }
    }
}

private fun Modifier.onBlankPaperTap(enabled: Boolean, onTap: () -> Unit): Modifier =
    if (!enabled) this else pointerInput(enabled) {
        awaitEachGesture {
            var downPosition: Offset? = null
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Final)
                val change = event.changes.firstOrNull() ?: break
                if (change.changedToDown()) downPosition = change.position
                if (change.changedToUp() || event.changes.none { it.pressed }) {
                    val start = downPosition
                    if (!change.isConsumed && start != null && (change.position - start).getDistance() <= viewConfiguration.touchSlop) {
                        onTap()
                    }
                    break
                }
            }
        }
    }

private data class PaperPose(val x: Dp, val y: Dp, val rotation: Float, val scale: Float)

private data class PaperSlot(val x: Float, val y: Float, val rotation: Float, val scale: Float)

private val MobileSlots = listOf(
    PaperSlot(-0.40f, 0.52f, -8f, 0.34f),
    PaperSlot(0f, -0.34f, 5f, 0.34f),
    PaperSlot(0.32f, -0.32f, 10f, 0.34f),
    PaperSlot(-0.32f, -0.32f, -12f, 0.34f),
    PaperSlot(-0.13f, 0.53f, 6f, 0.34f),
    PaperSlot(0.14f, 0.52f, -6f, 0.34f),
    PaperSlot(0.40f, 0.53f, 9f, 0.34f),
)

private val DesktopSlots = listOf(
    PaperSlot(0.40f, 0.06f, 13f, 0.60f),
    PaperSlot(0.34f, -0.30f, 10f, 0.57f),
    PaperSlot(-0.40f, 0.10f, -7f, 0.62f),
    PaperSlot(-0.36f, -0.20f, -14f, 0.60f),
    PaperSlot(-0.34f, 0.68f, 7f, 0.58f),
    PaperSlot(0.34f, 0.68f, -11f, 0.59f),
    PaperSlot(0f, -0.27f, 4f, 0.52f),
)

private fun paperPose(
    index: Int,
    isCenter: Boolean,
    narrow: Boolean,
    width: Dp,
    height: Dp,
    sheetWidth: Dp,
    sheetHeight: Dp,
    baseScale: Float,
    paperCount: Int,
): PaperPose {
    if (isCenter) {
        if (paperCount == 0) return PaperPose(0.dp, 0.dp, 0f, baseScale)
        if (narrow) return PaperPose(
            -width * (if (paperCount >= 2) MobileCascadeRootDeepOffset else MobileCascadeRootOffset),
            height * 0.01f,
            -1.6f,
            0.86f,
        )
        val scale = if (paperCount >= 2) 0.90f else 0.95f
        val x = when {
            paperCount >= 3 -> maxOf(-width * 0.40f, -(width / 2 - sheetWidth * 0.90f / 2 - 4.dp))
            paperCount == 2 -> maxOf(-width * 0.30f, -(width / 2 - sheetWidth * 0.90f / 2 - 4.dp))
            else -> -width * 0.17f
        }
        return PaperPose(x, height * 0.01f, if (paperCount >= 3) -2.6f else if (paperCount == 2) -2.2f else -1.6f, scale)
    }

    val slot = (if (narrow) MobileSlots else DesktopSlots)[index]
    var x = width.value * slot.x
    var y = height.value * slot.y
    val centerHeight = (sheetHeight * baseScale).value
    if (slot.y <= -0.15f) {
        y = maxOf(minOf(y, -(centerHeight / 2 + 34f)), -height.value / 2 + 30f)
    } else if (slot.y >= 0.4f) {
        y = minOf(maxOf(y, centerHeight / 2 + 34f), height.value / 2 - if (narrow) 56f else 26f)
    } else {
        x = if (x < 0f) minOf(x, -(sheetWidth.value * baseScale / 2 + 46f)) else maxOf(x, sheetWidth.value * baseScale / 2 + 46f)
    }
    return PaperPose(x.dp, y.dp, slot.rotation, slot.scale)
}
