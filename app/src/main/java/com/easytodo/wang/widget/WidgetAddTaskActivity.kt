package com.easytodo.wang.widget

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.lifecycleScope
import com.easytodo.wang.EasyTodoApplication
import com.easytodo.wang.data.widget.WidgetTaskParams
import com.easytodo.wang.ui.theme.EasyTodoTheme
import kotlinx.coroutines.launch

class WidgetAddTaskActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setFinishOnTouchOutside(true)
        val application = application as EasyTodoApplication
        setContent {
            EasyTodoTheme {
                WidgetAddTaskDialog(
                    onDismiss = ::finish,
                    onSave = { params -> saveTask(application, params) },
                )
            }
        }
    }

    private fun saveTask(application: EasyTodoApplication, params: WidgetTaskParams) {
        lifecycleScope.launch {
            try {
                application.taskRepository.load()
                application.taskRepository.addTask(
                    title = params.title,
                    note = params.note,
                    dueAtMillis = params.dueAtMillis,
                    reminder = params.reminder,
                    recurrence = params.recurrence,
                )
                val tasks = application.taskRepository.tasks.value
                application.reminderScheduler.rescheduleAll(tasks)
                WidgetUpdater.updateAll(this@WidgetAddTaskActivity, tasks)
            } finally {
                finish()
            }
        }
    }
}
