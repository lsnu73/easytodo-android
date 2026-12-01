package com.easytodo.wang.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val ArchiveBrown = Color(0xFF5B4C31)
private val KraftLight = Color(0xFFE6D7B4)
private val KraftDark = Color(0xFFD3C199)

@Composable
fun ArchivePaper(
    modifier: Modifier = Modifier,
    preview: Boolean = false,
    showStamp: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(3.dp)
    Box(
        modifier = modifier
            .shadow(12.dp, shape)
            .background(Brush.verticalGradient(listOf(KraftLight, KraftDark)), shape)
            .border(1.2.dp, ArchiveBrown, shape),
    ) {
        if (!preview) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val scale = size.width / 620f
                drawRoundRect(
                    color = Color(0x598A6A3F),
                    topLeft = Offset(8.dp.toPx(), 8.dp.toPx()),
                    size = Size(size.width - 16.dp.toPx(), size.height - 16.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx()),
                    style = Stroke(1.dp.toPx()),
                )
                drawRoundRect(
                    color = Color(0x365B4C31),
                    topLeft = Offset(size.width * 0.56f, 0f),
                    size = Size(size.width * 0.28f, 16.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx()),
                    style = Stroke(1.dp.toPx()),
                )
                val barcodeX = size.width - 104.dp.toPx()
                val barcodeY = size.height - 28.dp.toPx()
                var stripe = 0
                while (stripe < 18) {
                    val width = if (stripe % 3 == 0) 2.dp.toPx() else 1.dp.toPx()
                    drawLine(ArchiveBrown.copy(alpha = 0.55f), Offset(barcodeX + stripe * 4.dp.toPx(), barcodeY), Offset(barcodeX + stripe * 4.dp.toPx(), barcodeY + 13.dp.toPx()), width)
                    stripe++
                }
                val holeX = 21.dp.toPx()
                val holeRadius = 7.dp.toPx()
                listOf(0.12f, 0.37f, 0.62f, 0.87f).forEach { fraction ->
                    drawCircle(Color(0xB85E503B), holeRadius, Offset(holeX, size.height * fraction))
                    drawCircle(
                        Color(0x9CF7EEDC),
                        holeRadius,
                        Offset(holeX, size.height * fraction),
                        style = Stroke(0.8.dp.toPx()),
                    )
                }
                drawRoundRect(
                    color = ArchiveBrown,
                    topLeft = Offset(34.dp.toPx(), -9.dp.toPx()),
                    size = Size(70.dp.toPx() * scale, 23.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx()),
                )
                val clipX = size.width - 35.dp.toPx()
                val clipY = 22.dp.toPx()
                drawLine(ArchiveBrown, Offset(clipX, clipY), Offset(clipX, clipY + 42.dp.toPx()), 2.dp.toPx())
                drawLine(ArchiveBrown, Offset(clipX + 6.dp.toPx(), clipY + 8.dp.toPx()), Offset(clipX + 6.dp.toPx(), clipY + 48.dp.toPx()), 2.dp.toPx())
                drawArc(
                    color = ArchiveBrown,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(clipX, clipY - 7.dp.toPx()),
                    size = Size(6.dp.toPx(), 14.dp.toPx()),
                    style = Stroke(2.dp.toPx()),
                )
                drawArc(
                    color = ArchiveBrown,
                    startAngle = 0f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(clipX, clipY + 35.dp.toPx()),
                    size = Size(6.dp.toPx(), 14.dp.toPx()),
                    style = Stroke(2.dp.toPx()),
                )
            }
        } else {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val holeX = 21.dp.toPx()
                val holeRadius = 7.dp.toPx()
                listOf(0.12f, 0.37f, 0.62f, 0.87f).forEach { fraction ->
                    drawCircle(Color(0xB85E503B), holeRadius, Offset(holeX, size.height * fraction))
                    drawCircle(
                        Color(0x9CF7EEDC),
                        holeRadius,
                        Offset(holeX, size.height * fraction),
                        style = Stroke(0.8.dp.toPx()),
                    )
                }
            }
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = if (preview) 12.dp else 46.dp,
                    top = if (preview) 8.dp else 22.dp,
                    end = if (preview) 12.dp else 24.dp,
                    bottom = if (preview) 8.dp else 22.dp,
                ),
            content = content,
        )
        if (showStamp && !preview) {
            Box(
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 18.dp, bottom = 18.dp)
                    .rotate(-12f).size(76.dp)
                    .border(1.5.dp, EasyTodoColors.Red.copy(alpha = 0.32f), CircleShape)
                    .testTag("settings-archive-stamp"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "easyTodo\n资料\n专用章",
                    color = EasyTodoColors.Red.copy(alpha = 0.32f),
                    fontFamily = FontFamily.Serif,
                    fontStyle = FontStyle.Italic,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
