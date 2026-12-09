package com.easytodo.wang.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfirmDialogCopyTest {
    @Test
    fun prerequisiteTitleUsesTodoWording() {
        assertEquals("前置待办未完成", ConfirmDialogCopy.PrerequisiteIncompleteTitle)
    }

    @Test
    fun prerequisiteButtonsDropParentheticalHints() {
        assertEquals("完成该待办及其前置任务", ConfirmDialogCopy.CompleteWithPrerequisites)
        assertEquals("仍然完成该待办", ConfirmDialogCopy.CompleteAnyway)
        assertEquals("取消", ConfirmDialogCopy.Cancel)
    }

    @Test
    fun prerequisiteMessageFollowsDesktopTemplate() {
        val message = ConfirmDialogCopy.prerequisiteIncompleteMessage("到建设银行更换手机号", 1)
        assertEquals(
            "当前待办“到建设银行更换手机号”仍有 1 个前置待办尚未完成，是否直接完成当前待办？",
            message.plainText(),
        )
    }

    @Test
    fun prerequisiteMessageBoldsOnlyTaskNameAndCount() {
        val message = ConfirmDialogCopy.prerequisiteIncompleteMessage("到建设银行更换手机号", 2)
        assertEquals(listOf("到建设银行更换手机号", "2"), message.filter { it.bold }.map { it.text })
        assertTrue(message.filterNot { it.bold }.all { it.text.isNotEmpty() })
    }

    @Test
    fun prerequisiteMessageKeepsOrderOfBoldSegments() {
        val message = ConfirmDialogCopy.prerequisiteIncompleteMessage("甲", 3)
        assertEquals("当前待办“", message[0].text)
        assertEquals("甲", message[1].text)
        assertEquals("”仍有 ", message[2].text)
        assertEquals("3", message[3].text)
        assertTrue(message[4].text.startsWith(" 个前置待办尚未完成"))
    }

    @Test
    fun stepDeleteTitleAndButtonsUseTodoWording() {
        assertEquals("删除分步待办", ConfirmDialogCopy.StepDeleteTitle)
        assertEquals("删除当前待办和后置待办", ConfirmDialogCopy.DeleteWithFollowing)
        assertEquals("只删除当前待办", ConfirmDialogCopy.DeleteCurrentOnly)
    }

    @Test
    fun stepDeleteMessageFollowsDesktopTemplate() {
        val message = ConfirmDialogCopy.stepDeleteMessage("到工商银行更换手机号", 2)
        assertEquals(
            "当前待办“到工商银行更换手机号”有 2 个后置待办，请选择只删除当前待办，还是连同后置待办一起删除。",
            message.plainText(),
        )
    }

    @Test
    fun stepDeleteMessageIsNotBold() {
        val message = ConfirmDialogCopy.stepDeleteMessage("到工商银行更换手机号", 2)
        assertTrue(message.none { it.bold })
    }

    @Test
    fun emptyTrashCopyStaysSinglePlainSegment() {
        assertEquals("清空回收站", ConfirmDialogCopy.EmptyTrashTitle)
        assertEquals("清空", ConfirmDialogCopy.EmptyTrashConfirm)
        assertEquals("回收站中的任务将永久删除，此操作无法撤销。", ConfirmDialogCopy.EmptyTrashMessage.plainText())
        assertTrue(ConfirmDialogCopy.EmptyTrashMessage.none { it.bold })
    }

    @Test
    fun recurringDeleteMessageBoldsOnlyTaskName() {
        val message = ConfirmDialogCopy.recurringDeleteMessage("每日喝水")
        assertEquals("当前待办“每日喝水”，请选择删除范围。", message.plainText())
        assertEquals(listOf("每日喝水"), message.filter { it.bold }.map { it.text })
    }

    @Test
    fun connectionErrorShowsBoldHostMutedUrlAndRedError() {
        val message = ConfirmDialogCopy.connectionErrorMessage("家里电脑", "http://192.168.1.2:8080", "连接超时")
        assertEquals("家里电脑\nhttp://192.168.1.2:8080\n连接超时", message.plainText())
        assertEquals(listOf("家里电脑"), message.filter { it.bold }.map { it.text })
        assertEquals(listOf("家里电脑"), message.filter { it.tone == DialogTextTone.Normal && it.bold }.map { it.text })
        assertEquals(listOf("\nhttp://192.168.1.2:8080"), message.filter { it.tone == DialogTextTone.Muted }.map { it.text })
        assertEquals(listOf("\n连接超时"), message.filter { it.tone == DialogTextTone.Error }.map { it.text })
    }

    @Test
    fun timeConflictMessageListsConflictsThenExplainsCancel() {
        val message = ConfirmDialogCopy.timeConflictMessage(listOf("甲 -> 乙", "乙 -> 丙"))
        assertEquals("甲 -> 乙\n乙 -> 丙\n\n前置任务应早于后置任务。取消不会保存这次时间修改。", message.plainText())
        assertTrue(message.none { it.bold })
    }

    @Test
    fun aiPrivacyAndNewVersionCopyKeepPlainSegments() {
        assertEquals(
            "任务标题与细节将发送到您在设置中配置的 AI 服务商。是否继续？",
            ConfirmDialogCopy.aiPrivacyMessage().plainText(),
        )
        assertEquals("发现新版本 v1.2.1", ConfirmDialogCopy.newVersionTitle("1.2.1"))
        assertEquals(
            "当前版本 v1.2.0，最新版本 v1.2.1。可以打开下载页手动下载。",
            ConfirmDialogCopy.newVersionMessage("1.2.0", "1.2.1").plainText(),
        )
    }
}
