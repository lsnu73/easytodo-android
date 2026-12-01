package com.easytodo.wang.widget

import android.app.Activity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.easytodo.wang.R
import com.easytodo.wang.data.RecurrenceRule
import com.easytodo.wang.data.ReminderMode
import com.easytodo.wang.data.ReminderRule
import com.easytodo.wang.data.widget.WidgetAddTaskLogic
import com.easytodo.wang.data.widget.WidgetAddTaskState
import com.easytodo.wang.data.widget.WidgetTaskParams
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

private val reminderOptions = listOf(
    ReminderRule(),
    ReminderRule(mode = ReminderMode.ON_TIME),
    ReminderRule(mode = ReminderMode.BEFORE_5_MINUTES),
    ReminderRule(mode = ReminderMode.BEFORE_1_HOUR),
    ReminderRule(mode = ReminderMode.BEFORE_1_DAY),
)

private val dateTimeFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

@Composable
fun WidgetAddTaskDialog(
    onDismiss: () -> Unit,
    onSave: (WidgetTaskParams) -> Unit,
) {
    val zoneId = remember { ZoneId.systemDefault() }
    val context = LocalContext.current
    var state by remember { mutableStateOf(WidgetAddTaskState()) }
    var saving by remember { mutableStateOf(false) }
    var showTimeMenu by remember { mutableStateOf(false) }
    var showReminderMenu by remember { mutableStateOf(false) }
    var showRecurrenceMenu by remember { mutableStateOf(false) }
    val params = WidgetAddTaskLogic.toParams(state, ZonedDateTime.now(zoneId))
    val timeLabel = state.dueAtMillis?.let { formatDateTime(it, zoneId) }
        ?: stringResource(R.string.widget_value_unset)

    Box(
        modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 3.dp,
            shadowElevation = 8.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.widget_add_dialog_title),
                    style = MaterialTheme.typography.titleLarge,
                )
                OutlinedTextField(
                    value = state.rawTitle,
                    onValueChange = { value ->
                        state = WidgetAddTaskLogic.onTitleChanged(state, value, ZonedDateTime.now(zoneId))
                    },
                    label = { Text(stringResource(R.string.widget_field_title)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = state.note,
                    onValueChange = { value -> state = WidgetAddTaskLogic.withNote(state, value) },
                    label = { Text(stringResource(R.string.widget_field_note)) },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
                FieldRow(stringResource(R.string.widget_field_time), timeLabel) { showTimeMenu = true }
                HorizontalDivider()
                FieldRow(stringResource(R.string.widget_field_reminder), state.reminder.displayName) {
                    showReminderMenu = true
                }
                HorizontalDivider()
                FieldRow(stringResource(R.string.widget_field_recurrence), state.recurrence.label) {
                    showRecurrenceMenu = true
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.widget_cancel))
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        enabled = params != null && !saving,
                        onClick = {
                            if (!saving) {
                                saving = true
                                params?.let(onSave)
                            }
                        },
                    ) {
                        Text(stringResource(R.string.widget_save))
                    }
                }
            }
        }
    }

    if (showTimeMenu) {
        val pickLabel = stringResource(R.string.widget_pick_time)
        val clearLabel = stringResource(R.string.widget_clear_time)
        OptionDialog(
            title = stringResource(R.string.widget_field_time),
            options = listOf(
                pickLabel to {
                    showTimeMenu = false
                    val activity = context as? Activity
                    if (activity != null) {
                        showDateTimePicker(activity, state.dueAtMillis, zoneId) { millis ->
                            state = WidgetAddTaskLogic.withDue(state, millis)
                        }
                    }
                },
                clearLabel to {
                    showTimeMenu = false
                    state = WidgetAddTaskLogic.withDue(state, null)
                },
            ),
            onDismiss = { showTimeMenu = false },
        )
    }

    if (showReminderMenu) {
        OptionDialog(
            title = stringResource(R.string.widget_field_reminder),
            options = reminderOptions.map { rule ->
                rule.displayName to {
                    showReminderMenu = false
                    state = WidgetAddTaskLogic.withReminder(state, rule)
                }
            },
            onDismiss = { showReminderMenu = false },
        )
    }

    if (showRecurrenceMenu) {
        OptionDialog(
            title = stringResource(R.string.widget_field_recurrence),
            options = RecurrenceRule.entries.map { rule ->
                rule.label to {
                    showRecurrenceMenu = false
                    state = WidgetAddTaskLogic.withRecurrence(state, rule)
                }
            },
            onDismiss = { showRecurrenceMenu = false },
        )
    }
}

@Composable
private fun FieldRow(label: String, value: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.weight(1f))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun OptionDialog(
    title: String,
    options: List<Pair<String, () -> Unit>>,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                options.forEach { (label, action) ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = action)
                            .padding(vertical = 12.dp),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.widget_cancel))
            }
        },
    )
}

private fun showDateTimePicker(
    activity: Activity,
    initialMillis: Long?,
    zoneId: ZoneId,
    onPicked: (Long) -> Unit,
) {
    val initial = initialMillis
        ?.let { Instant.ofEpochMilli(it).atZone(zoneId) }
        ?: ZonedDateTime.now(zoneId)
    android.app.DatePickerDialog(
        activity,
        { _, year, month, day ->
            android.app.TimePickerDialog(
                activity,
                { _, hour, minute ->
                    onPicked(
                        ZonedDateTime
                            .of(year, month + 1, day, hour, minute, 0, 0, zoneId)
                            .toInstant()
                            .toEpochMilli(),
                    )
                },
                initial.hour,
                initial.minute,
                true,
            ).show()
        },
        initial.year,
        initial.monthValue - 1,
        initial.dayOfMonth,
    ).show()
}

private fun formatDateTime(millis: Long, zoneId: ZoneId): String =
    Instant.ofEpochMilli(millis).atZone(zoneId).format(dateTimeFormat)
