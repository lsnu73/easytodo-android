package com.easytodo.wang.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.easytodo.wang.data.CanvasLayoutStore
import com.easytodo.wang.data.RailLayout
import com.easytodo.wang.data.TaskRelations
import com.easytodo.wang.data.TodoTask
import com.easytodo.wang.ui.theme.EasyTodoColors
import kotlin.math.abs

private val TimelineBlue = Color(0xFF2F5D8A)
private val TimelineLine = Color(0xFFB9C9D6)
private val TimelinePaper = Color(0xFFF8F2E7)
private val TimelineBorder = Color(0xFFD8CDB8)
private val TimelineRailInset = 60.dp
private val TimelineLaneGap = 36.dp

/** 时间线纸：与电脑端一致，使用素色纸面而不是横格活页纸。 */
@Composable
fun TimelinePaperSurface(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Box(
        modifier = modifier
            .shadow(12.dp, RectangleShape)
            .background(TimelinePaper, RectangleShape)
            .border(1.dp, TimelineBorder, RectangleShape),
    ) {
        Column(modifier = Modifier.fillMaxSize(), content = content)
    }
}

@Composable
fun TaskTimelineScreen(
    task: TodoTask,
    allTasks: List<TodoTask>,
    canvasLayoutStore: CanvasLayoutStore?,
    onEdit: (TodoTask) -> Unit,
    onToggle: (TodoTask) -> Unit,
    onDismiss: () -> Unit,
    onCanvasAddTask: (String, (TodoTask) -> Unit) -> Unit,
    onCanvasConnect: (String, String) -> Unit,
    onCanvasDisconnect: (String, String?, String?) -> Unit,
    onCanvasRemove: (String, Set<String>) -> Unit,
    onMessage: (String) -> Unit,
    canvasMode: Boolean,
    onCanvasModeChange: (Boolean) -> Unit,
) {
    val family = remember(task.id, allTasks) {
        TaskRelations.timelineFamily(task.id, allTasks).mapNotNull { id -> allTasks.firstOrNull { it.id == id } }
    }
    // 会话内冻结画布范围：断开连线只移除边，不把后置任务从画布上抹掉。
    val scopeTaskIds = remember(task.id) {
        TaskRelations.timelineFamily(task.id, allTasks).toSet()
    }
    val currentFamily by rememberUpdatedState(family)
    val currentOnToggle by rememberUpdatedState(onToggle)
    var blockedToggle by remember { mutableStateOf<TodoTask?>(null) }
    val requestToggle: (TodoTask) -> Unit = remember {
        { item ->
            if (!item.isCompleted && TaskRelations.incompletePrerequisiteCount(item, currentFamily) > 0) {
                blockedToggle = item
            } else {
                currentOnToggle(item)
            }
        }
    }
    Column(modifier = Modifier.fillMaxSize().testTag("timeline-paper")) {
        if (canvasMode) {
            CanvasPaper(
                allTasks = allTasks,
                layoutStore = null,
                scopeTaskIds = scopeTaskIds,
                onEdit = onEdit,
                onAddTask = onCanvasAddTask,
                onConnect = onCanvasConnect,
                onDisconnect = onCanvasDisconnect,
                onRemove = onCanvasRemove,
                onMessage = onMessage,
                headerActions = {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("timeline-back-button"),
                        contentPadding = PaddingValues(horizontal = 6.dp),
                    ) { Text("关闭", color = EasyTodoColors.PaperText) }
                    TextButton(
                        onClick = { onCanvasModeChange(false) },
                        modifier = Modifier.testTag("timeline-canvas-switch"),
                        contentPadding = PaddingValues(horizontal = 6.dp),
                    ) { Text("⇋ 时间线", color = EasyTodoColors.PaperText) }
                },
            )
        } else {
            Column(
                modifier = Modifier.fillMaxSize()
                    // 空白点击只吞掉事件，不关闭任何纸张。
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
            ) {
                TimelineHeader(onCanvasModeChange = onCanvasModeChange, onDismiss = onDismiss)
                TimelineRail(family = family, onEdit = onEdit, onToggle = requestToggle)
            }
        }
    }

    blockedToggle?.let { target ->
        val blockers = TaskRelations.incompleteBlockers(target, family)
        AlertDialog(
            onDismissRequest = { blockedToggle = null },
            title = { Text("前置任务未完成") },
            text = {
                Text("「${target.title}」还有 ${blockers.size} 项前置或父任务未完成。")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        blockedToggle = null
                        blockers.forEach { id -> family.firstOrNull { it.id == id }?.let(onToggle) }
                        onToggle(target)
                    },
                    modifier = Modifier.testTag("timeline-complete-all"),
                ) { Text("一键完成") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { blockedToggle = null }) { Text("取消") }
                    TextButton(
                        onClick = {
                            blockedToggle = null
                            onToggle(target)
                        },
                        modifier = Modifier.testTag("timeline-complete-force"),
                    ) { Text("强制完成") }
                }
            },
        )
    }
}

@Composable
private fun TimelineHeader(onCanvasModeChange: (Boolean) -> Unit, onDismiss: () -> Unit) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "时间线·分步",
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Black,
                style = MaterialTheme.typography.titleLarge,
                color = TimelineBlue,
            )
            Spacer(modifier = Modifier.weight(1f))
            TextButton(
                onClick = { onCanvasModeChange(true) },
                modifier = Modifier.testTag("timeline-canvas-switch"),
                contentPadding = PaddingValues(horizontal = 8.dp),
            ) {
                Text("⇄ 画布", color = TimelineBlue, style = MaterialTheme.typography.labelMedium)
            }
            IconButton(onClick = onDismiss, modifier = Modifier.testTag("timeline-back-button")) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = "关闭时间线",
                    modifier = Modifier.size(18.dp),
                    tint = TimelineBlue,
                )
            }
        }
        Box(
            modifier = Modifier.padding(horizontal = 12.dp).fillMaxWidth().height(1.5.dp)
                .background(TimelineLine),
        )
    }
}

@Composable
private fun TimelineRail(family: List<TodoTask>, onEdit: (TodoTask) -> Unit, onToggle: (TodoTask) -> Unit) {
    val ids = family.map { it.id }
    val rowIndex = ids.withIndex().associate { (index, id) -> id to index }
    val byId = family.associateBy { it.id }
    val edges = buildList {
        family.forEach { item ->
            item.parentId?.takeIf { it in byId }?.let { add(it to item.id) }
            item.prerequisiteIds.filter { it in byId }.forEach { add(it to item.id) }
        }
    }.distinct()
    val layout = remember(ids, edges) { RailLayout.layout(ids, edges) }
    val columns = (layout?.lanes ?: 1).coerceAtLeast(1)
    val rowHeight = 76.dp
    val railWidth = (TimelineRailInset + TimelineLaneGap * (columns - 1) + 24.dp)
    val graphHeight = rowHeight * family.size
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Box(modifier = Modifier.fillMaxWidth().height(graphHeight)) {
            Canvas(
                modifier = Modifier.width(railWidth).height(graphHeight).testTag("timeline-rail")
                    .semantics { contentDescription = "时间线分支图，$columns 条轨道，点击圆圈完成任务" }
                    .pointerInput(family, layout) {
                        detectTapGestures { offset ->
                            val index = (offset.y / rowHeight.toPx()).toInt()
                            val item = family.getOrNull(index) ?: return@detectTapGestures
                            val centerX = TimelineRailInset.toPx() + (layout?.col?.get(item.id) ?: 0) * TimelineLaneGap.toPx()
                            val centerY = index * rowHeight.toPx() + rowHeight.toPx() / 2f
                            if (abs(offset.x - centerX) <= 22.dp.toPx() && abs(offset.y - centerY) <= 22.dp.toPx()) {
                                onToggle(item)
                            }
                        }
                    },
            ) {
                val laneX: (Int) -> Float = { column -> TimelineRailInset.toPx() + column * TimelineLaneGap.toPx() }
                val nodeX: (String) -> Float = { id -> laneX(layout?.col?.get(id) ?: 0) }
                val nodeY: (String) -> Float = { id -> rowIndex.getValue(id) * rowHeight.toPx() + rowHeight.toPx() / 2f }
                fun ready(id: String): Boolean = byId[id]?.let {
                    it.isCompleted || TaskRelations.incompletePrerequisiteCount(it, family) == 0
                } == true
                val orderedEdges = edges.sortedBy { ready(it.first) }
                orderedEdges.forEach { (fromId, toId) ->
                    val lane = layout?.lane?.get(fromId to toId) ?: 0
                    val x = laneX(lane)
                    val start = Offset(nodeX(fromId), nodeY(fromId))
                    val end = Offset(nodeX(toId), nodeY(toId))
                    val bend = minOf(20.dp.toPx(), (end.y - start.y) / 2f)
                    val path = Path().apply {
                        moveTo(start.x, start.y)
                        lineTo(start.x, start.y + (if (start.x == x) 0f else bend))
                        if (start.x != x) cubicTo(start.x, start.y + bend, x, start.y + bend, x, start.y + bend * 2)
                        lineTo(x, end.y - (if (end.x == x) 0f else bend))
                        if (end.x != x) cubicTo(x, end.y - bend, end.x, end.y - bend, end.x, end.y)
                        lineTo(end.x, end.y)
                    }
                    drawPath(path, if (ready(fromId)) EasyTodoColors.Green else EasyTodoColors.Ink3, style = Stroke(2.2.dp.toPx()))
                }
                val dashed = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))
                family.forEach { item ->
                    val done = item.isCompleted
                    val executable = done || TaskRelations.incompletePrerequisiteCount(item, family) == 0
                    val center = Offset(nodeX(item.id), nodeY(item.id))
                    drawCircle(if (done) EasyTodoColors.Green else TimelinePaper, 13.dp.toPx(), center)
                    drawCircle(
                        color = when {
                            done || executable -> EasyTodoColors.Green
                            else -> EasyTodoColors.Ink3
                        },
                        radius = 13.dp.toPx(),
                        center = center,
                        style = Stroke(
                            width = if (done || executable) 2.2.dp.toPx() else 1.8.dp.toPx(),
                            pathEffect = if (done || executable) null else dashed,
                        ),
                    )
                }
            }
            Column(modifier = Modifier.fillMaxSize()) {
                family.forEachIndexed { index, item ->
                    Row(
                        modifier = Modifier.fillMaxWidth().height(rowHeight),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(modifier = Modifier.width(railWidth))
                        Row(
                            modifier = Modifier.weight(1f).padding(end = 12.dp)
                                .background(Color(0x0DFFFFFF), RoundedCornerShape(4.dp))
                                .clickable { onEdit(item) }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${index + 1}",
                                modifier = Modifier.width(40.dp),
                                style = MaterialTheme.typography.headlineMedium.copy(fontSize = 24.sp),
                                fontWeight = FontWeight.Medium,
                                color = EasyTodoColors.Ink2,
                                textAlign = TextAlign.Center,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = EasyTodoColors.Ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val blocked = TaskRelations.incompletePrerequisiteCount(item, family)
                                Text(
                                    text = when {
                                        item.isCompleted -> "✓ 已完成"
                                        blocked > 0 -> "↳ 等 $blocked 项"
                                        else -> "可执行 · 解锁 ${TaskRelations.unlockedCount(item, family)} 项"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (item.isCompleted || blocked == 0) EasyTodoColors.Green else EasyTodoColors.Ink3,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}