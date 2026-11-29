package com.easytodo.wang

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class PaperInteractionTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun chineseDateComposerAndCalendarUseInPlaceCascade() {
        composeRule.onNodeWithTag("central-paper").assertIsDisplayed()
        composeRule.onNodeWithText("点击纸张切换 · 点击任务编辑 · 返回键关闭详情").assertDoesNotExist()

        clickDescription("添加任务")
        composeRule.onNodeWithTag("editor-paper").assertIsDisplayed()
        val suffix = System.currentTimeMillis().toString()
        val taskTitle = "开会$suffix"
        composeRule.onNodeWithTag("task-title-input").performTextInput("明天下午3点$taskTitle")
        composeRule.onNodeWithText("已识别：明天 下午3点").assertExists()
        composeRule.onNodeWithText("任务标题：$taskTitle").assertExists()
        clickText("保存")

        clickTag("paper-preview-CALENDAR")
        val tomorrow = LocalDate.now().plusDays(1)
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("calendar-day-$tomorrow").fetchSemanticsNodes().isNotEmpty()
        }
        clickTag("calendar-day-$tomorrow")
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("day-paper").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("day-paper").assertIsDisplayed()
        clickText(taskTitle)
        composeRule.onNodeWithTag("editor-paper").assertIsDisplayed()
        composeRule.onNodeWithTag("day-paper").assertIsDisplayed()

        back()
        composeRule.onNodeWithTag("editor-paper").assertDoesNotExist()
        composeRule.onNodeWithTag("day-paper").assertIsDisplayed()
        back()
        composeRule.onNodeWithTag("day-paper").assertDoesNotExist()
        composeRule.onNodeWithTag("central-paper").assertIsDisplayed()
    }

    @Test
    fun settingsUseArchiveDocumentAndTitleOnlyPreviews() {
        composeRule.onNodeWithTag("settings-button").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("settings-document", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("settings-document", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("关于").assertExists()
        composeRule.onNodeWithText("即时弹出").assertExists()
        clickTag("settings-preview-SYNC")
        composeRule.onNodeWithText("本机").assertExists()
        composeRule.onNodeWithTag("settings-close-button").performClick()
        composeRule.onNodeWithTag("settings-document", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("central-paper").assertIsDisplayed()
    }

    private fun clickTag(tag: String) {
        composeRule.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)
    }

    private fun clickText(text: String) {
        composeRule.onNodeWithText(text).performSemanticsAction(SemanticsActions.OnClick)
    }

    private fun clickDescription(description: String) {
        composeRule.onNodeWithContentDescription(description).performSemanticsAction(SemanticsActions.OnClick)
    }


    private fun back() {
        composeRule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
    }
}
