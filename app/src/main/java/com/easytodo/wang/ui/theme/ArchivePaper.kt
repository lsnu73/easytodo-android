package com.easytodo.wang.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

private val ArchiveBrown = Color(0xFF5B4C31)
private val KraftLight = Color(0xFFE6D7B4)
private val KraftDark = Color(0xFFD3C199)

@Composable
fun ArchivePaper(
    modifier: Modifier = Modifier,
    preview: Boolean = false,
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
    }
}
