package com.easytodo.wang.ui

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 所有操作提示统一显示 3 秒后自动消失。 */
internal const val FeedbackSnackbarMillis = 3_000L

internal suspend fun SnackbarHostState.showTimedSnackbar(
    message: String,
    actionLabel: String? = null,
): SnackbarResult = coroutineScope {
    val timer = launch {
        delay(FeedbackSnackbarMillis)
        currentSnackbarData?.dismiss()
    }
    try {
        showSnackbar(message, actionLabel = actionLabel, duration = SnackbarDuration.Indefinite)
    } finally {
        timer.cancel()
    }
}