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
}
