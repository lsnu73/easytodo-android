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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.easytodo.wang.data.AnimationMode
import com.easytodo.wang.data.TodoTask
import com.easytodo.wang.ui.theme.EasyTodoColors
import com.easytodo.wang.ui.theme.PaperHeader
import com.easytodo.wang.ui.theme.PaperSheet
import com.easytodo.wang.ui.theme.deskTextFieldColors
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaperPileScreen(
    state: TaskUiState,
    animationMode: AnimationMode,
    editorOpen: Boolean,
    editorTask: TodoTask?,
    onView: (PaperView) -> Unit,
    onQuery: (String) -> Unit,
    onToggle: (TodoTask) -> Unit,
    onDelete: (TodoTask) -> Unit,
    onRestore: (TodoTask) -> Unit,
    onEmptyTrash: () -> Unit,
    onEdit: (TodoTask) -> Unit,
    onAdd: () -> Unit,
    onEditorSave: (String, String, Long?) -> Unit,
    onEditorDelete: (TodoTask) -> Unit,
    onEditorDismiss: () -> Unit,
    onSettings: () -> Unit,
    onNotifications: () -> Unit,
    unreadCount: Int,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var showEmptyTrashDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    OutlinedTextField(
                        value = state.query,
                        onValueChange = onQuery,
                        modifier = Modifier.fillMaxWidth().height(34.dp),
                        singleLine = true,
                        colors = deskTextFieldColors(),
                        leadingIcon = {
                            Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp), tint = EasyTodoColors.BrassLight)
                        },
                        placeholder = { Text("搜索代办或设置…", style = MaterialTheme.typography.bodyMedium) },
                    )
                },
                actions = {
                    Box {
                        IconButton(onClick = onNotifications, modifier = Modifier.size(36.dp)) {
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
                    IconButton(onClick = onSettings, modifier = Modifier.size(36.dp).testTag("settings-button")) {
                        Icon(Icons.Default.Settings, contentDescription = "设置", modifier = Modifier.size(19.dp), tint = EasyTodoColors.BrassLight)
                    }
                    if (state.view == PaperView.TRASH && state.tasks.isNotEmpty()) {
                        TextButton(onClick = { showEmptyTrashDialog = true }) { Text("清空", style = MaterialTheme.typography.labelMedium) }
                    }
                },
                colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xE0301F0D),
                    titleContentColor = EasyTodoColors.PaperText,
                    actionIconContentColor = EasyTodoColors.BrassLight,
                ),
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        PaperPileStage(
            state = state,
            animationMode = animationMode,
            editorOpen = editorOpen,
            editorTask = editorTask,
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            onView = onView,
            onToggle = onToggle,
            onDelete = onDelete,
            onRestore = onRestore,
            onEdit = onEdit,
            onAdd = onAdd,
            onEditorSave = onEditorSave,
            onEditorDelete = onEditorDelete,
            onEditorDismiss = onEditorDismiss,
            onUndoDelete = { task ->
                coroutineScope.launch {
                    val result = snackbarHostState.showSnackbar("已移到回收站", actionLabel = "撤销")
                    if (result == SnackbarResult.ActionPerformed) onRestore(task)
                }
            },
            onMessage = { message -> coroutineScope.launch { snackbarHostState.showSnackbar(message) } },
        )
    }

    if (showEmptyTrashDialog) {
        AlertDialog(
            onDismissRequest = { showEmptyTrashDialog = false },
            title = { Text("清空回收站") },
            text = { Text("回收站中的任务将永久删除，此操作无法撤销。") },
            confirmButton = { TextButton(onClick = { onEmptyTrash(); showEmptyTrashDialog = false }) { Text("清空") } },
            dismissButton = { TextButton(onClick = { showEmptyTrashDialog = false }) { Text("取消") } },
        )
    }
}

@Composable
private fun PaperPileStage(
    state: TaskUiState,
    animationMode: AnimationMode,
    editorOpen: Boolean,
    editorTask: TodoTask?,
    modifier: Modifier = Modifier,
    onView: (PaperView) -> Unit,
    onToggle: (TodoTask) -> Unit,
    onDelete: (TodoTask) -> Unit,
    onRestore: (TodoTask) -> Unit,
    onEdit: (TodoTask) -> Unit,
    onAdd: () -> Unit,
    onEditorSave: (String, String, Long?) -> Unit,
    onEditorDelete: (TodoTask) -> Unit,
    onEditorDismiss: () -> Unit,
    onUndoDelete: (TodoTask) -> Unit,
    onMessage: (String) -> Unit,
) {
    var selectedDate by remember(state.view) { mutableStateOf<LocalDate?>(null) }
    var previousView by remember { mutableStateOf(state.view) }
    val zoneId = java.time.ZoneId.systemDefault()
    val dayTasks = selectedDate?.let { date ->
        state.tasks.filter { task ->
            task.dueAtMillis?.let { java.time.Instant.ofEpochMilli(it).atZone(zoneId).toLocalDate() } == date
        }
    }.orEmpty()
    val daySelected = state.view == PaperView.CALENDAR && selectedDate != null && dayTasks.isNotEmpty()
    val dayVisible = daySelected && !editorOpen
    val paperCount = (if (daySelected) 1 else 0) + (if (editorOpen) 1 else 0)
    val duration = paperMotionDuration(animationMode)

    fun closeRightPapers() {
        selectedDate = null
        if (editorOpen) onEditorDismiss()
    }

    fun selectDate(date: LocalDate) {
        val tasks = state.tasks.filter { task ->
            task.dueAtMillis?.let { java.time.Instant.ofEpochMilli(it).atZone(zoneId).toLocalDate() } == date
        }
        when {
            tasks.isEmpty() -> {
                closeRightPapers()
                onMessage("${date.monthValue}月${date.dayOfMonth}日没有安排")
            }
            selectedDate == date -> closeRightPapers()
            else -> {
                selectedDate = date
                if (editorOpen) onEditorDismiss()
            }
        }
    }

    fun selectTask(task: TodoTask) {
        if (editorOpen && editorTask?.id == task.id) onEditorDismiss() else onEdit(task)
    }

    LaunchedEffect(state.view) {
        if (previousView != state.view) {
            selectedDate = null
            if (editorOpen) onEditorDismiss()
            previousView = state.view
        }
    }
    BackHandler(enabled = editorOpen) { onEditorDismiss() }
    BackHandler(enabled = !editorOpen && daySelected) { selectedDate = null }

    BoxWithConstraints(modifier = modifier) {
        val narrow = maxWidth < 760.dp
        val sheetWidth = if (narrow) maxWidth * 0.94f else minOf(maxWidth * 0.92f, 620.dp)
        val sheetHeight = if (narrow) maxHeight * 0.78f else minOf(maxHeight * 0.84f, 640.dp)
        val baseScale = if (narrow) 1f else minOf(
            1f,
            minOf((maxHeight - 190.dp) / 521.dp, (maxWidth - 320.dp) / 620.dp),
        ).coerceAtLeast(0.1f)
        val detailWidth = if (narrow) maxWidth * 0.93f else minOf(maxWidth * 0.93f, 560.dp)
        val detailHeight = if (narrow) maxHeight * 0.78f else minOf(maxHeight * 0.84f, 660.dp)
        val detailX = maxWidth * 0.03f
        val detailY = maxHeight * 0.02f
        val closedX = maxWidth * 0.78f
        val closedY = maxHeight * 0.10f

        PaperView.entries.forEachIndexed { index, view ->
            val isCenter = view == state.view
            val interactionSource = remember(view) { MutableInteractionSource() }
            val pose = paperPose(index, isCenter, narrow, maxWidth, maxHeight, sheetWidth, sheetHeight, baseScale, paperCount)
            val x by animateDpAsState(pose.x, tween(duration, easing = PaperMotionEasing), label = "paperX")
            val y by animateDpAsState(pose.y, tween(duration, easing = PaperMotionEasing), label = "paperY")
            val rotation by animateFloatAsState(pose.rotation, tween(duration, easing = PaperMotionEasing), label = "paperRotation")
            val scale by animateFloatAsState(pose.scale, tween(duration, easing = PaperMotionEasing), label = "paperScale")
            PaperSheet(
                modifier = Modifier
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
                    .height(sheetHeight),
            ) {
                if (isCenter) {
                    TaskPaperContent(
                        state = state,
                        selectedDate = selectedDate,
                        onDateSelected = ::selectDate,
                        onToggle = onToggle,
                        onDelete = onDelete,
                        onRestore = onRestore,
                        onEdit = ::selectTask,
                        onAdd = onAdd,
                        onUndoDelete = onUndoDelete,
                    )
                } else {
                    PaperPreview(view)
                }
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
                    .onBlankPaperTap(dayVisible) { if (editorOpen) onEditorDismiss() }
                    .testTag("day-paper")
                    .width(detailWidth)
                    .height(detailHeight),
            ) {
                DayPaper(
                    date = requireNotNull(selectedDate),
                    tasks = dayTasks,
                    onToggle = onToggle,
                    onDelete = onDelete,
                    onRestore = onRestore,
                    onEdit = ::selectTask,
                    onDismiss = ::closeRightPapers,
                )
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
                    .height(detailHeight),
            ) {
                TaskEditorScreen(
                    task = editorTask,
                    onSave = onEditorSave,
                    onDelete = onEditorDelete,
                    onDismiss = onEditorDismiss,
                )
            }
        }
    }
}

@Composable
private fun PaperPreview(view: PaperView) {
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = view.title,
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.headlineMedium,
            color = EasyTodoColors.Ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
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
    onUndoDelete: (TodoTask) -> Unit,
) {
    TaskPaperHeader(state.view, state.tasks.size, state.view !in listOf(PaperView.TRASH, PaperView.CALENDAR), onAdd)
    when (state.view) {
        PaperView.CALENDAR -> CalendarPaper(state.tasks, selectedDate, onDateSelected)
        PaperView.CANVAS -> CanvasPaper(state.tasks, onEdit, onAdd)
        else -> TaskListPaper(state, onToggle, onDelete, onRestore, onEdit, onAdd, onUndoDelete)
    }
}

@Composable
private fun TaskPaperHeader(view: PaperView, count: Int, canAdd: Boolean, onAdd: () -> Unit) {
    val today = LocalDate.now()
    val calendar = view == PaperView.CALENDAR
    val number = if (view == PaperView.TODAY) today.dayOfMonth else PaperView.entries.indexOf(view) + 1
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp)
                .background(if (calendar) EasyTodoColors.Red else Color.Transparent)
                .padding(start = 52.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!calendar) {
                Text(
                    text = number.toString().padStart(2, '0'),
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Black,
                    style = MaterialTheme.typography.headlineSmall,
                    color = EasyTodoColors.Red,
                )
            }
            Column(modifier = Modifier.weight(1f).padding(start = if (calendar) 0.dp else 8.dp)) {
                Text(
                    text = view.title,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (calendar) EasyTodoColors.PaperText else EasyTodoColors.Ink,
                )
                if (view == PaperView.TODAY) {
                    Text(
                        text = today.format(DateTimeFormatter.ofPattern("MM月·EEEE·yyyy", Locale.CHINA)),
                        style = MaterialTheme.typography.labelSmall,
                        color = EasyTodoColors.Ink2,
                    )
                }
            }
            if (!calendar) {
                Text("$count 项", style = MaterialTheme.typography.labelSmall, color = EasyTodoColors.Ink3)
                if (canAdd) {
                    IconButton(onClick = onAdd, modifier = Modifier.size(30.dp)) {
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
    onUndoDelete: (TodoTask) -> Unit,
) {
    if (state.tasks.isEmpty()) {
        EmptyPaperState(
            message = when (state.view) {
                PaperView.TRASH -> "回收站为空"
                else -> if (state.query.isBlank()) "${state.view.title}暂无安排，写下第一件事" else "没有匹配的任务"
            },
            hint = if (state.view == PaperView.TRASH) "删除的任务会保留在这里" else "点击添加待办",
            canAdd = state.view != PaperView.TRASH,
            onAdd = onAdd,
        )
    } else {
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
            items(state.tasks.size, key = { state.tasks[it].id }) { index ->
                val task = state.tasks[index]
                TaskRow(
                    task = task,
                    showRestore = state.view == PaperView.TRASH,
                    onToggle = { onToggle(task) },
                    onDelete = { onDelete(task); onUndoDelete(task) },
                    onRestore = { onRestore(task) },
                    onEdit = { onEdit(task) },
                )
            }
        }
    }
}

@Composable
private fun DayPaper(
    date: LocalDate,
    tasks: List<TodoTask>,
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
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
            items(tasks.size, key = { tasks[it].id }) { index ->
                val task = tasks[index]
                TaskRow(task, false, { onToggle(task) }, { onDelete(task) }, { onRestore(task) }, { onEdit(task) })
            }
        }
    }
}

@Composable
private fun TaskRow(
    task: TodoTask,
    showRestore: Boolean,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    onRestore: () -> Unit,
    onEdit: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 42.dp).clickable(onClick = onEdit)
            .padding(start = 52.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showRestore) {
            TextButton(onClick = onRestore, modifier = Modifier.height(30.dp), contentPadding = PaddingValues(horizontal = 8.dp)) {
                Text("恢复", style = MaterialTheme.typography.labelMedium)
            }
        } else {
            TaskCompletionCircle(task.isCompleted, onToggle)
        }
        Column(
            modifier = Modifier.weight(1f).padding(horizontal = 4.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                text = task.title,
                style = MaterialTheme.typography.bodyMedium,
                color = if (task.isCompleted) EasyTodoColors.Ink3 else EasyTodoColors.Ink,
                textDecoration = if (task.isCompleted) TextDecoration.LineThrough else null,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (task.note.isNotBlank()) {
                Text(task.note, style = MaterialTheme.typography.labelSmall, color = EasyTodoColors.Ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            task.dueAtMillis?.let { dueAt ->
                Text(
                    text = java.time.Instant.ofEpochMilli(dueAt).atZone(java.time.ZoneId.systemDefault())
                        .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")),
                    style = MaterialTheme.typography.labelSmall,
                    color = EasyTodoColors.Red,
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
private fun EmptyPaperState(message: String, hint: String, canAdd: Boolean, onAdd: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(start = 52.dp, end = 18.dp),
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

@Composable
private fun CanvasPaper(tasks: List<TodoTask>, onEdit: (TodoTask) -> Unit, onAdd: () -> Unit) {
    if (tasks.isEmpty()) {
        EmptyPaperState("画布暂无任务", "点击添加待办", true, onAdd)
        return
    }
    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 52.dp, end = 10.dp, top = 10.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(tasks.size, key = { tasks[it].id }) { index ->
                val task = tasks[index]
                Card(
                    onClick = { onEdit(task) },
                    colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = EasyTodoColors.Paper),
                ) {
                    Text(task.title, modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp), style = MaterialTheme.typography.bodyMedium, color = EasyTodoColors.Ink)
                }
            }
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
        if (narrow) return PaperPose(-width * 0.36f, height * 0.01f, -1.6f, 0.86f)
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
