package com.easytodo.wang.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class GhostSnackbarTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun messageBodyPassesTouchThroughWhileActionRemainsClickable() {
        val pageClicks = AtomicInteger()
        val actions = AtomicInteger()
        val hostState = SnackbarHostState()
        composeRule.setContent {
            MaterialTheme {
                LaunchedEffect(Unit) {
                    val result = hostState.showSnackbar("已移到回收站", actionLabel = "撤销", duration = SnackbarDuration.Short)
                    if (result == SnackbarResult.ActionPerformed) actions.incrementAndGet()
                }
                Scaffold(
                    snackbarHost = { SnackbarHost(hostState, snackbar = { GhostSnackbar(it) }) },
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize()
                            .clickable { pageClicks.incrementAndGet() }
                            .testTag("page-behind-snackbar"),
                    )
                }
            }
        }
        composeRule.onNodeWithTag("ghost-snackbar").assertExists()
        val pageBounds = composeRule.onNodeWithTag("page-behind-snackbar").fetchSemanticsNode().boundsInRoot
        composeRule.onNodeWithTag("page-behind-snackbar").performTouchInput {
            val snackbar = composeRule.onNodeWithTag("ghost-snackbar").fetchSemanticsNode().boundsInRoot
            click(Offset(snackbar.left + 32f, snackbar.center.y - pageBounds.top))
        }
        composeRule.waitForIdle()
        assertEquals(1, pageClicks.get())

        composeRule.onNodeWithText("撤销").performClick()
        composeRule.waitForIdle()
        assertEquals(1, actions.get())
    }
}
