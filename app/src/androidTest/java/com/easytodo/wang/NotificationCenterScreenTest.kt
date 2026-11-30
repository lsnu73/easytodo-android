package com.easytodo.wang

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.filterToOne
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.easytodo.wang.data.InMemoryNotificationStorage
import com.easytodo.wang.data.InMemoryTaskStorage
import com.easytodo.wang.data.NotificationAction
import com.easytodo.wang.data.NotificationActionKind
import com.easytodo.wang.data.NotificationKind
import com.easytodo.wang.data.NotificationRepository
import com.easytodo.wang.data.TaskRepository
import com.easytodo.wang.ui.NotificationCenterScreen
import com.easytodo.wang.ui.NotificationViewModel
import com.easytodo.wang.ui.theme.EasyTodoTheme
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NotificationCenterScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun envelopeExpandsAndCompletesTaskWithoutOpeningIt() {
        runBlocking {
            val taskRepository = TaskRepository(InMemoryTaskStorage(), { 1_000L })
            val task = taskRepository.addTask("完成测试任务")
            val notificationRepository = NotificationRepository(InMemoryNotificationStorage(), { 1_000L })
            notificationRepository.publish(
                kind = NotificationKind.TODO_DUE,
                title = task.title,
                message = "任务今天到期。",
                taskId = task.id,
                sourceKey = "due:${task.id}:2026-11-29",
                action = NotificationAction("完成任务", NotificationActionKind.COMPLETE_TASK, task.id),
            )
            val viewModel = NotificationViewModel(taskRepository, notificationRepository, { 1_000L }, ZoneId.of("UTC"))

            composeRule.setContent {
                EasyTodoTheme {
                    NotificationCenterScreen(viewModel, onDismiss = {}, onOpenTask = { error("不应直接打开任务") })
                }
            }

            composeRule.onNodeWithText(task.title).performClick()
            composeRule.onNodeWithText("任务今天到期。").assertIsDisplayed()
            composeRule.onNodeWithText("完成任务").performClick()
            composeRule.waitUntil(timeoutMillis = 5_000) {
                taskRepository.tasks.value.single().isCompleted
            }
        }
    }

    @Test
    fun unreadFilterAndClearAllUpdateTheList() {
        runBlocking {
            val taskRepository = TaskRepository(InMemoryTaskStorage(), { 1_000L })
            val notificationRepository = NotificationRepository(InMemoryNotificationStorage(), { 1_000L })
            notificationRepository.publish(NotificationKind.MILESTONE, "未读通知", "未读内容", sourceKey = "unread")
            val readId = notificationRepository.publish(
                NotificationKind.MILESTONE,
                "已读通知",
                "已读内容",
                sourceKey = "read",
            )?.id
            requireNotNull(readId)
            notificationRepository.markRead(readId)
            val viewModel = NotificationViewModel(taskRepository, notificationRepository, { 1_000L }, ZoneId.of("UTC"))

            composeRule.setContent {
                EasyTodoTheme {
                    NotificationCenterScreen(viewModel, onDismiss = {}, onOpenTask = {})
                }
            }

            composeRule.onAllNodesWithText("未读 1").assertCountEquals(1)
            val readBounds = composeRule.onNodeWithText("全部已读").fetchSemanticsNode().boundsInRoot
            val clearBounds = composeRule.onNodeWithText("清空通知").fetchSemanticsNode().boundsInRoot
            assertTrue(clearBounds.top > readBounds.bottom)
            composeRule.onNodeWithText("未读 1").performClick()
            composeRule.onNodeWithText("未读通知").assertIsDisplayed()
            assertTrue(composeRule.onAllNodesWithText("已读通知").fetchSemanticsNodes().isEmpty())
            composeRule.onNodeWithText("清空通知").performClick()
            composeRule.waitUntil(timeoutMillis = 5_000) {
                notificationRepository.notifications.value.isEmpty()
            }
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithText("没有未读通知").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText("没有未读通知").assertIsDisplayed()
        }
    }

    @Test
    fun notificationSearchKeepsTitleBarControlsAndFiltersMessages() {
        runBlocking {
            val taskRepository = TaskRepository(InMemoryTaskStorage(), { 1_000L })
            val notificationRepository = NotificationRepository(InMemoryNotificationStorage(), { 1_000L })
            notificationRepository.publish(NotificationKind.MILESTONE, "模型配置完成", "服务商连接成功", sourceKey = "match")
            notificationRepository.publish(NotificationKind.MILESTONE, "每日记录", "今天没有安排", sourceKey = "other")
            val viewModel = NotificationViewModel(taskRepository, notificationRepository, { 1_000L }, ZoneId.of("UTC"))
            composeRule.setContent {
                EasyTodoTheme {
                    NotificationCenterScreen(viewModel, onDismiss = {}, onOpenTask = {})
                }
            }
            composeRule.onNodeWithTag("notification-settings-button").assertExists()
            composeRule.onAllNodesWithContentDescription("消息").assertCountEquals(2)
            composeRule.onNodeWithTag("notification-search").performTextInput("服务商")
            composeRule.onNodeWithText("模型配置完成").assertIsDisplayed()
            assertTrue(composeRule.onAllNodesWithText("每日记录").fetchSemanticsNodes().isEmpty())
        }
    }
}
