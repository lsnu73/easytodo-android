package com.easytodo.wang.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.easytodo.wang.ui.theme.EasyTodoColors

data class DialogTextSegment(val text: String, val bold: Boolean = false)

data class PaperDialogAction(
    val label: String,
    val onClick: () -> Unit,
    val primary: Boolean = false,
    val testTag: String? = null,
)

object ConfirmDialogCopy {
    const val Cancel = "取消"

    const val PrerequisiteIncompleteTitle = "前置待办未完成"
    const val CompleteWithPrerequisites = "完成该待办及其前置任务"
    const val CompleteAnyway = "仍然完成该待办"

    const val StepDeleteTitle = "删除分步待办"
    const val DeleteWithFollowing = "删除当前待办和后置待办"
    const val DeleteCurrentOnly = "只删除当前待办"

    const val EmptyTrashTitle = "清空回收站"
    const val EmptyTrashConfirm = "清空"
    val EmptyTrashMessage = listOf(DialogTextSegment("回收站中的任务将永久删除，此操作无法撤销。"))

    fun prerequisiteIncompleteMessage(taskTitle: String, incompleteCount: Int): List<DialogTextSegment> = listOf(
        DialogTextSegment("当前待办“"),
        DialogTextSegment(taskTitle, bold = true),
        DialogTextSegment("”仍有 "),
        DialogTextSegment(incompleteCount.toString(), bold = true),
        DialogTextSegment(" 个前置待办尚未完成，是否直接完成当前待办？"),
    )

    fun stepDeleteMessage(taskTitle: String, followingCount: Int): List<DialogTextSegment> = listOf(
        DialogTextSegment("当前待办“$taskTitle”有 $followingCount 个后置待办，请选择只删除当前待办，还是连同后置待办一起删除。"),
    )
}

fun List<DialogTextSegment>.plainText(): String = joinToString("") { it.text }

private val TitleToMessageSpacing = 16.dp
private val MessageToActionsSpacing = 40.dp
private val ActionSpacing = 14.dp

@Composable
fun PaperConfirmDialog(
    title: String,
    message: List<DialogTextSegment>,
    actions: List<PaperDialogAction>,
    onDismiss: () -> Unit,
) {
    val body = remember(message) {
        buildAnnotatedString {
            message.forEach { segment ->
                if (segment.bold) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(segment.text) }
                else append(segment.text)
            }
        }
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = title,
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(TitleToMessageSpacing))
                Text(
                    text = body,
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.bodyLarge,
                    color = EasyTodoColors.Ink2,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(MessageToActionsSpacing))
                if (actions.size == 2) {
                    Row(horizontalArrangement = Arrangement.spacedBy(ActionSpacing)) {
                        actions.forEach { action -> PaperDialogButton(action, Modifier.weight(1f)) }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(ActionSpacing)) {
                        actions.forEach { action -> PaperDialogButton(action) }
                    }
                }
            }
        }
    }
}

@Composable
private fun PaperDialogButton(action: PaperDialogAction, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(10.dp)
    var decorated = modifier.fillMaxWidth().height(46.dp).clip(shape)
    decorated = if (action.primary) {
        decorated.background(Brush.verticalGradient(listOf(EasyTodoColors.BrassLight, EasyTodoColors.Brass)))
    } else {
        decorated.background(EasyTodoColors.Paper2).border(1.5.dp, EasyTodoColors.Ink3, shape)
    }
    action.testTag?.let { decorated = decorated.testTag(it) }
    Box(
        modifier = decorated.clickable(onClick = action.onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = action.label,
            color = EasyTodoColors.Ink,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
    }
}
