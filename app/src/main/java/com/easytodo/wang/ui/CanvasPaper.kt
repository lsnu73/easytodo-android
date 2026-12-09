package com.easytodo.wang.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.easytodo.wang.data.CanvasLayout
import com.easytodo.wang.data.CanvasLayoutMath
import com.easytodo.wang.data.CanvasLayoutStore
import com.easytodo.wang.data.CanvasPoint
import com.easytodo.wang.data.TaskRelations
import com.easytodo.wang.data.TodoTask
import com.easytodo.wang.ui.theme.EasyTodoColors
import android.os.SystemClock
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

private val CanvasCardWidth = 118.5.dp
private val CanvasCardHeight = 58.5.dp

@Composable
private fun CanvasExpandIcon(expanded: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = 2.2.dp.toPx()
        fun arrow(start: Offset, end: Offset) {
            drawLine(EasyTodoColors.Ink, start, end, stroke, StrokeCap.Round)
            val angle = atan2(end.y - start.y, end.x - start.x)
            val head = size.minDimension * 0.2f
            val spread = PI / 4
            listOf(angle - spread, angle + spread).forEach { headAngle ->
                drawLine(
                    EasyTodoColors.Ink,
                    end,
                    end + Offset(cos(headAngle+PI).toFloat() * head, sin(headAngle+PI).toFloat() * head),
                    stroke,
                    StrokeCap.Round,
                )
            }
        }
        val outerX = size.width * 0.16f
        val outerY = size.height * 0.16f
        val innerX = size.width * 0.38f
        val innerY = size.height * 0.38f
        val outerRight = size.width - outerX
        val outerBottom = size.height - outerY
        val innerRight = size.width - innerX
        val innerBottom = size.height - innerY
        if (expanded) {
            arrow(Offset(outerX, outerY), Offset(innerX, innerY))
            arrow(Offset(outerRight, outerY), Offset(innerRight, innerY))
            arrow(Offset(outerX, outerBottom), Offset(innerX, innerBottom))
            arrow(Offset(outerRight, outerBottom), Offset(innerRight, innerBottom))
        } else {
            arrow(Offset(innerX, innerY), Offset(outerX, outerY))
            arrow(Offset(innerRight, innerY), Offset(outerRight, outerY))
            arrow(Offset(innerX, innerBottom), Offset(outerX, outerBottom))
            arrow(Offset(innerRight, innerBottom), Offset(outerRight, outerBottom))
        }
    }
}

@Composable
fun CanvasPaperSurface(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .shadow(12.dp, RectangleShape)
            .background(Color(0xFFBAC3C6), RectangleShape)
            .border(1.5.dp, Color(0xFF8E9BA1), RectangleShape),
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(6.dp)
                .background(Color(0xFFF6F8F5), RectangleShape)
                .border(1.dp, Color(0xFFD4DCDA), RectangleShape)
                .drawBehind {
                    val step = 18.dp.toPx()
                    var y = step / 2
                    while (y < size.height) {
                        var x = step / 2
                        while (x < size.width) {
                            drawCircle(Color(0x557D8B99), 1.1.dp.toPx(), Offset(x, y))
                            x += step
                        }
                        y += step
                    }
                },
        ) {
            Column(modifier = Modifier.fillMaxSize(), content = content)
        }
    }
}

@Composable
fun CanvasPreview(cardCount: Int) {
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "EASYTODO · 纸页 05",
            style = MaterialTheme.typography.labelSmall,
            color = EasyTodoColors.Ink3,
            letterSpacing = 1.sp,
        )
        Row(modifier = Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("画", fontFamily = FontFamily.Serif, fontWeight = FontWeight.Black, style = MaterialTheme.typography.displaySmall, color = EasyTodoColors.Red)
            Text(
                text = "画布",
                modifier = Modifier.padding(start = 8.dp),
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleLarge,
                color = EasyTodoColors.Ink,
            )
        }
        Text(
            text = "$cardCount 张卡片",
            modifier = Modifier.padding(top = 6.dp),
            style = MaterialTheme.typography.labelMedium,
            color = EasyTodoColors.Ink2,
        )
        Column(
            modifier = Modifier.padding(top = 22.dp).fillMaxWidth(0.62f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            listOf(1f, 0.78f, 0.9f).forEach { fraction ->
                Box(
                    Modifier.fillMaxWidth(fraction).height(7.dp)
                        .background(EasyTodoColors.Ink3.copy(alpha = 0.22f), CircleShape),
                )
            }
        }
    }
}

@Composable
fun CanvasPaper(
    allTasks: List<TodoTask>,
    layoutStore: CanvasLayoutStore?,
    scopeTaskIds: Set<String>? = null,
    onEdit: (TodoTask) -> Unit,
    onAddTask: (String, (TodoTask) -> Unit) -> Unit,
    onConnect: (String, String) -> Unit,
    onDisconnect: (String, String?, String?) -> Unit,
    onRemove: (String, Set<String>) -> Unit,
    onMessage: (String) -> Unit,
    onSwipeBack: () -> Unit = {},
    onCardCountChange: (Int) -> Unit = {},
    headerActions: @Composable RowScope.() -> Unit = {},
) {
    var layout by remember { mutableStateOf(CanvasLayout()) }
    var loaded by remember { mutableStateOf(false) }
    var pickerOpen by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    var pendingConnection by remember { mutableStateOf<Pair<String, String>?>(null) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var boardSize by remember { mutableStateOf(IntSize.Zero) }
    val density = LocalDensity.current
    val canvasTasks = scopeTaskIds?.let { scope ->
        allTasks.filterNot { it.isDeleted || (it.id !in scope && it.id !in layout.cards) }
    } ?: allTasks
    val tasksById = canvasTasks.filterNot { it.isDeleted }.associateBy { it.id }
    val latestTasks by rememberUpdatedState(allTasks)
    val latestCanvasTasks by rememberUpdatedState(canvasTasks)
    val pendingTasks = remember { mutableStateMapOf<String, TodoTask>() }
    val knownTasks = (tasksById + pendingTasks).values.toList()
    val placedTasks = layout.cards.keys.mapNotNull { id -> knownTasks.firstOrNull { it.id == id } }
    LaunchedEffect(placedTasks.size) { onCardCountChange(placedTasks.size) }

    LaunchedEffect(layoutStore, scopeTaskIds) {
        val stored = layoutStore?.load() ?: CanvasLayout()
        val scoped = scopeTaskIds?.takeIf { it.isNotEmpty() }?.let { scope ->
            val initial = if (stored.cards.isEmpty()) {
                CanvasLayout(cards = CanvasLayoutMath.reset(TaskRelations.stepFamily(scope.first(), allTasks), 0f, 0f).cards)
            } else stored
            initial.copy(cards = initial.cards.filterKeys { it in scope })
        } ?: stored
        layout = scoped.copy(cards = scoped.cards + layout.cards.filterKeys { it in pendingTasks })
        loaded = true
    }
    LaunchedEffect(layout, loaded) {
        if (!loaded) return@LaunchedEffect
        delay(300)
        layoutStore?.save(layout)
    }
    LaunchedEffect(allTasks.map { it.id to it.isDeleted }, loaded) {
        if (!loaded) return@LaunchedEffect
        pendingTasks.keys.removeAll { id -> latestTasks.any { it.id == id } }
        layout = layout.copy(cards = layout.cards.filterKeys { id -> latestCanvasTasks.any { it.id == id } || id in pendingTasks })
    }

    fun placeFamily(task: TodoTask, anchor: Offset) {
        // 步骤族/前置链使用完整任务集，保证从步骤画布放置时也能带出链条上的全部待办。
        val familyTasks = (latestTasks + pendingTasks.values + task).distinctBy { it.id }
        val family = TaskRelations.stepFamily(task.id, familyTasks)
        val activeTasks = familyTasks.filterNot { it.isDeleted }.associateBy { it.id }
        val next = layout.cards.toMutableMap()
        pendingTasks[task.id] = task
        val idsToPlace = family.filter { it !in next && activeTasks.containsKey(it) }
        next.putAll(CanvasLayoutMath.placeNewCards(
            ids = idsToPlace,
            existing = next,
            anchor = CanvasPoint(anchor.x, anchor.y),
            viewportWidth = boardSize.width / density.density,
            viewportHeight = boardSize.height / density.density,
            pan = layout.pan,
            zoom = layout.zoom,
        ))
        layout = layout.copy(cards = next)
    }

    fun visibleCenter(): Offset {
        val zoom = layout.zoom
        return Offset(
            (boardSize.width / 2f - layout.pan.x * density.density) / zoom / density.density - CanvasCardWidth.value / 2f,
            (boardSize.height / 2f - layout.pan.y * density.density) / zoom / density.density - CanvasCardHeight.value / 2f,
        )
    }

    fun createTask(title: String) {
        onAddTask(title) { task -> placeFamily(task, visibleCenter()) }
        pickerOpen = false
    }

    fun resetLayout() {
        val width = boardSize.width / density.density
        val height = boardSize.height / density.density
        layout = CanvasLayoutMath.reset(placedTasks.map { it.id }, width, height)
        selectedIds = emptySet()
    }

    fun removeCards(ids: Set<String>) {
        val remaining = layout.cards.keys - ids
        layout = layout.copy(cards = layout.cards.filterKeys { it in remaining })
        selectedIds = selectedIds - ids
        ids.forEach { onRemove(it, remaining) }
        onMessage("已移除 ${ids.size} 张卡片，任务仍保留")
    }

    fun requestConnection(fromId: String, toId: String) {
        if (fromId == toId) return
        val latestById = (latestTasks + pendingTasks.values).associateBy { it.id }
        val target = latestById[toId] ?: tasksById[toId]
        val prerequisiteIds = (target?.prerequisiteIds.orEmpty() + fromId).distinct()
        val validationTasks = latestTasks + pendingTasks.values
        val validationError = TaskRelations.validatePrerequisites(toId, prerequisiteIds, validationTasks).firstOrNull()
        if (validationError != null) {
            onMessage(validationError)
            return
        }
        if (TaskRelations.timeOrderConflicts(toId, listOf(fromId), allTasks).isNotEmpty()) {
            pendingConnection = fromId to toId
        } else {
            onConnect(toId, fromId)
        }
    }

    @Composable
    fun Board(modifier: Modifier) {
        CanvasBoard(
            allTasks = canvasTasks,
            layout = layout,
            selectedIds = selectedIds,
            onLayout = { layout = it },
            onSelection = { selectedIds = it },
            onEdit = { expanded = false; onEdit(it) },
            onConnect = ::requestConnection,
            onDisconnect = onDisconnect,
            onBoardSize = { boardSize = it },
            onSwipeBack = onSwipeBack,
            modifier = modifier,
        )
    }

    Column(modifier = Modifier.fillMaxSize().testTag("canvas-paper")) {
        CanvasHeader(placedTasks.size, headerActions)
        Box(modifier = Modifier.fillMaxWidth().weight(1f).padding(8.dp)) {
            Board(Modifier.fillMaxSize().testTag("canvas-board"))
            CanvasTools(
                expanded = false,
                selectedCount = selectedIds.size,
                onPlace = { pickerOpen = true },
                onReset = ::resetLayout,
                onRemove = { removeCards(selectedIds) },
                onExpand = { expanded = true },
                onCollapse = { expanded = false },
                modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp),
            )
        }
    }

    if (expanded) {
        Dialog(onDismissRequest = { expanded = false }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
            CanvasPaperSurface(modifier = Modifier.fillMaxSize().testTag("canvas-expanded-surface")) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Board(Modifier.fillMaxSize().padding(8.dp).testTag("canvas-expanded-board"))
                    CanvasTools(
                        expanded = true,
                        selectedCount = selectedIds.size,
                        onPlace = { pickerOpen = true },
                        onReset = ::resetLayout,
                        onRemove = { removeCards(selectedIds) },
                        onExpand = { expanded = true },
                        onCollapse = { expanded = false },
                        modifier = Modifier.align(Alignment.BottomEnd).padding(18.dp),
                    )
                }
            }
        }
    }

    if (pickerOpen) {
        CanvasPickerDialog(
            tasks = allTasks.filterNot { it.isDeleted || it.id in layout.cards },
            onDismiss = { pickerOpen = false },
            onPick = { task ->
                placeFamily(task, visibleCenter())
                pickerOpen = false
            },
            onCreate = ::createTask,
        )
    }

    pendingConnection?.let { (fromId, toId) ->
        val conflicts = TaskRelations.timeOrderConflicts(toId, listOf(fromId), latestTasks)
        PaperConfirmDialog(
            title = ConfirmDialogCopy.TimeConflictTitle,
            message = ConfirmDialogCopy.canvasConnectionConflictMessage(conflicts),
            actions = listOf(
                PaperDialogAction(
                    label = ConfirmDialogCopy.ForceConnect,
                    primary = true,
                    onClick = {
                        onConnect(toId, fromId)
                        pendingConnection = null
                    },
                ),
                PaperDialogAction(label = ConfirmDialogCopy.Cancel, onClick = { pendingConnection = null }),
            ),
            onDismiss = { pendingConnection = null },
        )
    }
}

@Composable
private fun CanvasTools(
    expanded: Boolean,
    selectedCount: Int,
    onPlace: () -> Unit,
    onReset: () -> Unit,
    onRemove: () -> Unit,
    onExpand: () -> Unit,
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.End,
    ) {
        if (selectedCount > 0) {
            CanvasToolButton(
                description = "移除选中的 $selectedCount 张卡片",
                tag = "canvas-remove-selected",
                onClick = onRemove,
            ) {
                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(22.dp), tint = EasyTodoColors.Red)
            }
        }
        CanvasToolButton(description = "放置任务", tag = "canvas-place-button", onClick = onPlace) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(24.dp), tint = EasyTodoColors.Ink)
        }
        CanvasToolButton(description = "重置布局", tag = "canvas-reset-button", onClick = onReset) {
            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(22.dp), tint = EasyTodoColors.Ink)
        }
        CanvasToolButton(
            description = if (expanded) "收起画布" else "展开画布",
            tag = if (expanded) "canvas-collapse-button" else "canvas-expand-button",
            onClick = if (expanded) onCollapse else onExpand,
        ) {
            CanvasExpandIcon(expanded = expanded, modifier = Modifier.size(26.dp))
        }
    }
}

@Composable
private fun CanvasToolButton(description: String, tag: String, onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .shadow(3.dp, CircleShape)
            .background(Color.White, CircleShape)
            .border(1.dp, Color(0xFFCBD5D2), CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = description }
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun CanvasPickerDialog(
    tasks: List<TodoTask>,
    onDismiss: () -> Unit,
    onPick: (TodoTask) -> Unit,
    onCreate: (String) -> Unit,
) {
    var creating by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("放置任务") },
        text = {
            Column {
                if (tasks.isEmpty() && !creating) {
                    Text("没有可放置的待办，可在下方新建。", style = MaterialTheme.typography.bodyMedium, color = EasyTodoColors.Ink2)
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                        items(tasks, key = { it.id }) { task ->
                            Text(
                                text = task.title,
                                modifier = Modifier.fillMaxWidth().clickable { onPick(task) }.padding(horizontal = 4.dp, vertical = 14.dp)
                                    .testTag("canvas-pick-${task.id}")
                                    .semantics { contentDescription = "放置 ${task.title}" },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                if (creating) {
                    Row(
                        modifier = Modifier.padding(top = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("canvas-new-title"),
                            placeholder = { Text("新待办标题") },
                        )
                        TextButton(onClick = { onCreate(title) }, enabled = title.isNotBlank()) { Text("新建") }
                    }
                } else {
                    TextButton(
                        onClick = { creating = true },
                        modifier = Modifier.padding(top = 8.dp).testTag("canvas-show-create"),
                    ) { Text("+ 新建待办") }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("收起") } },
    )
}

@Composable
private fun CanvasHeader(taskCount: Int, headerActions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().height(64.dp).background(Color(0xFF637F97)).padding(start = 18.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("画", fontFamily = FontFamily.Serif, fontWeight = FontWeight.Black, style = MaterialTheme.typography.displaySmall, color = EasyTodoColors.PaperText)
        Column(Modifier.weight(1f).padding(start = 10.dp)) {
            Text("画布", fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, color = EasyTodoColors.PaperText)
            Text("连线表达先后", style = MaterialTheme.typography.labelSmall, color = Color(0xE6F5F0EA))
        }
        headerActions()
        Text("$taskCount 张", style = MaterialTheme.typography.labelMedium, color = EasyTodoColors.PaperText)
    }
}

private data class CanvasEdge(val from: String, val to: String, val parent: Boolean)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CanvasBoard(
    allTasks: List<TodoTask>,
    layout: CanvasLayout,
    selectedIds: Set<String>,
    onLayout: (CanvasLayout) -> Unit,
    onSelection: (Set<String>) -> Unit,
    onEdit: (TodoTask) -> Unit,
    onConnect: (String, String) -> Unit,
    onDisconnect: (String, String?, String?) -> Unit,
    onBoardSize: (IntSize) -> Unit,
    onSwipeBack: () -> Unit,
    modifier: Modifier,
) {
    val density = LocalDensity.current
    val tasksById = allTasks.filterNot { it.isDeleted }.associateBy { it.id }
    val placedTasks = layout.cards.keys.mapNotNull(tasksById::get)
    val currentLayout by rememberUpdatedState(layout)
    val currentTasks by rememberUpdatedState(tasksById)
    val currentSelection by rememberUpdatedState(selectedIds)
    val currentCallbacks by rememberUpdatedState(onEdit to onConnect)
    val currentSwipeBack by rememberUpdatedState(onSwipeBack)
    var boardSize by remember { mutableStateOf(IntSize.Zero) }
    val currentBoardSize by rememberUpdatedState(boardSize)
    var marquee by remember { mutableStateOf<Rect?>(null) }
    var connection by remember { mutableStateOf<Pair<String, Offset>?>(null) }
    var showDeleteId by remember { mutableStateOf<String?>(null) }
    val edges = remember(layout.cards, allTasks) {
        buildList {
            allTasks.filterNot { it.isDeleted }.forEach { task ->
                val to = layout.cards[task.id] ?: return@forEach
                task.parentId?.let { from -> layout.cards[from]?.let { add(CanvasEdge(from, task.id, true)) } }
                task.prerequisiteIds.forEach { from -> layout.cards[from]?.let { add(CanvasEdge(from, task.id, false)) } }
            }
        }
    }
    val currentEdges by rememberUpdatedState(edges)

    fun toWorld(point: Offset): Offset = Offset(
        (point.x - currentLayout.pan.x * density.density) / currentLayout.zoom / density.density,
        (point.y - currentLayout.pan.y * density.density) / currentLayout.zoom / density.density,
    )

    Box(modifier = modifier.clipToBounds()
        .onSizeChanged { boardSize = it; onBoardSize(it) }
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val downTime = SystemClock.uptimeMillis()
                var mode = "idle"
                var moved = false
                var longPressHandled = false
                var start = down.position
                var last = down.position
                var totalDrag = Offset.Zero
                var hitEdge: CanvasEdge? = null
                var pinchCentroid = Offset.Zero
                var pinchDistance = 100f
                var pinchZoom = 1f
                var pinchPan = Offset.Zero

                fun hitCard(point: Offset): String? = currentLayout.cards.entries.lastOrNull { (_, position) ->
                    point.x >= position.x && point.x <= position.x + CanvasCardWidth.value &&
                        point.y >= position.y && point.y <= position.y + CanvasCardHeight.value
                }?.key

                fun edgeAt(point: Offset): CanvasEdge? = currentEdges.lastOrNull { edge ->
                    val from = currentLayout.cards[edge.from] ?: return@lastOrNull false
                    val to = currentLayout.cards[edge.to] ?: return@lastOrNull false
                    val startPoint = Offset(from.x + CanvasCardWidth.value, from.y + CanvasCardHeight.value / 2)
                    val endPoint = Offset(max(3f, to.x - 3f), to.y + CanvasCardHeight.value / 2)
                    val dx = max(30f, abs(endPoint.x - startPoint.x) * 0.45f)
                    var previous = startPoint
                    for (step in 1..24) {
                        val next = Offset(
                            (1 - step / 24f) * (1 - step / 24f) * (1 - step / 24f) * startPoint.x + 3 * (1 - step / 24f) * (1 - step / 24f) * (step / 24f) * (startPoint.x + dx) + 3 * (1 - step / 24f) * (step / 24f) * (step / 24f) * (endPoint.x - dx) + (step / 24f) * (step / 24f) * (step / 24f) * endPoint.x,
                            (1 - step / 24f) * (1 - step / 24f) * (1 - step / 24f) * startPoint.y + 3 * (1 - step / 24f) * (1 - step / 24f) * (step / 24f) * startPoint.y + 3 * (1 - step / 24f) * (step / 24f) * (step / 24f) * endPoint.y + (step / 24f) * (step / 24f) * (step / 24f) * endPoint.y,
                        )
                        if (distanceToSegment(point, previous, next) < 10f) return@lastOrNull true
                        previous = next
                    }
                    false
                }

                val worldDown = toWorld(down.position)
                if (hitCard(worldDown) != null) {
                    mode = "idle"
                } else {
                    val edge = edgeAt(worldDown)
                    if (edge != null) {
                        mode = "edge"
                        hitEdge = edge
                    } else {
                        mode = "pending"
                    }
                }

                while (mode != "idle") {
                    if (mode == "pending" && !moved && SystemClock.uptimeMillis() - downTime >= viewConfiguration.longPressTimeoutMillis) {
                        longPressHandled = true
                        mode = "marquee"
                        marquee = marqueeRect(worldDown, worldDown)
                        onSelection(currentLayout.cards.keys)
                    }
                    val event = awaitPointerEvent()
                    val pressed = event.changes.count { it.pressed }
                    if (pressed >= 2 && mode != "pinch") {
                        mode = "pinch"
                        val points = event.changes.filter { it.pressed }
                        pinchCentroid = Offset(points.map { it.position.x }.average().toFloat(), points.map { it.position.y }.average().toFloat())
                        pinchZoom = currentLayout.zoom
                        pinchDistance = max(1f, hypot(points[0].position.x - points[1].position.x, points[0].position.y - points[1].position.y))
                        pinchPan = currentLayout.pan.let { Offset(it.x * density.density, it.y * density.density) }
                        event.changes.forEach { it.consume() }
                        continue
                    }
                    if (pressed == 0) {
                        // 空白点击必须由画布自身消费，避免向上冒泡触发纸张级联关闭。
                        event.changes.forEach { it.consume() }
                        break
                    }
                    val change = event.changes.first()
                    if (mode == "pinch") {
                        val points = event.changes.filter { it.pressed }
                        if (points.size >= 2) {
                            val centroid = Offset(points.map { it.position.x }.average().toFloat(), points.map { it.position.y }.average().toFloat())
                            val distance = hypot(points[0].position.x - points[1].position.x, points[0].position.y - points[1].position.y)
                            val newZoom = (pinchZoom * distance / pinchDistance).coerceIn(0.5f, 2.5f)
                            val world = Offset((pinchCentroid.x - pinchPan.x) / pinchZoom / density.density, (pinchCentroid.y - pinchPan.y) / pinchZoom / density.density)
                            val pan = Offset(centroid.x - world.x * newZoom * density.density, centroid.y - world.y * newZoom * density.density)
                            onLayout(currentLayout.copy(zoom = newZoom, pan = CanvasPoint(pan.x / density.density, pan.y / density.density)))
                        }
                    } else {
                        val delta = change.position - last
                        totalDrag += delta
                        last = change.position
                        if (mode == "pending" && abs(totalDrag.x) + abs(totalDrag.y) > viewConfiguration.touchSlop) {
                            moved = true
                            mode = "marquee"
                        }
                        if (mode == "marquee") {
                            if (!longPressHandled && totalDrag.x < -48 * density.density && abs(totalDrag.x) > abs(totalDrag.y) * 2f) {
                                mode = "swipeBack"
                                marquee = null
                            } else {
                                marquee = marqueeRect(worldDown, toWorld(change.position))
                            }
                        }
                    }
                    event.changes.forEach { it.consume() }
                }

                val worldUp = toWorld(last)
                when (mode) {
                    "pending" -> {
                        if (SystemClock.uptimeMillis() - downTime >= viewConfiguration.longPressTimeoutMillis) {
                            onSelection(currentLayout.cards.keys)
                        } else {
                            onSelection(emptySet())
                        }
                    }
                    "swipeBack" -> currentSwipeBack()
                    "edge" -> {
                        val isTap = totalDrag.getDistance() <= viewConfiguration.touchSlop &&
                            SystemClock.uptimeMillis() - downTime < viewConfiguration.longPressTimeoutMillis
                        if (isTap) {
                            val edge = hitEdge ?: currentEdges.lastOrNull { edgeAt(worldUp) == it }
                            edge?.let { onDisconnect(it.to, if (it.parent) it.from else null, if (!it.parent) it.from else null) }
                        }
                    }
                    "marquee" -> {
                        val rect = marquee
                        if (rect != null && rect.width > 4f && rect.height > 4f) {
                            onSelection(currentLayout.cards.filterValues { rect.overlaps(Rect(it.x, it.y, it.x + CanvasCardWidth.value, it.y + CanvasCardHeight.value)) }.keys)
                        } else if (!longPressHandled) {
                            onSelection(emptySet())
                        }
                        marquee = null
                    }
                }
            }
        }) {
        Canvas(Modifier.fillMaxSize()) {
            fun screen(point: CanvasPoint) = Offset(point.x * layout.zoom * density.density + layout.pan.x * density.density, point.y * layout.zoom * density.density + layout.pan.y * density.density)
            edges.forEach { edge ->
                val from = layout.cards[edge.from] ?: return@forEach
                val to = layout.cards[edge.to] ?: return@forEach
                val start = screen(CanvasPoint(from.x + CanvasCardWidth.value, from.y + CanvasCardHeight.value / 2))
                val end = screen(CanvasPoint(max(3f, to.x - 3f), to.y + CanvasCardHeight.value / 2))
                val dx = max(30f * density.density, abs(end.x - start.x) * 0.45f)
                val path = Path().apply { moveTo(start.x, start.y); cubicTo(start.x + dx, start.y, end.x - dx, end.y, end.x, end.y) }
                drawPath(path, if (edge.parent) Color(0xB32F5D8A) else Color(0xFFC0CAC1), style = Stroke(2.2.dp.toPx()))
                drawCircle(if (edge.parent) Color(0xB32F5D8A) else Color(0xFFC0CAC1), 3.dp.toPx(), end)
            }
            connection?.let { (fromId, world) ->
                val from = layout.cards[fromId] ?: return@let
                val start = screen(CanvasPoint(from.x + CanvasCardWidth.value, from.y + CanvasCardHeight.value / 2))
                val end = screen(CanvasPoint(world.x, world.y))
                drawLine(EasyTodoColors.Brass, start, end, 2.dp.toPx())
            }
            marquee?.let { rect ->
                val topLeft = screen(CanvasPoint(rect.left, rect.top))
                val size = androidx.compose.ui.geometry.Size(rect.width * layout.zoom * density.density, rect.height * layout.zoom * density.density)
                drawRect(EasyTodoColors.Red.copy(alpha = 0.12f), topLeft, size)
                drawRect(EasyTodoColors.Red, topLeft, size, style = Stroke(1.5.dp.toPx()))
            }
        }
        if (placedTasks.isEmpty()) {
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("按「+ 放置任务」", style = MaterialTheme.typography.bodyMedium, color = EasyTodoColors.Ink3)
                Text("把待办贴上白板", style = MaterialTheme.typography.bodyMedium, color = EasyTodoColors.Ink3)
            }
        }
        placedTasks.forEach { task ->
            val position = layout.cards[task.id] ?: return@forEach
            val blocked = TaskRelations.incompletePrerequisiteCount(task, allTasks)
            val status = when {
                task.isCompleted -> "✓ 已完成"
                blocked > 0 -> "↳ 等 $blocked 项"
                else -> "可执行 · 解锁 ${TaskRelations.unlockedCount(task, allTasks)} 项"
            }
            val executable = !task.isCompleted && blocked == 0
            val selected = task.id in selectedIds
            val dueText = task.dueAtMillis?.let {
                Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault())
                    .format(DateTimeFormatter.ofPattern("M/d HH:mm"))
            }
            Card(
                modifier = Modifier.offset { IntOffset(((position.x * layout.zoom + layout.pan.x) * density.density).roundToInt(), ((position.y * layout.zoom + layout.pan.y) * density.density).roundToInt()) }
                    .width((CanvasCardWidth.value * layout.zoom).dp)
                    .height((CanvasCardHeight.value * layout.zoom).dp)
                    .border(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) EasyTodoColors.Red else if (executable || task.isCompleted) Color(0xFF7FD1A2) else Color(0xFFE1E6DF),
                        shape = RoundedCornerShape((9 * layout.zoom).dp),
                    )
                    .combinedClickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { onSelection(setOf(task.id)) },
                        onDoubleClick = { currentTasks[task.id]?.let { currentCallbacks.first(it) } },
                    )
                    .pointerInput(task.id) {
                        var dragIds = emptySet<String>()
                        var startPositions = emptyMap<String, CanvasPoint>()
                        var accumulated = Offset.Zero
                        var dragZoom = 1f
                        var minX = 0f
                        var minY = 0f
                        var maxX = 0f
                        var maxY = 0f
                        detectDragGestures(
                            onDragStart = {
                                dragIds = if (task.id in currentSelection) currentSelection + task.id else setOf(task.id)
                                onSelection(dragIds)
                                dragZoom = currentLayout.zoom
                                startPositions = dragIds.mapNotNull { id ->
                                    currentLayout.cards[id]?.let { id to it }
                                }.toMap()
                                accumulated = Offset.Zero
                                minX = -currentLayout.pan.x / dragZoom
                                minY = -currentLayout.pan.y / dragZoom
                                maxX = minX + currentBoardSize.width / density.density / dragZoom - CanvasCardWidth.value
                                maxY = minY + currentBoardSize.height / density.density / dragZoom - CanvasCardHeight.value
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                accumulated += Offset(
                                    dragAmount.x / density.density / dragZoom,
                                    dragAmount.y / density.density / dragZoom,
                                )
                                val leaderStart = startPositions[task.id] ?: return@detectDragGestures
                                val targetX = if (maxX >= minX) {
                                    (leaderStart.x + accumulated.x).coerceIn(minX + 2f, maxX - 2f)
                                } else {
                                    leaderStart.x
                                }
                                val targetY = if (maxY >= minY) {
                                    (leaderStart.y + accumulated.y).coerceIn(minY + 2f, maxY - 2f)
                                } else {
                                    leaderStart.y
                                }
                                val move = Offset(targetX - leaderStart.x, targetY - leaderStart.y)
                                val next = currentLayout.cards.toMutableMap()
                                startPositions.forEach { (id, point) ->
                                    next[id] = CanvasPoint(point.x + move.x, point.y + move.y)
                                }
                                onLayout(currentLayout.copy(cards = next))
                            },
                        )
                    }
                    .testTag("canvas-card-${task.id}")
                    .semantics {
                        contentDescription = "画布卡片 ${task.title}"
                        stateDescription = if (selected) "已选择" else "未选择"
                    },
                shape = RoundedCornerShape((9 * layout.zoom).dp),
                colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = if (executable || task.isCompleted) Color(0xFFACE8C4) else Color(0xFFFDFCF7)),
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(
                            start = (9 * layout.zoom).dp,
                            end = (22 * layout.zoom).dp,
                            top = (5 * layout.zoom).dp,
                            bottom = (5 * layout.zoom).dp,
                        ),
                    ) {
                        Text(
                            task.title,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (task.isCompleted) EasyTodoColors.Ink3 else EasyTodoColors.Ink,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = dueText?.let { "$it · $status" } ?: status,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (blocked > 0 || task.isCompleted) EasyTodoColors.Ink3 else EasyTodoColors.Green,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(
                        modifier = Modifier.align(Alignment.CenterEnd)
                            .size((30 * layout.zoom).dp)
                            .pointerInput(task.id) {
                                var world = Offset.Zero
                                detectDragGestures(
                                    onDragStart = {
                                        val point = currentLayout.cards[task.id]
                                        if (point != null) {
                                            world = Offset(point.x + CanvasCardWidth.value, point.y + CanvasCardHeight.value / 2)
                                            connection = task.id to world
                                        }
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        world += Offset(
                                            dragAmount.x / currentLayout.zoom / density.density,
                                            dragAmount.y / currentLayout.zoom / density.density,
                                        )
                                        connection = task.id to world
                                    },
                                    onDragEnd = {
                                        val target = currentLayout.cards.entries.lastOrNull { (id, point) ->
                                            id != task.id && world.x >= point.x && world.x <= point.x + CanvasCardWidth.value &&
                                                world.y >= point.y && world.y <= point.y + CanvasCardHeight.value
                                        }?.key
                                        if (target != null) currentCallbacks.second(task.id, target)
                                        connection = null
                                    },
                                    onDragCancel = { connection = null },
                                )
                            }
                            .testTag("canvas-port-${task.id}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier.size((16 * layout.zoom).dp)
                                .background(EasyTodoColors.Brass, CircleShape)
                                .border(1.5.dp, EasyTodoColors.Paper, CircleShape),
                        )
                    }
                }
            }
        }
    }
}

private fun marqueeRect(a: Offset, b: Offset): Rect = Rect(
    left = minOf(a.x, b.x),
    top = minOf(a.y, b.y),
    right = maxOf(a.x, b.x),
    bottom = maxOf(a.y, b.y),
)

private fun distanceToSegment(point: Offset, start: Offset, end: Offset): Float {
    val dx = end.x - start.x
    val dy = end.y - start.y
    val lengthSquared = dx * dx + dy * dy
    if (lengthSquared == 0f) return (point - start).getDistance()
    val t = ((point.x - start.x) * dx + (point.y - start.y) * dy) / lengthSquared
    val clamped = t.coerceIn(0f, 1f)
    return (point - Offset(start.x + clamped * dx, start.y + clamped * dy)).getDistance()
}
