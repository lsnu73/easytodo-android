package com.easytodo.wang.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.easytodo.wang.data.TodoTask
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskEditorScreen(
    task: TodoTask?,
    onSave: (String, String, Long?) -> Unit,
    onDelete: (TodoTask) -> Unit,
    onDismiss: () -> Unit,
) {
    val zoneId = ZoneId.systemDefault()
    var title by remember(task?.id) { mutableStateOf(task?.title.orEmpty()) }
    var note by remember(task?.id) { mutableStateOf(task?.note.orEmpty()) }
    var dueAtMillis by remember(task?.id) { mutableStateOf(task?.dueAtMillis) }
    var showDatePicker by remember(task?.id) { mutableStateOf(false) }
    var showTimePicker by remember(task?.id) { mutableStateOf(false) }

    val initialDate = dueAtMillis?.let {
        Instant.ofEpochMilli(it).atZone(zoneId).toLocalDate()
    } ?: LocalDate.now()
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = initialDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
    )
    val timePickerState = rememberTimePickerState(
        initialHour = dueAtMillis?.let {
            Instant.ofEpochMilli(it).atZone(zoneId).hour
        } ?: LocalTime.now().hour,
        initialMinute = dueAtMillis?.let {
            Instant.ofEpochMilli(it).atZone(zoneId).minute
        } ?: LocalTime.now().minute,
    )

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(if (task == null) "添加任务" else "任务详情") },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                        }
                    },
                    actions = {
                        if (task != null) {
                            IconButton(onClick = { onDelete(task) }) {
                                Icon(Icons.Default.Delete, contentDescription = "删除任务")
                            }
                        }
                        TextButton(
                            enabled = title.isNotBlank(),
                            onClick = { onSave(title.trim(), note.trim(), dueAtMillis) },
                        ) { Text("保存") }
                    },
                )
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("标题") },
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 6,
                    label = { Text("备注") },
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("截止时间", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = dueAtMillis?.formatForEditor(zoneId) ?: "未设置",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    androidx.compose.foundation.layout.Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilledTonalButton(onClick = { showDatePicker = true }) {
                            Text("选择日期")
                        }
                        FilledTonalButton(onClick = { showTimePicker = true }) {
                            Text("选择时间")
                        }
                        if (dueAtMillis != null) {
                            TextButton(onClick = { dueAtMillis = null }) { Text("清除") }
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val selected = datePickerState.selectedDateMillis
                    if (selected != null) {
                        val date = Instant.ofEpochMilli(selected)
                            .atZone(ZoneOffset.UTC)
                            .toLocalDate()
                        val time = dueAtMillis?.let {
                            Instant.ofEpochMilli(it).atZone(zoneId).toLocalTime()
                        } ?: LocalTime.now().withSecond(0).withNano(0)
                        dueAtMillis = date.atTime(time).atZone(zoneId).toInstant().toEpochMilli()
                    }
                    showDatePicker = false
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("取消") }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("选择时间") },
            text = { TimePicker(state = timePickerState) },
            confirmButton = {
                TextButton(onClick = {
                    val date = dueAtMillis?.let {
                        Instant.ofEpochMilli(it).atZone(zoneId).toLocalDate()
                    } ?: LocalDate.now()
                    dueAtMillis = date.atTime(
                        LocalTime.of(timePickerState.hour, timePickerState.minute),
                    ).atZone(zoneId).toInstant().toEpochMilli()
                    showTimePicker = false
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("取消") }
            },
        )
    }
}

private fun Long.formatForEditor(zoneId: ZoneId): String =
    Instant.ofEpochMilli(this)
        .atZone(zoneId)
        .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
