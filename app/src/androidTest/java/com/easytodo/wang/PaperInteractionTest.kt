package com.easytodo.wang

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onParent
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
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
        composeRule.onNodeWithText("同步与桌面组件").assertDoesNotExist()
        composeRule.onNodeWithText("桌面组件").assertDoesNotExist()
        composeRule.onNodeWithTag("settings-paper-AI").assertExists()
        composeRule.onNodeWithTag("settings-close-button").assertDoesNotExist()
        composeRule.onNodeWithTag("settings-backdrop").assertExists()
        composeRule.onNodeWithTag("settings-blurred-background").assertExists()
        composeRule.onNodeWithText("数据目录").assertDoesNotExist()
        composeRule.onNodeWithText("应用", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onAllNodesWithTag("settings-section-label").assertCountEquals(2)
        composeRule.onAllNodesWithTag("settings-section-marker").assertCountEquals(2)
        composeRule.onAllNodesWithTag("settings-section-line").assertCountEquals(2)
        composeRule.onAllNodesWithTag("settings-form-row").assertCountEquals(2)
        composeRule.onNodeWithTag("settings-archive-stamp").assertExists()

        val previewTitle = composeRule.onNodeWithTag("settings-preview-title-AI", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val aiPaper = composeRule.onNodeWithTag("settings-paper-AI", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val titleFraction = (previewTitle.center.y - aiPaper.top) / aiPaper.height
        assertTrue("预览标题相对位置：$titleFraction", titleFraction in 0.65f..0.85f)

        val centralBounds = composeRule.onNodeWithTag("settings-paper-ABOUT", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val previewBounds = composeRule.onNodeWithTag("settings-paper-AI", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val centralPaperBounds = composeRule.onNodeWithTag("central-paper").fetchSemanticsNode().boundsInRoot
        assertEquals(centralPaperBounds.width, centralBounds.width, 0.5f)
        assertEquals(centralPaperBounds.height, centralBounds.height, 0.5f)
        assert(previewBounds.center.y > centralBounds.center.y)

        clickTag("settings-paper-PERMISSIONS")
        composeRule.onNodeWithText("即时弹出", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("通知权限", useUnmergedTree = true).assertExists()
        clickTag("settings-paper-AI")
        composeRule.onNodeWithText("AI 任务生成").assertExists()
        composeRule.onNodeWithTag("ai-settings-document", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("settings-archive-stamp").assertDoesNotExist()
        composeRule.onNodeWithTag("settings-paper-ABOUT").assertExists()
        back()
        composeRule.onNodeWithTag("settings-document", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("central-paper").assertIsDisplayed()
    }

    @Test
    fun settingsAiDocumentSupportsProviderAndModelConfiguration() {
        composeRule.onNodeWithTag("settings-button").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("settings-document", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        clickTag("settings-paper-AI")
        composeRule.onNodeWithTag("ai-settings-document", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("当前版本仅保留本地任务能力").assertDoesNotExist()
        composeRule.onNodeWithText("配置 OpenAI 兼容厂商。API Key 使用 Android 系统密钥库加密，只向您配置的端点发送任务内容。").assertDoesNotExist()
        composeRule.onNodeWithTag("ai-add-provider").performClick()
        clickTag("ai-provider-template-deepseek")
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("ai-api-key-deepseek").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Base URL", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("测试连接", useUnmergedTree = true).assertExists()
        composeRule.onAllNodesWithTag("settings-form-row").assertCountEquals(4)
        val aiBeforeCascade = boundsOf("settings-paper-AI")
        clickTag("ai-add-model-deepseek")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ai-model-editor").assertExists()
        composeRule.onNodeWithTag("ai-model-id").assertExists()
        val aiPaperBounds = boundsOf("settings-paper-AI")
        val modelPaperBounds = boundsOf("ai-model-editor")
        assert(modelPaperBounds.center.x > aiPaperBounds.center.x)
        assert(modelPaperBounds.left < aiPaperBounds.right && modelPaperBounds.right > aiPaperBounds.right)
        clickTag("settings-paper-AI")
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("ai-model-editor").fetchSemanticsNodes().isEmpty()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings-document", useUnmergedTree = true).assertExists()
        val aiAfterCascade = boundsOf("settings-paper-AI")
        assert(kotlin.math.abs(aiAfterCascade.center.x - aiBeforeCascade.center.x) < 1f)

        composeRule.onNodeWithText("修改", useUnmergedTree = true).performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("ai-model-editor").fetchSemanticsNodes().isNotEmpty()
        }
        back()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("ai-model-editor").fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNodeWithTag("settings-document", useUnmergedTree = true).assertExists()
        clickTag("ai-advanced-deepseek")
        composeRule.onNodeWithText("自定义参数", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("厂商默认思考强度", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("全部模型高级设置", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithText("参数路径", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithText("档位 ID", useUnmergedTree = true).assertDoesNotExist()
        clickText("添加档位")
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("参数路径", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("档位 ID", useUnmergedTree = true).assertExists()
        composeRule.onAllNodesWithTag("settings-section-label").assertCountEquals(3)
        composeRule.onAllNodesWithTag("settings-section-marker").assertCountEquals(3)
        composeRule.onAllNodesWithTag("settings-section-line").assertCountEquals(3)
    }

    @Test
    fun newTaskShowsAiGenerationAndPrivacyConfirmation() {
        clickDescription("添加任务")
        composeRule.onNodeWithTag("ai-generate-button").assertExists()
        composeRule.onNodeWithTag("task-title-input").performTextInput("准备会议")
        clickTag("ai-generate-button")
        composeRule.onNodeWithText("任务标题与细节将发送到您在设置中配置的 AI 服务商。是否继续？").assertExists()
        composeRule.onNodeWithText("取消").performClick()
        composeRule.onNodeWithTag("task-title-input").assertExists()
    }

    @Test
    fun settingsPapersSwapPositionsWithPaperMotion() {
        composeRule.onNodeWithTag("settings-button").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("settings-document", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        val aboutAtCenter = boundsOf("settings-paper-ABOUT")
        val aiAtBottom = boundsOf("settings-paper-AI")
        val permissionsAtBottom = boundsOf("settings-paper-PERMISSIONS")

        composeRule.mainClock.autoAdvance = false
        clickTag("settings-paper-AI")
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeBy(75)
        val aiInMotion = boundsOf("settings-paper-AI")
        val aboutInMotion = boundsOf("settings-paper-ABOUT")

        assert(aiInMotion != aiAtBottom)
        assert(aiInMotion.center.y < aiAtBottom.center.y)
        assert(aboutInMotion.center.y > aboutAtCenter.center.y)

        composeRule.mainClock.advanceTimeBy(300)
        composeRule.mainClock.autoAdvance = true
        val aiAtCenter = boundsOf("settings-paper-AI")
        val aboutAtBottom = boundsOf("settings-paper-ABOUT")
        val permissionsAfter = boundsOf("settings-paper-PERMISSIONS")
        assert(aiAtCenter.center.x == aboutAtCenter.center.x)
        assert(aiAtCenter.center.y == aboutAtCenter.center.y)
        assert(aboutAtBottom.center.x > aboutAtCenter.center.x)
        assert(aboutAtBottom.center.y > aboutAtCenter.center.y)
        assert(permissionsAfter == permissionsAtBottom)
    }

    @Test
    fun cascadeSupportsSwipeRightToPreviousPaper() {
        clickDescription("添加任务")
        composeRule.onNodeWithTag("editor-paper").assertIsDisplayed()
        composeRule.onRoot().performTouchInput {
            swipe(
                start = Offset(width * 0.1f, height * 0.5f),
                end = Offset(width * 0.9f, height * 0.5f),
            )
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("editor-paper").fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNodeWithTag("central-paper").assertIsDisplayed()
    }

    @Test
    fun cascadeIgnoresLeftAndShortSwipesAndStillClosesOnUpperPaperTap() {
        clickDescription("添加任务")
        composeRule.onNodeWithTag("editor-paper").assertIsDisplayed()
        composeRule.onRoot().performTouchInput {
            swipe(
                start = Offset(width * 0.9f, height * 0.5f),
                end = Offset(width * 0.1f, height * 0.5f),
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("editor-paper").assertIsDisplayed()
        composeRule.onRoot().performTouchInput {
            swipe(
                start = Offset(width * 0.1f, height * 0.5f),
                end = Offset(width * 0.2f, height * 0.5f),
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("editor-paper").assertIsDisplayed()
        composeRule.onNodeWithTag("central-paper").performTouchInput {
            click(Offset(width * 0.15f, height - 24f))
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("editor-paper").fetchSemanticsNodes().isEmpty()
        }
    }

    @Test
    fun calendarSupportsSwipeToChangeMonth() {
        clickTag("paper-preview-CALENDAR")
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("calendar-month-title").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("calendar-paper").assertExists()
        composeRule.onNodeWithTag("calendar-holiday-refresh").assertExists()
        val before = composeRule.onNodeWithTag("calendar-month-title")
            .fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].single().text
        composeRule.onNodeWithTag("calendar-paper").performTouchInput { swipeLeft() }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            val after = composeRule.onNodeWithTag("calendar-month-title")
                .fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].single().text
            after != before
        }
    }

    @Test
    fun canvasAndDetailUseDesktopPaperAppearance() {
        clickTag("paper-preview-CANVAS")
        composeRule.onNodeWithTag("canvas-paper").assertExists()
        composeRule.onNodeWithText("拖卡片摆位 · 点卡片看详情").assertDoesNotExist()
        assertEquals(1, composeRule.onAllNodesWithText("画布").fetchSemanticsNodes().size)
        clickTag("canvas-expand-button")
        composeRule.onNodeWithTag("canvas-expanded-surface").assertExists()
        composeRule.onNodeWithTag("canvas-expanded-board").assertExists()
        clickTag("canvas-collapse-button")
        composeRule.onNodeWithTag("canvas-expanded-board").assertDoesNotExist()

        clickTag("paper-preview-TODAY")
        clickDescription("添加任务")
        composeRule.onNodeWithTag("detail-sheet").assertExists()
        composeRule.onNodeWithTag("detail-title-line").assertExists()
        composeRule.onNodeWithTag("detail-meta-row").assertExists()
        composeRule.onNodeWithTag("detail-footer").assertExists()
        clickTag("detail-reminder-cell")
        clickText("提前 5 分钟")
        composeRule.onNodeWithText("提前 5 分钟").assertExists()
        clickTag("detail-recurrence-cell")
        clickText("每天")
        composeRule.onNodeWithText("每天").assertExists()
    }

    @Test
    fun detailDraftSavesOnBackButtonAndSystemBack() {
        clickTag("paper-preview-TOMORROW")
        clickDescription("添加任务")
        val title = "保存待办${System.currentTimeMillis()}"
        composeRule.onNodeWithTag("task-title-input").performTextInput("明天下午3点$title")
        composeRule.onNodeWithText("返回").assertExists()
        composeRule.onNodeWithText("备注").assertDoesNotExist()
        clickTag("detail-back-button")
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("editor-paper").fetchSemanticsNodes().isEmpty() &&
                composeRule.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty()
        }

        clickText(title)
        clickTag("detail-reminder-cell")
        clickText("提前 5 分钟")
        clickTag("detail-recurrence-cell")
        clickText("每天")
        clickTag("detail-back-button")
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("editor-paper").fetchSemanticsNodes().isEmpty()
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("⏰ 提前5分钟").fetchSemanticsNodes().isNotEmpty()
        }

        clickText(title)
        composeRule.onNodeWithTag("detail-reminder-value", useUnmergedTree = true).assertTextEquals("提前 5 分钟")
        composeRule.onNodeWithTag("detail-recurrence-value", useUnmergedTree = true).assertTextEquals("每天")
        clickTag("detail-reminder-cell")
        clickText("提前 1 小时")
        clickTag("detail-recurrence-cell")
        clickText("每周")
        back()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("editor-paper").fetchSemanticsNodes().isEmpty() &&
                composeRule.onAllNodesWithText("⏰ 提前1小时").fetchSemanticsNodes().isNotEmpty()
        }

        clickText(title)
        composeRule.onNodeWithTag("detail-reminder-value", useUnmergedTree = true).assertTextEquals("提前 1 小时")
        composeRule.onNodeWithTag("detail-recurrence-value", useUnmergedTree = true).assertTextEquals("每周")
        val timeText = composeRule.onNodeWithTag("detail-time-value", useUnmergedTree = true)
            .fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].single().text
        assertTrue(timeText.matches(Regex("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}")))
    }

    @Test
    fun detailShowsCompletionAndDeletionStampsAndUndatedTaskMovesToToday() {
        clickTag("paper-preview-UNDATED")
        clickDescription("添加任务")
        val title = "印章待办${System.currentTimeMillis()}"
        composeRule.onNodeWithTag("task-title-input").performTextInput(title)
        clickText("保存")
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty()
        }

        clickText(title)
        clickText("完成")
        composeRule.onNodeWithTag("detail-completed-stamp").assertExists()
        composeRule.onNodeWithText("100").assertDoesNotExist()
        back()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("editor-paper").fetchSemanticsNodes().isEmpty()
        }

        clickTag("paper-preview-TODAY")
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty()
        }
        clickText(title)
        clickText("删除")
        composeRule.onNodeWithTag("detail-deleted-stamp").assertExists()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("editor-paper").fetchSemanticsNodes().isEmpty()
        }
        clickTag("paper-preview-TRASH")
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun deleteSnackbarDisappearsAutomatically() {
        clickDescription("添加任务")
        val title = "自动消失待办${System.currentTimeMillis()}"
        composeRule.onNodeWithTag("task-title-input").performTextInput(title)
        clickText("保存")
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty()
        }
        clickText(title)
        clickText("删除")
        composeRule.onNodeWithText("已移到回收站").assertExists()
        composeRule.waitUntil(timeoutMillis = 12_000) {
            composeRule.onAllNodesWithText("已移到回收站").fetchSemanticsNodes().isEmpty()
        }
    }

    @Test
    fun canvasPlaceListsExistingTasksBeforeOfferingCreate() {
        clickDescription("添加任务")
        val title = "已有待办${System.currentTimeMillis()}"
        composeRule.onNodeWithTag("task-title-input").performTextInput(title)
        clickText("保存")
        clickTag("paper-preview-CANVAS")
        clickTag("canvas-place-button")
        composeRule.onNodeWithTag("canvas-new-title").assertDoesNotExist()
        clickDescription("放置 $title")
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("canvas-place-button").assertExists()
    }

    @Test
    fun canvasPlacesNewTaskAndKeepsItWhenReturningToCanvas() {
        clickTag("paper-preview-CANVAS")
        clickTag("canvas-place-button")
        composeRule.onNodeWithTag("canvas-show-create").assertExists()
        composeRule.onNodeWithTag("canvas-new-title").assertDoesNotExist()
        clickTag("canvas-show-create")
        val title = "画布待办${System.currentTimeMillis()}"
        composeRule.onNodeWithTag("canvas-new-title").performTextInput(title)
        clickText("新建")
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty()
        }
        assert(composeRule.onAllNodesWithText("可执行 · 解锁 0 项").fetchSemanticsNodes().isNotEmpty())
        clickTag("paper-preview-TODAY")
        clickTag("paper-preview-CANVAS")
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun canvasCardsAreScaledDraggableAndSelectableForDeletion() {
        clickTag("paper-preview-CANVAS")
        clickTag("canvas-place-button")
        clickTag("canvas-show-create")
        val title = "拖拽待办${System.currentTimeMillis()}"
        composeRule.onNodeWithTag("canvas-new-title").performTextInput(title)
        clickText("新建")
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty()
        }
        val card = composeRule.onNodeWithText(title, useUnmergedTree = true).onParent()
        card.assertWidthIsEqualTo(118.5.dp)
        card.assertHeightIsEqualTo(58.5.dp)
        val before = card.fetchSemanticsNode().boundsInRoot
        card.performTouchInput {
            swipe(
                start = Offset(width * 0.2f, height * 0.65f),
                end = Offset(width * 0.8f, height * 0.65f),
                durationMillis = 300,
            )
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onNodeWithText(title, useUnmergedTree = true).onParent()
                .fetchSemanticsNode().boundsInRoot.left > before.left + 20f
        }
        composeRule.onNodeWithText(title, useUnmergedTree = true).onParent().performTouchInput { click() }
        composeRule.onNodeWithTag("canvas-remove-selected").assertExists()
        clickTag("canvas-remove-selected")
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText(title).fetchSemanticsNodes().isEmpty()
        }
    }

    @Test
    fun newlyCreatedCanvasTaskCanConnectToExistingTask() {
        val application = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as com.easytodo.wang.EasyTodoApplication
        val suffix = System.currentTimeMillis().toString()
        val existingTitle = "已有目标$suffix"
        val newTitle = "新建起点$suffix"
        val existing = runBlocking { application.taskRepository.addTask(existingTitle) }
        clickTag("paper-preview-CANVAS")
        clickTag("canvas-place-button")
        clickDescription("放置 $existingTitle")
        clickTag("canvas-place-button")
        clickTag("canvas-show-create")
        composeRule.onNodeWithTag("canvas-new-title").performTextInput(newTitle)
        clickText("新建")
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithContentDescription("画布卡片 $newTitle").fetchSemanticsNodes().isNotEmpty()
        }
        val newId = runBlocking { application.taskRepository.tasks.value.first { it.title == newTitle }.id }
        val portBounds = composeRule.onNodeWithTag("canvas-port-$newId", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val targetBounds = composeRule.onNodeWithTag("canvas-card-${existing.id}", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        composeRule.onNodeWithTag("canvas-port-$newId", useUnmergedTree = true).performTouchInput {
            swipe(
                start = Offset(width / 2f, height / 2f),
                end = Offset(targetBounds.center.x - portBounds.left, targetBounds.center.y - portBounds.top),
                durationMillis = 350,
            )
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            runBlocking { application.taskRepository.tasks.value.first { it.id == existing.id }.prerequisiteIds } == listOf(newId)
        }
    }

    @Test
    fun canvasSupportsMultiplePrerequisitesForOneTask() {
        val application = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as com.easytodo.wang.EasyTodoApplication
        val suffix = System.currentTimeMillis().toString()
        val titles = List(3) { "多前置$it-$suffix" }
        val tasks = runBlocking { titles.map { application.taskRepository.addTask(it) } }
        clickTag("paper-preview-CANVAS")
        titles.forEach { title ->
            clickTag("canvas-place-button")
            clickDescription("放置 $title")
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithContentDescription("画布卡片 $title").fetchSemanticsNodes().isNotEmpty()
            }
        }
        repeat(2) { index ->
            val from = tasks[index].id
            val target = tasks[2].id
            val port = composeRule.onNodeWithTag("canvas-port-$from", useUnmergedTree = true)
            val portBounds = port.fetchSemanticsNode().boundsInRoot
            val targetBounds = composeRule.onNodeWithTag("canvas-card-$target", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            port.performTouchInput {
                swipe(
                    start = Offset(width / 2f, height / 2f),
                    end = Offset(targetBounds.center.x - portBounds.left, targetBounds.center.y - portBounds.top),
                    durationMillis = 350,
                )
            }
            composeRule.waitUntil(timeoutMillis = 5_000) {
                runBlocking { application.taskRepository.tasks.value.first { it.id == target }.prerequisiteIds } == tasks.take(index + 1).map { it.id }
            }
        }
        val fromBounds = composeRule.onNodeWithTag("canvas-card-${tasks[1].id}", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val targetBounds = composeRule.onNodeWithTag("canvas-card-${tasks[2].id}", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val boardBounds = composeRule.onNodeWithTag("canvas-board", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val midpoint = Offset((fromBounds.right + targetBounds.left) / 2f, (fromBounds.center.y + targetBounds.center.y) / 2f)
        composeRule.onNodeWithTag("canvas-board", useUnmergedTree = true).performTouchInput {
            click(Offset(midpoint.x - boardBounds.left, midpoint.y - boardBounds.top))
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            runBlocking { application.taskRepository.tasks.value.first { it.id == tasks[2].id }.prerequisiteIds } == listOf(tasks[0].id)
        }
    }

    @Test
    fun canvasCardRequiresDoubleTapToOpenDetails() {
        clickTag("paper-preview-CANVAS")
        clickTag("canvas-place-button")
        clickTag("canvas-show-create")
        val title = "双击待办${System.currentTimeMillis()}"
        composeRule.onNodeWithTag("canvas-new-title").performTextInput(title)
        clickText("新建")
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty()
        }
        val card = composeRule.onNodeWithText(title, useUnmergedTree = true).onParent()
        card.performTouchInput { click() }
        composeRule.onNodeWithTag("editor-paper").assertDoesNotExist()
        card.performTouchInput { doubleClick() }
        composeRule.onNodeWithTag("editor-paper").assertExists()
    }

    @Test
    fun canvasSelectionMovesToNewCardAndBlankTapClearsIt() {
        clickTag("paper-preview-CANVAS")
        val titles = List(2) { "选择待办$it-${System.currentTimeMillis()}" }
        titles.forEach { title ->
            clickTag("canvas-place-button")
            clickTag("canvas-show-create")
            composeRule.onNodeWithTag("canvas-new-title").performTextInput(title)
            clickText("新建")
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty()
            }
        }
        clickDescription("画布卡片 ${titles[0]}")
        assertEquals(
            "已选择",
            composeRule.onNodeWithContentDescription("画布卡片 ${titles[0]}")
                .fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.StateDescription],
        )
        clickDescription("画布卡片 ${titles[1]}")
        assertEquals(
            "已选择",
            composeRule.onNodeWithContentDescription("画布卡片 ${titles[1]}")
                .fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.StateDescription],
        )
        assertEquals(
            "未选择",
            composeRule.onNodeWithContentDescription("画布卡片 ${titles[0]}")
                .fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.StateDescription],
        )
        composeRule.onNodeWithTag("canvas-board").performTouchInput { click() }
        composeRule.onNodeWithTag("canvas-remove-selected").assertDoesNotExist()
    }

    @Test
    fun canvasLongPressBlankSelectsCardsAndShowsBatchDelete() {
        clickTag("paper-preview-CANVAS")
        repeat(2) { index ->
            clickTag("canvas-place-button")
            clickTag("canvas-show-create")
            val title = "多选待办$index-${System.currentTimeMillis()}"
            composeRule.onNodeWithTag("canvas-new-title").performTextInput(title)
            clickText("新建")
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty()
            }
        }
        composeRule.onNodeWithTag("canvas-board").performTouchInput {
            down(Offset(12f, 12f))
            advanceEventTime(700)
            up()
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("canvas-remove-selected").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("canvas-remove-selected").assertExists()
    }

    @Test
    fun todayRowShowsDesktopChipsOnOneRuledLine() {
        clickDescription("添加任务")
        val title = "带芯片待办${System.currentTimeMillis()}"
        composeRule.onNodeWithTag("task-title-input").performTextInput("今天下午3点$title")
        clickText("保存")
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("15:00").assertExists()
        composeRule.onNodeWithText(title, useUnmergedTree = true).onParent().assertHeightIsEqualTo(42.dp)
    }

    @Test
    fun calendarCascadeSwipeReturnsFromEditorToDayThenCenter() {
        clickDescription("添加任务")
        val title = "级联待办${System.currentTimeMillis()}"
        composeRule.onNodeWithTag("task-title-input").performTextInput("明天下午3点$title")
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
        clickText(title)
        composeRule.onNodeWithTag("editor-paper").assertIsDisplayed()
        composeRule.onRoot().performTouchInput { swipeRight() }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("editor-paper").fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNodeWithTag("day-paper").assertIsDisplayed()
        composeRule.onRoot().performTouchInput { swipeRight() }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("day-paper").fetchSemanticsNodes().isEmpty()
        }
    }

    @Test
    fun taskSearchCanBeUsedRepeatedly() {
        clickDescription("添加任务")
        val title = "重复搜索${System.currentTimeMillis()}"
        composeRule.onNodeWithTag("task-title-input").performTextInput("今天下午3点$title")
        clickText("保存")
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty()
        }
        val search = composeRule.onNodeWithTag("paper-search")
        search.performTextReplacement("重复搜索")
        composeRule.onNodeWithTag("search-result-0").assertIsDisplayed()
        clickTag("search-result-0")
        composeRule.onNodeWithTag("editor-paper").assertIsDisplayed()
        back()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("editor-paper").fetchSemanticsNodes().isEmpty()
        }
        search.performTextReplacement("重复搜索")
        composeRule.onNodeWithTag("search-result-0").assertIsDisplayed()
        search.performTextReplacement(title.takeLast(6))
        composeRule.onNodeWithTag("search-result-0").assertIsDisplayed()
    }

    @Test
    fun relatedTaskOpensTimelineThenCanvasThenDetailAndReturnsInOrder() {
        val application = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as com.easytodo.wang.EasyTodoApplication
        val suffix = System.currentTimeMillis().toString()
        val firstTitle = "级联前置$suffix"
        val secondTitle = "级联后置$suffix"
        runBlocking {
            val first = application.taskRepository.addTask(firstTitle, dueAtMillis = System.currentTimeMillis())
            val second = application.taskRepository.addTask(secondTitle)
            application.taskRepository.setPrerequisites(second.id, listOf(first.id))
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText(firstTitle).fetchSemanticsNodes().isNotEmpty()
        }
        clickText(firstTitle)
        composeRule.onNodeWithTag("timeline-paper").assertIsDisplayed()
        composeRule.onNodeWithText("1. $firstTitle").assertExists()
        composeRule.onNodeWithText("2. $secondTitle").assertExists()
        clickTag("timeline-canvas-switch")
        composeRule.onNodeWithTag("timeline-canvas-surface").assertExists()
        clickTag("canvas-place-button")
        clickTag("canvas-reset-button")
        clickTag("canvas-expand-button")
        clickTag("canvas-collapse-button")
        composeRule.onNodeWithText(secondTitle, useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText(secondTitle, useUnmergedTree = true).performTouchInput { doubleClick() }
        composeRule.onNodeWithTag("editor-paper").assertIsDisplayed()
        composeRule.onNodeWithTag("timeline-paper").assertExists()
        back()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("editor-paper").fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNodeWithTag("timeline-paper").assertIsDisplayed()
        composeRule.onRoot().performTouchInput { swipeRight() }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("timeline-paper").fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNodeWithTag("central-paper").assertIsDisplayed()
    }

    @Test
    fun detailCascadeSwipeSavesDetailDraft() {
        val application = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as com.easytodo.wang.EasyTodoApplication
        val suffix = System.currentTimeMillis().toString()
        val title = "两层滑动$suffix"
        val task = runBlocking {
            application.taskRepository.addTask(title, dueAtMillis = System.currentTimeMillis())
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty()
        }
        clickText(title)
        composeRule.onNodeWithTag("editor-paper").assertIsDisplayed()
        val editedTitle = "两层已保存$suffix"
        composeRule.onNodeWithTag("task-title-input").performTextReplacement(editedTitle)
        composeRule.onRoot().performTouchInput { swipeRight() }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("editor-paper").fetchSemanticsNodes().isEmpty()
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            runBlocking {
                application.taskRepository.tasks.value.firstOrNull { it.id == task.id }?.title
            } == editedTitle
        }
        composeRule.onNodeWithText(editedTitle).assertExists()
        cleanupTasksWithSuffix(suffix)
    }

    @Test
    fun timelineCascadeSwipeSavesDetailDraft() {
        val application = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as com.easytodo.wang.EasyTodoApplication
        val suffix = System.currentTimeMillis().toString()
        val prerequisiteTitle = "滑动前置$suffix"
        val dependentTitle = "滑动后置$suffix"
        val prerequisite = runBlocking {
            val first = application.taskRepository.addTask(prerequisiteTitle, dueAtMillis = System.currentTimeMillis())
            val second = application.taskRepository.addTask(dependentTitle)
            application.taskRepository.setPrerequisites(second.id, listOf(first.id))
            first
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText(prerequisiteTitle).fetchSemanticsNodes().isNotEmpty()
        }
        clickText(prerequisiteTitle)
        composeRule.onNodeWithTag("timeline-paper").assertIsDisplayed()
        clickText("1. $prerequisiteTitle")
        composeRule.onNodeWithTag("editor-paper").assertIsDisplayed()
        val editedTitle = "滑动已保存$suffix"
        composeRule.onNodeWithTag("task-title-input").performTextReplacement(editedTitle)
        composeRule.onRoot().performTouchInput { swipeRight() }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("editor-paper").fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNodeWithTag("timeline-paper").assertIsDisplayed()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            runBlocking {
                application.taskRepository.tasks.value.firstOrNull { it.id == prerequisite.id }?.title
            } == editedTitle
        }
        composeRule.onNodeWithText("1. $editedTitle").assertExists()
        cleanupTasksWithSuffix(suffix)
    }

    @Test
    fun calendarDayCascadeSwipeSavesDetailDraft() {
        clickDescription("添加任务")
        val suffix = System.currentTimeMillis().toString()
        val title = "日历滑动$suffix"
        composeRule.onNodeWithTag("task-title-input").performTextInput("明天下午3点$title")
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
        clickText(title)
        composeRule.onNodeWithTag("editor-paper").assertIsDisplayed()
        val editedTitle = "日历已保存$suffix"
        composeRule.onNodeWithTag("task-title-input").performTextReplacement(editedTitle)
        composeRule.onRoot().performTouchInput { swipeRight() }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("editor-paper").fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNodeWithTag("day-paper").assertIsDisplayed()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText(editedTitle).fetchSemanticsNodes().isNotEmpty()
        }
        cleanupTasksWithSuffix(suffix)
    }

    @Test
    fun calendarTimelineCascadeSwipeSavesDetailDraft() {
        val application = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as com.easytodo.wang.EasyTodoApplication
        val suffix = System.currentTimeMillis().toString()
        val prerequisiteTitle = "四层前置$suffix"
        val dependentTitle = "四层后置$suffix"
        val tomorrow = LocalDate.now().plusDays(1)
        val dueAtMillis = tomorrow.atTime(15, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val prerequisite = runBlocking {
            val first = application.taskRepository.addTask(prerequisiteTitle, dueAtMillis = dueAtMillis)
            val second = application.taskRepository.addTask(dependentTitle)
            application.taskRepository.setPrerequisites(second.id, listOf(first.id))
            first
        }
        clickTag("paper-preview-CALENDAR")
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("calendar-day-$tomorrow").fetchSemanticsNodes().isNotEmpty()
        }
        clickTag("calendar-day-$tomorrow")
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("day-paper").fetchSemanticsNodes().isNotEmpty()
        }
        clickText(prerequisiteTitle)
        composeRule.onNodeWithTag("timeline-paper").assertIsDisplayed()
        clickText("1. $prerequisiteTitle")
        composeRule.onNodeWithTag("editor-paper").assertIsDisplayed()
        val editedTitle = "四层已保存$suffix"
        composeRule.onNodeWithTag("task-title-input").performTextReplacement(editedTitle)
        composeRule.onRoot().performTouchInput { swipeRight() }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("editor-paper").fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNodeWithTag("timeline-paper").assertIsDisplayed()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            runBlocking {
                application.taskRepository.tasks.value.firstOrNull { it.id == prerequisite.id }?.title
            } == editedTitle
        }
        composeRule.onNodeWithText("1. $editedTitle").assertExists()
        cleanupTasksWithSuffix(suffix)
    }

    @Test
    fun permissionDocumentOffersNotificationBatteryAndAutoStartControls() {
        composeRule.onNodeWithTag("settings-button").performClick()
        composeRule.onNodeWithTag("settings-paper-PERMISSIONS", useUnmergedTree = true).performClick()
        composeRule.onNodeWithText("通知权限", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("精确提醒", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("settings-scroll").performScrollToNode(hasText("电池优化"))
        composeRule.onNodeWithText("电池优化", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("自启动", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("settings-paper-ABOUT", useUnmergedTree = true).assertExists()
    }

    @Test
    fun calendarPreviewUsesCalendarAppearanceInsteadOfPaper() {
        composeRule.onNodeWithTag("calendar-preview", useUnmergedTree = true).assertExists()
        clickTag("paper-preview-CALENDAR")
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("calendar-paper").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("calendar-preview", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun addEditorHidesInputHintAndStepList() {
        clickDescription("添加任务")
        composeRule.onNodeWithTag("editor-paper").assertIsDisplayed()
        composeRule.onNodeWithText("可输入：明天下午3点开会、周五、12月20日、提前5分钟").assertDoesNotExist()
        composeRule.onNodeWithText("步骤").assertDoesNotExist()
    }

    private fun boundsOf(tag: String): Rect =
        composeRule.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    private fun cleanupTasksWithSuffix(suffix: String) {
        val application = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as com.easytodo.wang.EasyTodoApplication
        runBlocking {
            application.taskRepository.tasks.value
                .filter { !it.isDeleted && suffix in it.title }
                .forEach { application.taskRepository.deleteTask(it.id) }
        }
    }

    private fun clickTag(tag: String) {
        composeRule.onNodeWithTag(tag, useUnmergedTree = true).performSemanticsAction(SemanticsActions.OnClick)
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
