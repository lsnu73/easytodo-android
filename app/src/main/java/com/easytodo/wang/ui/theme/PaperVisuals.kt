package com.easytodo.wang.ui.theme

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.random.Random

@Composable
fun Modifier.deskBackground(): Modifier {
    val noise = remember { createNoiseBitmap() }
    return drawBehind {
        drawRect(
            Brush.verticalGradient(
                0f to EasyTodoColors.Wood1,
                0.45f to EasyTodoColors.Wood2,
                1f to EasyTodoColors.Wood3,
            ),
        )
        drawRect(
            Brush.radialGradient(
                colors = listOf(Color(0x4DFFE2A0), Color.Transparent),
                center = Offset(size.width * 0.5f, size.height * 0.38f),
                radius = maxOf(size.width, size.height) * 0.62f,
            ),
        )
        drawRect(
            Brush.radialGradient(
                colors = listOf(Color(0x80000000), Color.Transparent),
                center = Offset(size.width * 0.5f, size.height * 1.15f),
                radius = maxOf(size.width, size.height) * 0.85f,
            ),
        )

        val lineStep = 6.dp.roundToPx()
        for (y in 0 until size.height.roundToInt() step lineStep) {
            drawLine(
                color = Color(0x09FFFFFF),
                start = Offset(0f, y.toFloat()),
                end = Offset(size.width, y.toFloat()),
                strokeWidth = 1f,
            )
        }
        val seamStep = 96.dp.roundToPx()
        for (x in 0 until size.width.roundToInt() step seamStep) {
            drawLine(
                color = Color(0x1A000000),
                start = Offset(x.toFloat(), 0f),
                end = Offset(x.toFloat(), size.height),
                strokeWidth = 2.dp.toPx(),
            )
        }
        drawNoise(noise, alpha = 38)
    }
}

val PaperBindingLineX = 30.dp
val PaperPunchHoleX = 13.dp

@Composable
fun Modifier.paperBackground(pitch: Dp = 42.dp): Modifier {
    val noise = remember { createNoiseBitmap() }
    return drawBehind {
        drawRect(
            Brush.verticalGradient(
                colors = listOf(EasyTodoColors.Paper, EasyTodoColors.Paper2),
            ),
        )
        drawRect(
            Brush.linearGradient(
                colors = listOf(Color(0x61FFFFFF), Color.Transparent),
                start = Offset.Zero,
                end = Offset(size.width, size.height * 0.22f),
            ),
        )

        val pitchPx = pitch.roundToPx()
        if (pitchPx > 0) {
            for (y in pitchPx - 1 until size.height.roundToInt() step pitchPx) {
                drawLine(
                    color = Color(0x57587898),
                    start = Offset(0f, y.toFloat()),
                    end = Offset(size.width, y.toFloat()),
                    strokeWidth = 1f,
                )
            }
        }
        drawLine(
            color = Color(0x85B84E46),
            start = Offset(PaperBindingLineX.toPx(), 0f),
            end = Offset(PaperBindingLineX.toPx(), size.height),
            strokeWidth = 1.5.dp.toPx(),
        )

        val holeX = PaperPunchHoleX.toPx()
        val holeRadius = 7.5.dp.toPx()
        listOf(0.17f, 0.5f, 0.83f).forEach { fraction ->
            val holeY = size.height * fraction
            drawCircle(
                color = Color(0x8CFFFFFF),
                radius = holeRadius,
                center = Offset(holeX, holeY + 1.dp.toPx()),
            )
            drawCircle(
                color = Color(0xFF171D25),
                radius = holeRadius,
                center = Offset(holeX, holeY),
            )
            drawCircle(
                color = Color(0xFF090C10),
                radius = holeRadius * 0.72f,
                center = Offset(holeX, holeY - 1.dp.toPx()),
            )
        }
        drawNoise(noise, alpha = 26)
    }
}

@Composable
fun PaperSheet(
    modifier: Modifier = Modifier,
    pitch: Dp = 42.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(modifier = modifier) {
        Box(
            Modifier
                .matchParentSize()
                .offset(x = 3.dp, y = 5.dp)
                .rotate(0.12f)
                .shadow(3.dp, RectangleShape)
                .background(EasyTodoColors.Paper3)
                .border(0.5.dp, EasyTodoColors.PaperBorder, RectangleShape),
        )
        Box(
            Modifier
                .matchParentSize()
                .offset(x = 1.dp, y = 2.dp)
                .rotate(-0.08f)
                .shadow(2.dp, RectangleShape)
                .background(EasyTodoColors.Paper2)
                .border(0.5.dp, EasyTodoColors.PaperBorder, RectangleShape),
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .shadow(12.dp, RectangleShape)
                .paperBackground(pitch)
                .border(0.5.dp, EasyTodoColors.PaperBorder, RectangleShape),
            content = content,
        )
    }
}

// 沿四条边按固定种子咬出小缺口，返回闭合多边形的 x、y 交替序列。
internal fun damagedPaperPolygon(
    width: Float,
    height: Float,
    notch: Float,
    step: Float,
    seed: Int = 20261212,
): FloatArray {
    val random = Random(seed)
    val points = mutableListOf<Float>()

    fun edge(fromX: Float, fromY: Float, toX: Float, toY: Float, inwardX: Float, inwardY: Float) {
        points += fromX
        points += fromY
        val length = hypot(toX - fromX, toY - fromY)
        if (length <= 0f || step <= 0f) return
        val count = (length / step).toInt()
        if (count < 2) return
        val directionX = (toX - fromX) / length
        val directionY = (toY - fromY) / length
        for (index in 1 until count) {
            if (random.nextFloat() >= 0.45f) continue
            val position = (index + random.nextFloat() * 0.4f) / count
            val centerX = fromX + (toX - fromX) * position
            val centerY = fromY + (toY - fromY) * position
            val half = step * 0.18f
            val depth = notch * (0.35f + random.nextFloat() * 0.65f)
            points += centerX - directionX * half
            points += centerY - directionY * half
            points += centerX + inwardX * depth
            points += centerY + inwardY * depth
            points += centerX + directionX * half
            points += centerY + directionY * half
        }
    }

    edge(0f, 0f, width, 0f, 0f, 1f)
    edge(width, 0f, width, height, -1f, 0f)
    edge(width, height, 0f, height, 0f, -1f)
    edge(0f, height, 0f, 0f, 1f, 0f)
    return points.toFloatArray()
}

private fun damagedPaperShape(notch: Dp, step: Dp): Shape = object : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val polygon = damagedPaperPolygon(
            width = size.width,
            height = size.height,
            notch = with(density) { notch.toPx() },
            step = with(density) { step.toPx() },
        )
        val path = Path().apply {
            moveTo(polygon[0], polygon[1])
            var index = 2
            while (index + 1 < polygon.size) {
                lineTo(polygon[index], polygon[index + 1])
                index += 2
            }
            close()
        }
        return Outline.Generic(path)
    }
}

// 回收站使用的素色纸面：没有横格、装订线和打孔，边缘带破损缺口。
@Composable
fun DamagedPaperSheet(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = remember { damagedPaperShape(notch = 4.dp, step = 54.dp) }
    val noise = remember { createNoiseBitmap() }
    Column(
        modifier = modifier
            .shadow(12.dp, shape)
            .clip(shape)
            .drawBehind {
                drawRect(
                    Brush.verticalGradient(
                        colors = listOf(EasyTodoColors.Paper, EasyTodoColors.Paper2),
                    ),
                )
                drawRect(
                    Brush.linearGradient(
                        colors = listOf(Color(0x61FFFFFF), Color.Transparent),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height * 0.22f),
                    ),
                )
                drawNoise(noise, alpha = 26)
            }
            .border(0.5.dp, EasyTodoColors.PaperBorder, shape),
        content = content,
    )
}

@Composable
fun PaperHeader(
    title: String,
    count: String? = null,
    compact: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = if (compact) 50.dp else 64.dp)
                .padding(start = if (compact) PaperBindingLineX else 64.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                modifier = Modifier.weight(1f),
                style = if (compact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                color = EasyTodoColors.Ink,
            )
            if (count != null) {
                Text(
                    text = count,
                    style = MaterialTheme.typography.labelMedium,
                    color = EasyTodoColors.Ink3,
                )
            }
            actions()
        }
        HorizontalDivider(color = EasyTodoColors.Red.copy(alpha = 0.45f), thickness = 2.dp)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeskTopBar(
    title: String,
    actions: @Composable RowScope.() -> Unit = {},
) {
    TopAppBar(
        title = {
            Text(
                text = title,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                color = EasyTodoColors.BrassLight,
            )
        },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color(0xE0301F0D),
            titleContentColor = EasyTodoColors.BrassLight,
            actionIconContentColor = EasyTodoColors.BrassLight,
        ),
    )
}

@Composable
fun deskTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = EasyTodoColors.PaperText,
    unfocusedTextColor = EasyTodoColors.PaperText,
    focusedContainerColor = Color(0x59000000),
    unfocusedContainerColor = Color(0x59000000),
    cursorColor = EasyTodoColors.BrassLight,
    focusedBorderColor = EasyTodoColors.Brass,
    unfocusedBorderColor = Color(0xFF6B5433),
    focusedLabelColor = EasyTodoColors.BrassLight,
    unfocusedLabelColor = Color(0xFFCBB684),
    focusedLeadingIconColor = EasyTodoColors.BrassLight,
    unfocusedLeadingIconColor = Color(0xFFCBB684),
)

@Composable
fun paperTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = EasyTodoColors.Ink,
    unfocusedTextColor = EasyTodoColors.Ink,
    focusedContainerColor = Color.Transparent,
    unfocusedContainerColor = Color.Transparent,
    cursorColor = EasyTodoColors.Red,
    focusedBorderColor = EasyTodoColors.Ink2,
    unfocusedBorderColor = EasyTodoColors.Ink3,
    focusedLabelColor = EasyTodoColors.Ink2,
    unfocusedLabelColor = EasyTodoColors.Ink3,
)

@Composable
fun deskFilterChipColors(selected: Boolean) = FilterChipDefaults.filterChipColors(
    containerColor = Color(0x59000000),
    labelColor = EasyTodoColors.PaperText,
    selectedContainerColor = EasyTodoColors.Brass,
    selectedLabelColor = EasyTodoColors.Ink,
)

private fun createNoiseBitmap(): Bitmap {
    val random = Random(20261118)
    val bitmap = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888)
    val pixels = IntArray(120 * 120) {
        val value = random.nextInt(110, 150)
        (255 shl 24) or (value shl 16) or (value shl 8) or value
    }
    bitmap.setPixels(pixels, 0, 120, 0, 0, 120, 120)
    return bitmap
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawNoise(
    noise: Bitmap,
    alpha: Int,
) {
    val paint = Paint().apply {
        shader = BitmapShader(noise, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        this.alpha = alpha
    }
    drawIntoCanvas { canvas ->
        canvas.nativeCanvas.drawRect(0f, 0f, size.width, size.height, paint)
    }
}
