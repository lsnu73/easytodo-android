package com.easytodo.wang.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.easytodo.wang.data.TaskRelations
import com.easytodo.wang.data.TodoTask
import com.easytodo.wang.ui.theme.EasyTodoColors
import java.time.Instant
import java.time.ZoneId

@Composable
fun TaskTimelineScreen(
    task: TodoTask,
    allTasks: List<TodoTask>,
    onEdit: (TodoTask) -> Unit,
    onToggle: (TodoTask) -> Unit,
    onDismiss: () -> Unit,
) {
    val family = remember(task.id, allTasks) {
        TaskRelations.stepFamily(task.id, allTasks).mapNotNull { id -> allTasks.firstOrNull { it.id == id } }
    }
    var canvasMode by remember(task.id) { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxSize().testTag("timeline-paper")) {
        Row(
            modifier = Modifier.fillMaxWidth().height(74.dp).padding(start = 52.dp, end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("序", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Black, color = EasyTodoColors.Red)
            Column(modifier = Modifier.weight(1f).padding(start = 10.dp)) {
                Text(task.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (canvasMode) "RELATION CANVAS" else "STEP TIMELINE", style = MaterialTheme.typography.labelSmall, color = EasyTodoColors.Ink3)
            }
            TextButton(onClick = { canvasMode = !canvasMode }, modifier = Modifier.testTag("timeline-canvas-switch")) {
                Text(if (canvasMode) "时间线" else "画布")
            }
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("timeline-back-button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("返回")
            }
        }
        if (canvasMode) {
            RelationCanvas(tasks = family, onEdit = onEdit, modifier = Modifier.weight(1f))
        } else {
            LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth().padding(start = 40.dp, end = 16.dp)) {
                itemsIndexed(family) { index, item ->
                    Row(modifier = Modifier.fillMaxWidth().height(76.dp), verticalAlignment = Alignment.CenterVertically) {
                        Canvas(modifier = Modifier.width(40.dp).height(76.dp)) {
                            val x = 18.dp.toPx()
                            val y = size.height / 2
                            if (index > 0) drawLine(EasyTodoColors.Green, Offset(x, 0f), Offset(x, y), 2.dp.toPx())
                            if (index < family.lastIndex) drawLine(EasyTodoColors.Ink3, Offset(x, y), Offset(x, size.height), 2.dp.toPx())
                            drawCircle(if (item.isCompleted) EasyTodoColors.Green else EasyTodoColors.Paper, 13.dp.toPx(), Offset(x, y))
                            drawCircle(if (item.isCompleted) EasyTodoColors.Green else EasyTodoColors.Ink2, 13.dp.toPx(), Offset(x, y), style = Stroke(2.dp.toPx()))
                        }
                        Column(
                            modifier = Modifier.weight(1f).background(Color(0x18FFFFFF), RoundedCornerShape(4.dp))
                                .clickable { onEdit(item) }.padding(horizontal = 10.dp, vertical = 8.dp),
                        ) {
                            Text("${index + 1}. ${item.title}", style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                item.dueAtMillis?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).format(java.time.format.DateTimeFormatter.ofPattern("M/d HH:mm")) } ?: "未定时",
                                style = MaterialTheme.typography.labelSmall,
                                color = EasyTodoColors.Ink3,
                            )
                        }
                        Box(
                            modifier = Modifier.padding(start = 6.dp).size(28.dp).background(
                                if (item.isCompleted) EasyTodoColors.Green else EasyTodoColors.Ink3.copy(alpha = 0.2f), CircleShape,
                            ).clickable { onToggle(item) }.testTag("timeline-toggle-${item.id}"),
                            contentAlignment = Alignment.Center,
                        ) { Text(if (item.isCompleted) "✓" else "○", color = if (item.isCompleted) Color.White else EasyTodoColors.Ink2) }
                    }
                }
            }
        }
    }
}

@Composable
private fun RelationCanvas(tasks: List<TodoTask>, onEdit: (TodoTask) -> Unit, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier = modifier.background(Color(0xFFF4F3EC))) {
        val columns = if (maxWidth >= 380.dp) 2 else 1
        val rows = (tasks.size + columns - 1) / columns
        val positions = remember(tasks.map { it.id }, columns) {
            tasks.mapIndexed { index, item -> item.id to Offset(if (index % columns == 0) 24f else 190f, 24f + (index / columns) * 104f) }
        }.toMap()
        Box(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Canvas(modifier = Modifier.fillMaxWidth().height((rows * 104 + 48).dp)) {
                tasks.forEach { item ->
                    (listOfNotNull(item.parentId) + item.prerequisiteIds).distinct().forEach { prerequisite -> positions[prerequisite]?.let { from ->
                        positions[item.id]?.let { to ->
                            drawLine(
                                EasyTodoColors.Ink3,
                                Offset((from.x + 75f).dp.toPx(), (from.y + 32f).dp.toPx()),
                                Offset((to.x + 75f).dp.toPx(), (to.y + 32f).dp.toPx()),
                                2.dp.toPx(),
                            )
                        }
                    } }
                }
            }
            tasks.forEach { item ->
                val position = positions.getValue(item.id)
                Column(
                    modifier = Modifier.offset(position.x.dp, position.y.dp).width(150.dp).height(64.dp)
                        .background(Color.White, RoundedCornerShape(6.dp)).border(1.dp, EasyTodoColors.Ink3, RoundedCornerShape(6.dp))
                        .clickable { onEdit(item) }.padding(8.dp),
                ) {
                    Text(item.title, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        if (item.isCompleted) "已完成" else "点击查看",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (item.isCompleted) EasyTodoColors.Green else EasyTodoColors.Ink3,
                    )
                }
            }
        }
    }
}
