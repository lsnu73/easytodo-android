package com.easytodo.wang.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.easytodo.wang.data.TodoTask
import com.easytodo.wang.data.time.NaturalTimeParser
import com.easytodo.wang.data.time.NaturalTimeStatus
import com.easytodo.wang.ui.theme.EasyTodoColors
import com.easytodo.wang.ui.theme.PaperHeader
import com.easytodo.wang.ui.theme.paperTextFieldColors
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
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
    var parsed by remember(task?.id) { mutableStateOf(if (task == null) NaturalTimeParser.parse("", ZonedDateTime.now(zoneId)) else null) }
    var manualTime by remember(task?.id) { mutableStateOf(false) }
    var pastConfirmed by remember(task?.id) { mutableStateOf(false) }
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

    val parsedPast = parsed?.status == NaturalTimeStatus.PastTime
    val saveTitle = parsed?.takeIf { it.status != NaturalTimeStatus.NotRecognized }?.cleanedText ?: title
    val canSave = saveTitle.isNotBlank() && (!parsedPast || pastConfirmed)

    Column(modifier = Modifier.fillMaxSize()) {
        PaperHeader(
            title = if (task == null) "添加代办" else "任务详情",
            compact = true,
            actions = {
                IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回", modifier = Modifier.size(16.dp), tint = EasyTodoColors.Ink2)
                }
                if (task != null) {
                    IconButton(onClick = { onDelete(task) }, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = "删除任务", modifier = Modifier.size(16.dp), tint = EasyTodoColors.Red)
                    }
                }
                TextButton(
                    enabled = canSave,
                    onClick = {
                    val effectiveTime = when {
                        manualTime -> dueAtMillis
                        parsed?.status == NaturalTimeStatus.PastTime && pastConfirmed ->
                            parsed?.time?.plusWeeks(1)?.toInstant()?.toEpochMilli()
                        else -> parsed?.time?.toInstant()?.toEpochMilli() ?: dueAtMillis
                    }
                    onSave(saveTitle.trim(), note.trim(), effectiveTime)
                }, modifier = Modifier.height(30.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp)) {
                    Text("保存", style = MaterialTheme.typography.labelMedium, color = EasyTodoColors.Red)
                }
            },
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 52.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    if (task == null) {
                        manualTime = false
                        pastConfirmed = false
                        val result = NaturalTimeParser.parse(
                            it,
                            ZonedDateTime.now(zoneId),
                            LocalTime.now().withSecond(0).withNano(0),
                        )
                        parsed = result
                        dueAtMillis = result.time?.toInstant()?.toEpochMilli()
                    }
                },
                modifier = Modifier.fillMaxWidth().testTag("task-title-input"),
                singleLine = true,
                colors = paperTextFieldColors(),
                label = { Text("标题") },
                supportingText = if (task == null) {
                    { Text("可输入：明天下午3点开会、周五、12月20日、提前5分钟", style = MaterialTheme.typography.labelSmall) }
                } else null,
            )
            parsed?.takeIf { it.status != NaturalTimeStatus.NotRecognized }?.let { result ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    result.matchedText?.let {
                        Text("已识别：$it", style = MaterialTheme.typography.labelMedium, color = EasyTodoColors.Blue)
                    }
                    if (result.cleanedText != title) {
                        Text("任务标题：${result.cleanedText}", style = MaterialTheme.typography.bodySmall, color = EasyTodoColors.Ink2)
                    }
                    result.recurrenceLabel()?.let {
                        Text("重复：$it", style = MaterialTheme.typography.labelMedium, color = EasyTodoColors.Ink2)
                    }
                    result.reminderLabel()?.let {
                        Text("提醒：$it", style = MaterialTheme.typography.labelMedium, color = EasyTodoColors.Ink2)
                    }
                    if (parsedPast) {
                        Text(
                            "时间在过去，是否设为下周同时刻？",
                            style = MaterialTheme.typography.bodySmall,
                            color = EasyTodoColors.Red,
                        )
                        TextButton(onClick = { pastConfirmed = true }) { Text("设为下周同时刻") }
                    }
                }
            }
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                modifier = Modifier.fillMaxWidth().testTag("task-note-input"),
                minLines = 4,
                colors = paperTextFieldColors(),
                label = { Text("备注") },
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("截止时间", style = MaterialTheme.typography.titleSmall, color = EasyTodoColors.Ink)
                Text(
                    text = dueAtMillis?.formatForEditor(zoneId) ?: "未设置",
                    style = MaterialTheme.typography.bodyLarge,
                    color = EasyTodoColors.Ink2,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = { showDatePicker = true }, modifier = Modifier.height(32.dp)) { Text("选择日期", style = MaterialTheme.typography.labelMedium) }
                    FilledTonalButton(onClick = { showTimePicker = true }, modifier = Modifier.height(32.dp)) { Text("选择时间", style = MaterialTheme.typography.labelMedium) }
                    if (dueAtMillis != null) {
                        TextButton(onClick = {
                            dueAtMillis = null
                            manualTime = true
                        }) { Text("清除") }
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
                        val date = Instant.ofEpochMilli(selected).atZone(ZoneOffset.UTC).toLocalDate()
                        val time = dueAtMillis?.let {
                            Instant.ofEpochMilli(it).atZone(zoneId).toLocalTime()
                        } ?: LocalTime.now().withSecond(0).withNano(0)
                        dueAtMillis = date.atTime(time).atZone(zoneId).toInstant().toEpochMilli()
                        manualTime = true
                    }
                    showDatePicker = false
                }) { Text("确定") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("取消") } },
        ) { DatePicker(state = datePickerState) }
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
                    dueAtMillis = date.atTime(LocalTime.of(timePickerState.hour, timePickerState.minute))
                        .atZone(zoneId).toInstant().toEpochMilli()
                    manualTime = true
                    showTimePicker = false
                }) { Text("确定") }
            },
            dismissButton = { TextButton(onClick = { showTimePicker = false }) { Text("取消") } },
        )
    }
}

private fun Long.formatForEditor(zoneId: ZoneId): String =
    Instant.ofEpochMilli(this).atZone(zoneId).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))

private fun com.easytodo.wang.data.time.NaturalTimeResult.recurrenceLabel(): String? = when (recurrence) {
    com.easytodo.wang.data.time.RecurrenceHint.Daily -> "每天"
    com.easytodo.wang.data.time.RecurrenceHint.Weekly -> "每周"
    com.easytodo.wang.data.time.RecurrenceHint.Monthly -> "每月"
    com.easytodo.wang.data.time.RecurrenceHint.Yearly -> "每年"
    com.easytodo.wang.data.time.RecurrenceHint.WorkdaysOnly -> "只工作日"
    com.easytodo.wang.data.time.RecurrenceHint.HolidaysOnly -> "只节假日"
    com.easytodo.wang.data.time.RecurrenceHint.None -> null
}

private fun com.easytodo.wang.data.time.NaturalTimeResult.reminderLabel(): String? = reminder?.let {
    when {
        it.custom -> "提前 ${it.amount} ${it.unit.label()}"
        it.amount == 5 && it.unit == com.easytodo.wang.data.time.ReminderUnit.Minute -> "提前 5 分钟"
        it.amount == 1 && it.unit == com.easytodo.wang.data.time.ReminderUnit.Hour -> "提前 1 小时"
        else -> "准时"
    }
}

private fun com.easytodo.wang.data.time.ReminderUnit.label(): String = when (this) {
    com.easytodo.wang.data.time.ReminderUnit.Minute -> "分钟"
    com.easytodo.wang.data.time.ReminderUnit.Hour -> "小时"
    com.easytodo.wang.data.time.ReminderUnit.Day -> "天"
}
