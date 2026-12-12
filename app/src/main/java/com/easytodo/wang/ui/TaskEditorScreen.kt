package com.easytodo.wang.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.easytodo.wang.data.RecurrenceRule
import com.easytodo.wang.data.ReminderMode
import com.easytodo.wang.data.ReminderRule
import com.easytodo.wang.data.ReminderUnit
import com.easytodo.wang.data.TodoTask
import com.easytodo.wang.data.time.NaturalTimeParser
import com.easytodo.wang.data.time.NaturalTimeStatus
import com.easytodo.wang.data.time.ParsedSegmentKind
import com.easytodo.wang.data.time.RecurrenceHint
import com.easytodo.wang.data.time.ReminderHint
import com.easytodo.wang.data.time.splitParsedText
import com.easytodo.wang.ui.theme.EasyTodoColors
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

data class TaskEditorDraft(
    val title: String,
    val note: String,
    val dueAtMillis: Long?,
    val reminder: ReminderRule,
    val recurrence: RecurrenceRule,
    val canSave: Boolean,
)

enum class RecurrenceDeleteScope {
    CURRENT,
    FUTURE,
    ALL,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskEditorScreen(
    task: TodoTask?,
    steps: List<TodoTask> = emptyList(),
    followingSteps: List<TodoTask> = emptyList(),
    aiGenerating: Boolean = false,
    aiPrivacyConfirmed: Boolean = false,
    onConfirmAiPrivacy: () -> Unit = {},
    onAiGenerate: (String, String) -> Unit = { _, _ -> },
    onSave: (String, String, Long?, ReminderRule, RecurrenceRule) -> Unit,
    onToggle: (TodoTask) -> Unit,
    onDelete: (TodoTask) -> Unit,
    onDeleteFollowingSteps: (TodoTask) -> Unit = {},
    onStepTimeChange: (TodoTask, Long?) -> Unit = { _, _ -> },
    onDeleteScoped: (TodoTask, RecurrenceDeleteScope) -> Unit = { _, _ -> },
    onDismiss: () -> Unit,
    onDraftChange: (TaskEditorDraft) -> Unit = {},
) {
    val zoneId = ZoneId.systemDefault()
    val density = LocalDensity.current
    val ruledLineHeight = with(density) { 32.dp.toSp() }
    var title by remember(task?.id, task?.dueAtMillis) { mutableStateOf(task?.title.orEmpty()) }
    var note by remember(task?.id, task?.dueAtMillis) { mutableStateOf(task?.note.orEmpty()) }
    var dueAtMillis by remember(task?.id, task?.dueAtMillis) { mutableStateOf(task?.dueAtMillis) }
    var reminder by remember(task?.id, task?.dueAtMillis) { mutableStateOf(task?.reminder ?: ReminderRule()) }
    var recurrence by remember(task?.id, task?.dueAtMillis) {
        mutableStateOf(task?.recurrence ?: RecurrenceRule.NONE)
    }
    var manualReminder by remember(task?.id, task?.dueAtMillis) { mutableStateOf(false) }
    var manualRecurrence by remember(task?.id, task?.dueAtMillis) { mutableStateOf(false) }
    var showReminderPicker by remember(task?.id, task?.dueAtMillis) { mutableStateOf(false) }
    var showRecurrencePicker by remember(task?.id, task?.dueAtMillis) { mutableStateOf(false) }
    var showCustomReminder by remember(task?.id, task?.dueAtMillis) { mutableStateOf(false) }
    var customAmount by remember(task?.id, task?.dueAtMillis) { mutableStateOf(30) }
    var customUnit by remember(task?.id, task?.dueAtMillis) { mutableStateOf(ReminderUnit.MINUTE) }
    var parsed by remember(task?.id, task?.dueAtMillis) {
        mutableStateOf(if (task == null) NaturalTimeParser.parse("", ZonedDateTime.now(zoneId)) else null)
    }
    var manualTime by remember(task?.id, task?.dueAtMillis) { mutableStateOf(false) }
    var pastConfirmed by remember(task?.id, task?.dueAtMillis) { mutableStateOf(false) }
    var showDatePicker by remember(task?.id, task?.dueAtMillis) { mutableStateOf(false) }
    var showTimePicker by remember(task?.id, task?.dueAtMillis) { mutableStateOf(false) }
    var deleting by remember(task?.id, task?.dueAtMillis) { mutableStateOf(false) }
    var completed by remember(task?.id, task?.dueAtMillis) { mutableStateOf(task?.isCompleted == true) }
    var showAiPrivacy by remember { mutableStateOf(false) }
    var showRecurringDelete by remember(task?.id) { mutableStateOf(false) }
    var showStepDelete by remember(task?.id) { mutableStateOf(false) }
    var stepTimeTarget by remember { mutableStateOf<TodoTask?>(null) }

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
    val recognized = parsed?.takeIf { it.status != NaturalTimeStatus.NotRecognized }
    val saveTitle = recognized?.cleanedText ?: title
    val canSave = saveTitle.isNotBlank() && (!parsedPast || pastConfirmed) && !deleting
    val parsedSegments = parsed?.segments.orEmpty()
    val titleHighlight = remember(parsedSegments) {
        VisualTransformation { value ->
            TransformedText(
                buildAnnotatedString {
                    splitParsedText(value.text, parsedSegments).forEach { piece ->
                        withStyle(piece.kind?.let(::parsedHighlightStyle) ?: SpanStyle()) {
                            append(piece.text)
                        }
                    }
                },
                OffsetMapping.Identity,
            )
        }
    }

    // 标题或细节任一有内容即可拆解，允许用户把自然语言全部写在细节里。
    fun generateWithAi() {
        if ((saveTitle.isBlank() && note.isBlank()) || aiGenerating) return
        if (aiPrivacyConfirmed) onAiGenerate(saveTitle.trim(), note.trim()) else showAiPrivacy = true
    }

    val titleDecoration = if (deleting || completed) TextDecoration.LineThrough else null
    val noteDecoration = if (deleting) TextDecoration.LineThrough else null

    fun currentDraft(): TaskEditorDraft {
        val effectiveTime = when {
            manualTime -> dueAtMillis
            parsedPast && pastConfirmed -> parsed?.time?.plusWeeks(1)?.toInstant()?.toEpochMilli()
            else -> parsed?.time?.toInstant()?.toEpochMilli() ?: dueAtMillis
        }
        return TaskEditorDraft(
            title = saveTitle.trim(),
            note = note.trim(),
            dueAtMillis = effectiveTime,
            reminder = if (effectiveTime == null) ReminderRule() else reminder,
            recurrence = recurrence,
            canSave = canSave,
        )
    }

    fun saveEditor() {
        val draft = currentDraft()
        if (!draft.canSave) return
        onSave(draft.title, draft.note, draft.dueAtMillis, draft.reminder, draft.recurrence)
    }

    fun beginDelete() {
        val current = task ?: return
        if (!current.isCompleted && current.recurrence != RecurrenceRule.NONE) {
            showRecurringDelete = true
        } else {
            deleting = true
        }
    }

    SideEffect {
        onDraftChange(currentDraft())
    }

    LaunchedEffect(deleting, task?.id, task?.dueAtMillis) {
        if (deleting) {
            delay(800)
            task?.let(onDelete)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(EasyTodoColors.Paper)
            .drawBehind {
                drawRoundRect(
                    color = Color(0x8CDEC48A),
                    topLeft = Offset(size.width / 2f - 48.dp.toPx(), -6.dp.toPx()),
                    size = androidx.compose.ui.geometry.Size(96.dp.toPx(), 20.dp.toPx()),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()),
                )
                val clipX = size.width - 34.dp.toPx()
                drawLine(
                    color = Color(0xFF9AA0A6),
                    start = Offset(clipX, 2.dp.toPx()),
                    end = Offset(clipX, 34.dp.toPx()),
                    strokeWidth = 2.dp.toPx(),
                )
                drawLine(
                    color = Color(0xFF9AA0A6),
                    start = Offset(clipX + 5.dp.toPx(), 8.dp.toPx()),
                    end = Offset(clipX + 5.dp.toPx(), 40.dp.toPx()),
                    strokeWidth = 2.dp.toPx(),
                )
                drawArc(
                    color = Color(0xFF9AA0A6),
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(clipX, -2.dp.toPx()),
                    size = androidx.compose.ui.geometry.Size(5.dp.toPx(), 10.dp.toPx()),
                    style = Stroke(2.dp.toPx()),
                )
                drawArc(
                    color = Color(0xFF9AA0A6),
                    startAngle = 0f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(clipX, 32.dp.toPx()),
                    size = androidx.compose.ui.geometry.Size(5.dp.toPx(), 10.dp.toPx()),
                    style = Stroke(2.dp.toPx()),
                )
            }
            .testTag("detail-sheet"),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
        ) {
        DetailSheetHeader(
            isNewTask = task == null,
            onDismiss = onDismiss,
        )
        HorizontalDivider(color = EasyTodoColors.Red.copy(alpha = 0.5f), thickness = 1.dp)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .imePadding()
                .drawBehind {
                    val lineX = 32.dp.toPx()
                    val lineTop = 150.dp.toPx()
                    if (lineTop < size.height) {
                        drawLine(
                            color = EasyTodoColors.Red.copy(alpha = 0.45f),
                            start = Offset(lineX, lineTop),
                            end = Offset(lineX, size.height),
                            strokeWidth = 0.8.dp.toPx(),
                        )
                    }
                }
                .verticalScroll(rememberScrollState())
                .padding(start = 52.dp, end = 18.dp, top = 14.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("detail-title-line")
                    .drawBehind {
                        drawLine(
                            color = EasyTodoColors.Red.copy(alpha = if (deleting) 0.55f else 0.85f),
                            start = Offset(0f, size.height - 1.dp.toPx()),
                            end = Offset(size.width, size.height - 1.dp.toPx()),
                            strokeWidth = 1.5.dp.toPx(),
                        )
                    }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
            ) {
                BasicTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        if (task == null) {
                            manualTime = false
                            pastConfirmed = false
                            val previousParsed = parsed
                            val result = NaturalTimeParser.parse(
                                it,
                                ZonedDateTime.now(zoneId),
                                LocalTime.now().withSecond(0).withNano(0),
                            )
                            if (result.reminder != null) {
                                reminder = result.reminder.toReminderRule()
                                manualReminder = false
                            } else if (!manualReminder && previousParsed?.reminder != null) {
                                reminder = ReminderRule()
                            }
                            if (result.recurrence != RecurrenceHint.None) {
                                recurrence = result.recurrence.toRecurrenceRule()
                                manualRecurrence = false
                            } else if (!manualRecurrence && previousParsed?.recurrence != RecurrenceHint.None) {
                                recurrence = RecurrenceRule.NONE
                            }
                            parsed = result
                            dueAtMillis = result.time?.toInstant()?.toEpochMilli()
                        }
                    },
                    enabled = !deleting,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        color = EasyTodoColors.Ink,
                        textDecoration = titleDecoration,
                    ),
                    cursorBrush = SolidColor(EasyTodoColors.Red),
                    visualTransformation = titleHighlight,
                    modifier = Modifier.fillMaxWidth().testTag("task-title-input"),
                    decorationBox = { innerTextField ->
                        Box {
                            if (title.isEmpty()) {
                                Text(
                                    text = "写下要做的事…",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = EasyTodoColors.Ink3,
                                )
                            }
                            innerTextField()
                        }
                    },
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(70.dp)
                    .testTag("detail-meta-row"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DetailMetaCell(
                    label = "时间",
                    value = dueAtMillis?.formatForEditor(zoneId) ?: "未设置",
                    onClick = {
                        dueAtMillis?.let {
                            val dateTime = Instant.ofEpochMilli(it).atZone(zoneId)
                            datePickerState.selectedDateMillis = dateTime.toLocalDate()
                                .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                            timePickerState.hour = dateTime.hour
                            timePickerState.minute = dateTime.minute
                        }
                        showDatePicker = true
                    },
                    modifier = Modifier.weight(1.45f),
                    valueTag = "detail-time-value",
                )
                VerticalDivider(modifier = Modifier.height(38.dp), color = EasyTodoColors.PaperBorder)
                DetailMetaCell(
                    label = "提醒",
                    value = reminder.displayName,
                    onClick = { showReminderPicker = true },
                    modifier = Modifier.weight(1f).testTag("detail-reminder-cell"),
                    valueTag = "detail-reminder-value",
                )
                VerticalDivider(modifier = Modifier.height(38.dp), color = EasyTodoColors.PaperBorder)
                DetailMetaCell(
                    label = "重复",
                    value = recurrence.label,
                    onClick = { showRecurrencePicker = true },
                    modifier = Modifier.weight(1f).testTag("detail-recurrence-cell"),
                    valueTag = "detail-recurrence-value",
                )
            }

            if (task == null && dueAtMillis != null) {
                Text(
                    text = "清除时间",
                    style = MaterialTheme.typography.labelSmall,
                    color = EasyTodoColors.Ink3,
                    modifier = Modifier
                        .clickable(enabled = !deleting) {
                            dueAtMillis = null
                            manualTime = true
                        }
                        .padding(vertical = 2.dp),
                )
            }

            if (parsedPast) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "时间在过去，是否设为下周同时刻？",
                        style = MaterialTheme.typography.bodySmall,
                        color = EasyTodoColors.Red,
                    )
                    TextButton(
                        enabled = !pastConfirmed && !deleting,
                        onClick = { pastConfirmed = true },
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                    ) {
                        Text(if (pastConfirmed) "已设为下周同时刻" else "设为下周同时刻")
                    }
                }
            }

            if (task != null && steps.isNotEmpty()) {
                Text("步骤", style = MaterialTheme.typography.labelMedium, color = EasyTodoColors.Ink2)
                steps.forEach { step ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { onToggle(step) }.testTag("detail-step-${step.id}")) {
                        Text(if (step.isCompleted) "✓" else "○", color = if (step.isCompleted) EasyTodoColors.Green else EasyTodoColors.Ink2)
                        Text(
                            step.title,
                            modifier = Modifier.weight(1f).padding(start = 8.dp),
                            textDecoration = if (step.isCompleted) TextDecoration.LineThrough else null,
                            color = EasyTodoColors.Ink,
                        )
                        Text(
                            text = step.dueAtMillis?.let {
                                Instant.ofEpochMilli(it).atZone(zoneId)
                                    .format(DateTimeFormatter.ofPattern("M-d HH:mm"))
                            } ?: "设置时间",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (step.dueAtMillis != null) EasyTodoColors.Blue else EasyTodoColors.Ink3,
                            modifier = Modifier
                                .clickable(enabled = !deleting) { stepTimeTarget = step }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                                .testTag("detail-step-time-${step.id}"),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(224.dp)
                    .testTag("detail-note-lines")
                    .drawBehind {
                        var y = 32.dp.toPx()
                        while (y < size.height) {
                            drawLine(
                                color = EasyTodoColors.Ink3.copy(alpha = 0.32f),
                                start = Offset(0f, y),
                                end = Offset(size.width, y),
                                strokeWidth = 0.7.dp.toPx(),
                            )
                            y += 32.dp.toPx()
                        }
                    },
            ) {
                BasicTextField(
                    value = note,
                    onValueChange = { note = it },
                    enabled = !deleting,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        lineHeight = ruledLineHeight,
                        color = EasyTodoColors.Ink,
                        textDecoration = noteDecoration,
                    ),
                    cursorBrush = SolidColor(EasyTodoColors.Red),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 8.dp, end = 10.dp, top = 4.dp, bottom = 28.dp)
                        .testTag("task-note-input"),
                    decorationBox = { innerTextField ->
                        Box {
                            if (note.isEmpty()) {
                                Text(
                                    text = "补充一点细节…",
                                    style = MaterialTheme.typography.bodyLarge.copy(lineHeight = ruledLineHeight),
                                    color = EasyTodoColors.Ink3,
                                )
                            }
                            innerTextField()
                        }
                    },
                )
                Text(
                    text = "共 ${note.length} 字",
                    style = MaterialTheme.typography.labelSmall,
                    color = EasyTodoColors.Ink3,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 10.dp, bottom = 6.dp)
                        .background(EasyTodoColors.Paper)
                        .padding(horizontal = 3.dp)
                        .testTag("detail-note-count"),
                )
            }
        }

        DetailSheetFooter(
            task = task,
            completed = completed,
            deleting = deleting,
            canSave = canSave,
            canAiGenerate = saveTitle.isNotBlank() || note.isNotBlank(),
            onSave = ::saveEditor,
            onComplete = {
                if (task != null && canSave) {
                    saveEditor()
                    completed = !completed
                    onToggle(task)
                }
            },
            onDelete = {
                if (task != null && !deleting) {
                    if (followingSteps.isNotEmpty()) {
                        showStepDelete = true
                    } else {
                        beginDelete()
                    }
                }
            },
            onAiGenerate = ::generateWithAi,
            aiGenerating = aiGenerating,
        )
        }
        when {
            deleting -> DetailStamp(text = "已删除", tag = "detail-deleted-stamp")
            completed -> DetailStamp(text = "已完成", tag = "detail-completed-stamp")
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
                        showTimePicker = true
                    }
                    showDatePicker = false
                }) { Text("下一步") }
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

    stepTimeTarget?.let { target ->
        StepTimeDialog(
            step = target,
            zoneId = zoneId,
            onConfirm = { millis ->
                onStepTimeChange(target, millis)
                stepTimeTarget = null
            },
            onDismiss = { stepTimeTarget = null },
        )
    }

    if (showReminderPicker) {
        PaperOptionDialog(
            title = "提醒",
            options = ReminderMode.entries.map { mode ->
                PaperDialogAction(
                    label = if (mode == ReminderMode.CUSTOM) {
                        "自定义数量单位"
                    } else {
                        ReminderRule(mode = mode).displayName
                    },
                    onClick = {
                        showReminderPicker = false
                        if (mode == ReminderMode.CUSTOM) {
                            customAmount = reminder.customAmount.coerceAtLeast(1)
                            customUnit = reminder.customUnit
                            showCustomReminder = true
                        } else {
                            reminder = ReminderRule(mode = mode)
                            manualReminder = true
                            onDraftChange(currentDraft())
                        }
                    },
                )
            } + PaperDialogAction(
                label = ConfirmDialogCopy.Cancel,
                onClick = { showReminderPicker = false },
            ),
            onDismiss = { showReminderPicker = false },
        )
    }

    if (showCustomReminder) {
        PaperOptionDialog(
            title = "自定义提醒",
            body = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PaperDialogButton(
                        action = PaperDialogAction(
                            label = "−",
                            onClick = { customAmount = (customAmount - 1).coerceAtLeast(1) },
                        ),
                        modifier = Modifier.width(56.dp),
                    )
                    Text(
                        text = customAmount.toString(),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        color = EasyTodoColors.Ink,
                    )
                    PaperDialogButton(
                        action = PaperDialogAction(
                            label = "+",
                            onClick = { customAmount = (customAmount + 1).coerceAtMost(999) },
                        ),
                        modifier = Modifier.width(56.dp),
                    )
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ReminderUnit.entries.forEach { unit ->
                        PaperDialogButton(
                            action = PaperDialogAction(
                                label = when (unit) {
                                    ReminderUnit.MINUTE -> "分钟"
                                    ReminderUnit.HOUR -> "小时"
                                    ReminderUnit.DAY -> "天"
                                },
                                primary = unit == customUnit,
                                onClick = { customUnit = unit },
                            ),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            },
            options = listOf(
                PaperDialogAction(
                    label = "确定",
                    primary = true,
                    onClick = {
                        reminder = ReminderRule(
                            mode = ReminderMode.CUSTOM,
                            customAmount = customAmount.coerceAtLeast(1),
                            customUnit = customUnit,
                        )
                        manualReminder = true
                        showCustomReminder = false
                        onDraftChange(currentDraft())
                    },
                ),
                PaperDialogAction(label = ConfirmDialogCopy.Cancel, onClick = { showCustomReminder = false }),
            ),
            onDismiss = { showCustomReminder = false },
        )
    }

    if (showRecurrencePicker) {
        PaperOptionDialog(
            title = "重复",
            options = RecurrenceRule.entries.map { rule ->
                PaperDialogAction(
                    label = rule.label,
                    onClick = {
                        recurrence = rule
                        manualRecurrence = true
                        showRecurrencePicker = false
                        onDraftChange(currentDraft())
                    },
                )
            } + PaperDialogAction(
                label = ConfirmDialogCopy.Cancel,
                onClick = { showRecurrencePicker = false },
            ),
            onDismiss = { showRecurrencePicker = false },
        )
    }
    if (showAiPrivacy) {
        PaperConfirmDialog(
            title = ConfirmDialogCopy.AiPrivacyTitle,
            message = ConfirmDialogCopy.aiPrivacyMessage(),
            actions = listOf(
                PaperDialogAction(
                    label = ConfirmDialogCopy.AiPrivacyConfirm,
                    primary = true,
                    onClick = {
                        showAiPrivacy = false
                        onConfirmAiPrivacy()
                        onAiGenerate(saveTitle.trim(), note.trim())
                    },
                ),
                PaperDialogAction(label = ConfirmDialogCopy.Cancel, onClick = { showAiPrivacy = false }),
            ),
            onDismiss = { showAiPrivacy = false },
        )
    }
    if (showRecurringDelete && task != null) {
        RecurringDeleteDialog(
            title = task.title,
            onDismiss = { showRecurringDelete = false },
            onSelect = { scope ->
                showRecurringDelete = false
                if (scope == RecurrenceDeleteScope.ALL) {
                    deleting = true
                } else {
                    onDeleteScoped(task, scope)
                }
            },
        )
    }
    if (showStepDelete && task != null) {
        StepDeleteDialog(
            title = task.title,
            followingCount = followingSteps.size,
            onDismiss = { showStepDelete = false },
            onDeleteCurrent = {
                showStepDelete = false
                beginDelete()
            },
            onDeleteFollowing = {
                showStepDelete = false
                onDeleteFollowingSteps(task)
            },
        )
    }
}

@Composable
internal fun StepDeleteDialog(
    title: String,
    followingCount: Int,
    onDismiss: () -> Unit,
    onDeleteCurrent: () -> Unit,
    onDeleteFollowing: () -> Unit,
) {
    PaperConfirmDialog(
        title = ConfirmDialogCopy.StepDeleteTitle,
        message = ConfirmDialogCopy.stepDeleteMessage(title, followingCount),
        actions = listOf(
            PaperDialogAction(
                label = ConfirmDialogCopy.DeleteWithFollowing,
                primary = true,
                onClick = onDeleteFollowing,
            ),
            PaperDialogAction(label = ConfirmDialogCopy.DeleteCurrentOnly, onClick = onDeleteCurrent),
            PaperDialogAction(label = ConfirmDialogCopy.Cancel, onClick = onDismiss),
        ),
        onDismiss = onDismiss,
    )
}

@Composable
internal fun RecurringDeleteDialog(
    title: String,
    onDismiss: () -> Unit,
    onSelect: (RecurrenceDeleteScope) -> Unit,
) {
    PaperConfirmDialog(
        title = ConfirmDialogCopy.RecurringDeleteTitle,
        message = ConfirmDialogCopy.recurringDeleteMessage(title),
        actions = listOf(
            PaperDialogAction(
                label = ConfirmDialogCopy.DeleteCurrentInstance,
                primary = true,
                onClick = { onSelect(RecurrenceDeleteScope.CURRENT) },
            ),
            PaperDialogAction(
                label = ConfirmDialogCopy.DeleteFutureInstances,
                onClick = { onSelect(RecurrenceDeleteScope.FUTURE) },
            ),
            PaperDialogAction(
                label = ConfirmDialogCopy.DeleteAllInstances,
                onClick = { onSelect(RecurrenceDeleteScope.ALL) },
            ),
            PaperDialogAction(label = ConfirmDialogCopy.Cancel, onClick = onDismiss),
        ),
        onDismiss = onDismiss,
    )
}

@Composable
private fun DetailSheetHeader(
    isNewTask: Boolean,
    onDismiss: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(74.dp)
            .padding(start = 52.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "详",
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Black,
            color = EasyTodoColors.Red,
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (isNewTask) "添加待办" else "任务详情",
                style = MaterialTheme.typography.titleMedium,
                color = EasyTodoColors.Ink,
            )
            Text(
                text = "DETAIL SHEET",
                style = MaterialTheme.typography.labelSmall,
                color = EasyTodoColors.Ink3,
                letterSpacing = 1.5.sp,
            )
        }
        TextButton(
            onClick = onDismiss,
            modifier = Modifier.height(36.dp).testTag("detail-back-button"),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = EasyTodoColors.Ink2,
            )
            Spacer(modifier = Modifier.width(2.dp))
            Text("返回", style = MaterialTheme.typography.labelMedium, color = EasyTodoColors.Ink2)
        }
    }
}

@Composable
private fun DetailMetaCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    valueTag: String? = null,
) {
    val cellModifier = modifier
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .padding(horizontal = 8.dp, vertical = 8.dp)
    Column(modifier = cellModifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = EasyTodoColors.Ink3,
        )
        Text(
            text = value,
            modifier = Modifier
                .then(if (valueTag != null) Modifier.testTag(valueTag) else Modifier)
                .drawBehind {
                    val y = size.height - 1.dp.toPx()
                    drawLine(
                        color = EasyTodoColors.Ink3.copy(alpha = 0.65f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 0.8.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 2.dp.toPx())),
                    )
                }
                .padding(bottom = 3.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = if (onClick != null) EasyTodoColors.Ink else EasyTodoColors.Ink2,
            maxLines = 2,
        )
    }
}

@Composable
private fun DetailStamp(text: String, tag: String) {
    val stampColor = EasyTodoColors.Red.copy(alpha = 0.78f)
    Box(
        modifier = Modifier.fillMaxSize().padding(28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(modifier = Modifier.rotate(-12f).alpha(0.88f).testTag(tag)) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .border(3.dp, stampColor, RoundedCornerShape(6.dp)),
            )
            Box(
                modifier = Modifier
                    .padding(6.dp)
                    .border(1.dp, stampColor, RoundedCornerShape(3.dp))
                    .padding(horizontal = 22.dp, vertical = 12.dp),
            ) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 5.sp,
                    ),
                    color = stampColor,
                )
            }
        }
    }
}

@Composable
private fun DetailSheetFooter(
    task: TodoTask?,
    completed: Boolean,
    deleting: Boolean,
    canSave: Boolean,
    canAiGenerate: Boolean,
    onSave: () -> Unit,
    onComplete: () -> Unit,
    onDelete: () -> Unit,
    onAiGenerate: () -> Unit,
    aiGenerating: Boolean,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("detail-footer"),
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(12.dp)) {
            val tornLine = Path().apply {
                moveTo(0f, 7f)
                var x = 0f
                while (x < size.width) {
                    val nextX = minOf(x + 18f, size.width)
                    quadraticTo((x + nextX) / 2f, 1f, nextX, 7f)
                    x = nextX
                }
            }
            drawPath(
                path = tornLine,
                color = EasyTodoColors.Ink3.copy(alpha = 0.55f),
                style = Stroke(
                    width = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 4f)),
                ),
            )
            var holeX = 12f
            while (holeX < size.width) {
                drawCircle(
                    color = EasyTodoColors.Paper2,
                    radius = 2.5.dp.toPx(),
                    center = Offset(holeX, 7f),
                )
                holeX += 28f
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 52.dp, end = 20.dp, top = 2.dp, bottom = 14.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (task == null) {
                AnnotationButton(
                    text = if (aiGenerating) "AI 处理中…" else "AI 拆解",
                    enabled = canAiGenerate && !aiGenerating,
                    deleting = false,
                    loading = aiGenerating,
                    onClick = onAiGenerate,
                    modifier = Modifier.testTag("ai-generate-button"),
                )
                Spacer(modifier = Modifier.width(20.dp))
                AnnotationButton(
                    text = if (deleting) "删除中…" else "保存",
                    enabled = canSave,
                    deleting = deleting,
                    onClick = onSave,
                )
            } else {
                AnnotationButton(
                    text = if (completed) "标为未完成" else "完成",
                    enabled = canSave,
                    deleting = false,
                    onClick = onComplete,
                )
                Spacer(modifier = Modifier.width(28.dp))
                AnnotationButton(
                    text = if (deleting) "盖章中…" else "删除",
                    enabled = !deleting,
                    deleting = deleting,
                    onClick = onDelete,
                )
            }
        }
    }
}

@Composable
private fun AnnotationButton(
    text: String,
    enabled: Boolean,
    deleting: Boolean,
    loading: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp, vertical = 2.dp),
        modifier = modifier.rotate(-2f),
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(14.dp),
                strokeWidth = 2.dp,
                color = EasyTodoColors.Red,
            )
            Spacer(modifier = Modifier.width(4.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall.copy(
                fontFamily = FontFamily.Serif,
                fontStyle = FontStyle.Italic,
                textDecoration = if (deleting) TextDecoration.LineThrough else null,
            ),
            color = if (enabled) EasyTodoColors.Red else EasyTodoColors.Red.copy(alpha = 0.45f),
        )
    }
}

private fun Long.formatForEditor(zoneId: ZoneId): String =
    Instant.ofEpochMilli(this).atZone(zoneId).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))

private fun parsedHighlightStyle(kind: ParsedSegmentKind): SpanStyle = when (kind) {
    ParsedSegmentKind.Time -> SpanStyle(
        color = EasyTodoColors.Blue,
        background = EasyTodoColors.Blue.copy(alpha = 0.18f),
    )
    ParsedSegmentKind.Reminder -> SpanStyle(
        color = Color(0xFF8A6D1F),
        background = EasyTodoColors.Brass.copy(alpha = 0.30f),
    )
    ParsedSegmentKind.Recurrence -> SpanStyle(
        color = EasyTodoColors.Green,
        background = EasyTodoColors.Green.copy(alpha = 0.18f),
    )
}

private fun ReminderHint.toReminderRule(): ReminderRule = when {
    amount == 0 -> ReminderRule(mode = ReminderMode.ON_TIME)
    amount == 5 && unit == com.easytodo.wang.data.time.ReminderUnit.Minute ->
        ReminderRule(mode = ReminderMode.BEFORE_5_MINUTES)
    amount == 1 && unit == com.easytodo.wang.data.time.ReminderUnit.Hour ->
        ReminderRule(mode = ReminderMode.BEFORE_1_HOUR)
    amount == 1 && unit == com.easytodo.wang.data.time.ReminderUnit.Day ->
        ReminderRule(mode = ReminderMode.BEFORE_1_DAY)
    else -> ReminderRule(
        mode = ReminderMode.CUSTOM,
        customAmount = amount.coerceAtLeast(1),
        customUnit = when (unit) {
            com.easytodo.wang.data.time.ReminderUnit.Minute -> ReminderUnit.MINUTE
            com.easytodo.wang.data.time.ReminderUnit.Hour -> ReminderUnit.HOUR
            com.easytodo.wang.data.time.ReminderUnit.Day -> ReminderUnit.DAY
        },
    )
}

private fun RecurrenceHint.toRecurrenceRule(): RecurrenceRule = when (this) {
    RecurrenceHint.None -> RecurrenceRule.NONE
    RecurrenceHint.Daily -> RecurrenceRule.DAILY
    RecurrenceHint.Weekly -> RecurrenceRule.WEEKLY
    RecurrenceHint.Monthly -> RecurrenceRule.MONTHLY
    RecurrenceHint.Yearly -> RecurrenceRule.YEARLY
    RecurrenceHint.WorkdaysOnly -> RecurrenceRule.WORKDAYS
    RecurrenceHint.HolidaysOnly -> RecurrenceRule.HOLIDAYS
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StepTimeDialog(
    step: TodoTask,
    zoneId: ZoneId,
    onConfirm: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val initial = step.dueAtMillis?.let { Instant.ofEpochMilli(it).atZone(zoneId) }
    val dateState = rememberDatePickerState(
        initialSelectedDateMillis = (initial?.toLocalDate() ?: LocalDate.now())
            .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
    )
    val timeState = rememberTimePickerState(
        initialHour = initial?.hour ?: LocalTime.now().hour,
        initialMinute = initial?.minute ?: LocalTime.now().minute,
    )
    var choosingTime by remember { mutableStateOf(initial != null) }

    if (!choosingTime) {
        DatePickerDialog(
            onDismissRequest = onDismiss,
            confirmButton = {
                TextButton(onClick = {
                    if (dateState.selectedDateMillis == null) onDismiss() else choosingTime = true
                }) { Text("下一步") }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
        ) { DatePicker(state = dateState) }
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("子任务时间") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(onClick = {
                    val date = dateState.selectedDateMillis?.let {
                        Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                    } ?: LocalDate.now()
                    onConfirm(
                        date.atTime(LocalTime.of(timeState.hour, timeState.minute))
                            .atZone(zoneId).toInstant().toEpochMilli(),
                    )
                }) { Text("确定") }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
        )
    }
}
