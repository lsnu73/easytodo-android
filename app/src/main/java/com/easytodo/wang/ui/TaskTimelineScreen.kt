package com.easytodo.wang.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import kotlin.math.abs
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.easytodo.wang.data.CanvasLayoutStore
import com.easytodo.wang.data.RailLayout
import com.easytodo.wang.data.TaskRelations
import com.easytodo.wang.data.TodoTask
import com.easytodo.wang.ui.theme.EasyTodoColors
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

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
        TaskRelations.stepFamily(task.id, allTasks).mapNotNull { id -> allTasks.firstOrNull { it.id == id } }
    }
    Column(modifier = Modifier.fillMaxSize().testTag("timeline-paper")) {
        if (canvasMode) {
            CanvasPaper(
                allTasks = allTasks,
                layoutStore = null,
                scopeTaskIds = family.mapTo(mutableSetOf()) { it.id },
                onEdit = onEdit,
                onAddTask = onCanvasAddTask,
                onConnect = onCanvasConnect,
                onDisconnect = onCanvasDisconnect,
                onRemove = onCanvasRemove,
                onMessage = onMessage,
                headerActions = {
                    TextButton(
                        onClick = { onCanvasModeChange(false) },
                        modifier = Modifier.testTag("timeline-canvas-switch"),
                        contentPadding = PaddingValues(horizontal = 6.dp),
                    ) { Text("时间线", color = EasyTodoColors.PaperText) }
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("timeline-back-button"),
                        contentPadding = PaddingValues(horizontal = 6.dp),
                    ) { Text("返回", color = EasyTodoColors.PaperText) }
                },
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().height(74.dp).padding(start = 52.dp, end = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("序", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Black, color = EasyTodoColors.Red)
                Column(modifier = Modifier.weight(1f).padding(start = 10.dp)) {
                    Text(task.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("STEP TIMELINE", style = MaterialTheme.typography.labelSmall, color = EasyTodoColors.Ink3)
                }
                TextButton(onClick = { onCanvasModeChange(true) }, modifier = Modifier.testTag("timeline-canvas-switch")) {
                    Text("画布")
                }
                TextButton(onClick = onDismiss, modifier = Modifier.testTag("timeline-back-button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("返回")
                }
            }
            TimelineRail(family = family, onEdit = onEdit, onToggle = onToggle)
        }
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
    val railWidth = (44 + columns * 36).dp
    val graphHeight = rowHeight * family.size
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Box(modifier = Modifier.fillMaxWidth().height(graphHeight)) {
            Canvas(modifier = Modifier.width(railWidth).height(graphHeight).testTag("timeline-rail")
                .semantics { contentDescription = "时间线分支图，$columns 条轨道，点击圆圈完成任务" }
                .pointerInput(family, layout) {
                    detectTapGestures { offset ->
                        val index = (offset.y / rowHeight.toPx()).toInt()
                        val item = family.getOrNull(index) ?: return@detectTapGestures
                        val centerX = 32.dp.toPx() + (layout?.col?.get(item.id) ?: 0) * 36.dp.toPx()
                        val centerY = index * rowHeight.toPx() + rowHeight.toPx() / 2f
                        if (abs(offset.x - centerX) <= 22.dp.toPx() && abs(offset.y - centerY) <= 22.dp.toPx()) {
                            onToggle(item)
                        }
                    }
                }) {
                val laneX: (Int) -> Float = { column -> 32.dp.toPx() + column * 36.dp.toPx() }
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
                family.forEach { item ->
                    val done = item.isCompleted
                    val executable = done || TaskRelations.incompletePrerequisiteCount(item, family) == 0
                    val center = Offset(nodeX(item.id), nodeY(item.id))
                    drawCircle(if (done) EasyTodoColors.Green else EasyTodoColors.Paper, 13.dp.toPx(), center)
                    drawCircle(if (executable) EasyTodoColors.Green else EasyTodoColors.Ink2, 13.dp.toPx(), center, style = Stroke(2.dp.toPx()))
                }
            }
            Column(modifier = Modifier.fillMaxSize()) {
                family.forEachIndexed { index, item ->
                    Row(modifier = Modifier.fillMaxWidth().height(rowHeight), verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.width(railWidth))
                        Column(
                            modifier = Modifier.weight(1f).background(Color(0x18FFFFFF), RoundedCornerShape(4.dp))
                                .clickable { onEdit(item) }.padding(horizontal = 10.dp, vertical = 8.dp),
                        ) {
                            Text("${index + 1}. ${item.title}", style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                item.dueAtMillis?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("M/d HH:mm")) } ?: "未定时",
                                style = MaterialTheme.typography.labelSmall,
                                color = EasyTodoColors.Ink3,
                            )
                        }
                    }
                }
            }
        }
    }
}
