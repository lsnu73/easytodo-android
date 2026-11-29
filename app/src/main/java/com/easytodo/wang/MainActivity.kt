package com.easytodo.wang

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelProvider
import com.easytodo.wang.ui.EasyTodoApp
import com.easytodo.wang.ui.NotificationViewModel
import com.easytodo.wang.ui.SettingsViewModel
import com.easytodo.wang.ui.TaskViewModel
import com.easytodo.wang.ui.theme.EasyTodoTheme
import com.easytodo.wang.ui.theme.deskBackground

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val repository = (application as EasyTodoApplication).taskRepository
        val taskViewModel = ViewModelProvider(
            this,
            TaskViewModel.factory(repository),
        )[TaskViewModel::class.java]
        val settingsViewModel = ViewModelProvider(
            this,
            SettingsViewModel.factory((application as EasyTodoApplication).settingsRepository),
        )[SettingsViewModel::class.java]
        val notificationViewModel = ViewModelProvider(
            this,
            NotificationViewModel.factory(
                repository,
                (application as EasyTodoApplication).notificationRepository,
            ),
        )[NotificationViewModel::class.java]

        setContent {
            EasyTodoTheme {
                Box(modifier = Modifier.fillMaxSize().deskBackground()) {
                    EasyTodoApp(taskViewModel, settingsViewModel, notificationViewModel)
                }
            }
        }
    }
}
