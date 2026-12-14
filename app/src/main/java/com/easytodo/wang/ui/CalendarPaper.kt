package com.easytodo.wang.ui

import android.R.attr.maxHeight
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.easytodo.wang.data.TodoTask
import com.easytodo.wang.data.holiday.HolidayCalendar
import com.easytodo.wang.data.holiday.HolidayKind
import com.easytodo.wang.data.holiday.HolidayState
import com.easytodo.wang.data.holiday.ManualFetchResult
import com.easytodo.wang.data.holiday.badgeText
import com.easytodo.wang.ui.theme.EasyTodoColors
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlin.math.abs

@Composable
fun CalendarPaperSurface(
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .shadow(12.dp, RectangleShape)
            .background(EasyTodoColors.Paper, RectangleShape)
            .border(0.5.dp, EasyTodoColors.PaperBorder, RectangleShape),
    ) {
        Column(modifier = Modifier.fillMaxSize(), content = content)
    }
}

@Composable
fun CalendarPreview() {
    val month = remember { YearMonth.now() }
    val today = LocalDate.now()
    val firstOffset = (month.atDay(1).dayOfWeek.value + 6) % 7
    val dayCount = month.lengthOfMonth()
    val rowCount = (firstOffset + dayCount + 6) / 7

    Column(modifier = Modifier.fillMaxSize().background(EasyTodoColors.Paper).testTag("calendar-preview")) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .background(EasyTodoColors.Red)
                .padding(start = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "历",
                color = EasyTodoColors.PaperText,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Black,
                style = MaterialTheme.typography.displaySmall,
            )
            Column(modifier = Modifier.padding(start = 8.dp)) {
                Text(
                    text = "日历",
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                    color = EasyTodoColors.PaperText,
                    maxLines = 1,
                )
                Text(
                    text = "${month.year}年${month.monthValue}月",
                    style = MaterialTheme.typography.labelSmall,
                    color = EasyTodoColors.PaperText.copy(alpha = 0.8f),
                    maxLines = 1,
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
        ) {
            listOf("一", "二", "三", "四", "五", "六", "日").forEachIndexed { index, label ->
                Text(
                    text = label,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    color = if (index >= 5) EasyTodoColors.Red else EasyTodoColors.Ink2,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(start = 8.dp, end = 8.dp, bottom = 8.dp)
                .border(1.dp, EasyTodoColors.PaperBorder),
        ) {
            repeat(rowCount) { row ->
                Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    repeat(7) { column ->
                        val day = row * 7 + column - firstOffset + 1
                        val date = if (day in 1..dayCount) month.atDay(day) else null
                        Box(
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (date != null) {
                                val isToday = date == today
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .then(
                                            if (isToday) Modifier.background(EasyTodoColors.Red, CircleShape)
                                            else Modifier,
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "${date.dayOfMonth}",
                                        textAlign = TextAlign.Center,
                                        color = when {
                                            isToday -> EasyTodoColors.PaperText
                                            column >= 5 -> EasyTodoColors.Red
                                            else -> EasyTodoColors.Ink
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CalendarPaper(
    tasks: List<TodoTask>,
    selectedDate: LocalDate?,
    onDateSelected: (LocalDate) -> Unit,
    holidayCalendar: HolidayCalendar? = null,
    onMessage: (String) -> Unit = {},
    allTasks: List<TodoTask> = tasks,
) {
    var month by remember { mutableStateOf(YearMonth.now()) }
    val today = LocalDate.now()
    val context = LocalContext.current
    val effectiveHolidayCalendar = holidayCalendar ?: remember(context.applicationContext) {
        HolidayCalendar.fromContext(context.applicationContext)
    }
    val holidayState by effectiveHolidayCalendar.state.collectAsState()
    LaunchedEffect(effectiveHolidayCalendar, month.year) {
        effectiveHolidayCalendar.ensureYear(month.year)
    }
    val zoneId = ZoneId.systemDefault()
    val swipeThresholdPx = with(LocalDensity.current) { 48.dp.toPx() }
    val tasksByDay = tasks.groupBy { task ->
        task.dueAtMillis?.let { Instant.ofEpochMilli(it).atZone(zoneId).toLocalDate() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(EasyTodoColors.Paper)
            .testTag("calendar-paper"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
                .drawBehind {
                    drawRect(EasyTodoColors.Red)
//                    drawCalendarBindings()
                }
                .padding(start = 18.dp)
            ,verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "历",
                color = EasyTodoColors.PaperText,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Black,
                style = MaterialTheme.typography.displayMedium,
            )
            Column(modifier = Modifier.padding(start = 10.dp)) {
                Text(
                    text = "日历",
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                    color = EasyTodoColors.PaperText,
                    maxLines = 1,
                )
                Text(
                    text = "${month.year}年${month.monthValue}月",
                    style = MaterialTheme.typography.labelSmall,
                    color = EasyTodoColors.PaperText.copy(alpha = 0.8f),
                    maxLines = 1,
                )
            }
            Box(modifier = Modifier.weight(1f))
            HolidayRefreshButton(
                calendar = effectiveHolidayCalendar,
                state = holidayState,
                year = month.year,
                onMessage = onMessage,
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MonthButton(
                label = "‹",
                description = "上个月",
                onClick = { month = month.minusMonths(1) },
            )
            Text(
                text = "${month.year} 年 ${month.monthValue} 月",
                modifier = Modifier
                    .weight(1f)
                    .testTag("calendar-month-title"),
                color = EasyTodoColors.Red,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleLarge,
            )
            MonthButton(
                label = "›",
                description = "下个月",
                onClick = { month = month.plusMonths(1) },
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .height(24.dp),
        ) {
            listOf("一", "二", "三", "四", "五", "六", "日").forEachIndexed { index, label ->
                Text(
                    text = label,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    color = if (index >= 5) EasyTodoColors.Red else EasyTodoColors.Ink2,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }

        AnimatedContent(
            targetState = month,
            transitionSpec = {
                val direction = if (targetState > initialState) 1 else -1
                (
                    slideInHorizontally(tween(CALENDAR_MONTH_ANIM_MILLIS)) { width -> direction * width } +
                        fadeIn(tween(CALENDAR_MONTH_ANIM_MILLIS))
                    ).togetherWith(
                    slideOutHorizontally(tween(CALENDAR_MONTH_ANIM_MILLIS)) { width -> -direction * width } +
                        fadeOut(tween(CALENDAR_MONTH_ANIM_MILLIS)),
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 12.dp)
                .padding(top = 4.dp, bottom = 12.dp)
                .clipToBounds()
                .border(1.dp, EasyTodoColors.PaperBorder)
                .pointerInput(swipeThresholdPx) {
                    var totalDrag = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { totalDrag = 0f },
                        onHorizontalDrag = { _, dragAmount -> totalDrag += dragAmount },
                        onDragCancel = { totalDrag = 0f },
                        onDragEnd = {
                            if (abs(totalDrag) >= swipeThresholdPx) {
                                month = if (totalDrag < 0f) month.plusMonths(1) else month.minusMonths(1)
                            }
                            totalDrag = 0f
                        },
                    )
                },
            label = "calendar-month",
        ) { targetMonth ->
            MonthGrid(
                month = targetMonth,
                tasksByDay = tasksByDay,
                allTasks = allTasks,
                zoneId = zoneId,
                selectedDate = selectedDate,
                today = today,
                holidayCalendar = effectiveHolidayCalendar,
                onDateSelected = onDateSelected,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun MonthGrid(
    month: YearMonth,
    tasksByDay: Map<LocalDate?, List<TodoTask>>,
    allTasks: List<TodoTask>,
    zoneId: ZoneId,
    selectedDate: LocalDate?,
    today: LocalDate,
    holidayCalendar: HolidayCalendar,
    onDateSelected: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val firstOffset = (month.atDay(1).dayOfWeek.value + 6) % 7
    val dayCount = month.lengthOfMonth()
    val rowCount = (firstOffset + dayCount + 6) / 7
    val pastTasksByDay = remember(month, allTasks, today, zoneId, holidayCalendar) {
        com.easytodo.wang.data.TaskQueries.pastCalendarTasksByDay(
            tasks = allTasks,
            startDate = month.atDay(1),
            endDate = month.atEndOfMonth(),
            today = today,
            zoneId = zoneId,
            holidayCalendar = com.easytodo.wang.data.HolidayCalendar { date ->
                holidayCalendar.isWorkday(date)
            },
        )
    }
    Column(modifier = modifier) {
        repeat(rowCount) { row ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                repeat(7) { column ->
                    val day = row * 7 + column - firstOffset + 1
                    val date = if (day in 1..dayCount) month.atDay(day) else null
                    val dayTasks = when {
                        date == null -> emptyList()
                        date.isBefore(today) -> pastTasksByDay[date].orEmpty()
                        else -> tasksByDay[date].orEmpty()
                    }
                    val selected = date != null && date == selectedDate
                    val isToday = date == today
                    val holidayKind = date?.let { holidayCalendar.getKind(it) }
                        ?: HolidayKind.None

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .then(
                                if (date == null) {
                                    Modifier.drawBehind {
                                        drawRect(Color(0xFFF3EEE3))
                                        drawDiagonalHatching()
                                    }
                                } else {
                                    Modifier.background(
                                        when {
                                            selected -> Color(0xFFDCE8F4)
                                            else -> Color(0xFFFFFDF6)
                                        },
                                    )
                                },
                            )
                            .border(
                                width = if (selected) 1.5.dp else 0.7.dp,
                                color = when {
                                    selected -> EasyTodoColors.Blue
                                    else -> Color(0x338A6D3F)
                                },
                            )
                            .clickable(enabled = date != null) { date?.let(onDateSelected) }
                            .then(
                                if (date != null) {
                                    Modifier.testTag("calendar-day-$date")
                                } else {
                                    Modifier
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (date != null) {
                            Box(modifier = Modifier.align(Alignment.TopEnd)) {
                                HolidayBadge(date = date, kind = holidayKind)
                            }
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = if (isToday) {
                                    Modifier
                                        .size(26.dp)
                                        .border(1.5.dp, EasyTodoColors.Red, CircleShape)
                                } else {
                                    Modifier.size(26.dp)
                                },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = date?.dayOfMonth?.toString().orEmpty(),
                                    color = when {
                                        date == null -> Color.Transparent
                                        isToday || date.dayOfWeek.value >= 6 -> EasyTodoColors.Red
                                        selected -> EasyTodoColors.Blue
                                        else -> EasyTodoColors.Ink
                                    },
                                    fontFamily = FontFamily.Serif,
                                    fontWeight = if (isToday || selected) {
                                        FontWeight.Black
                                    } else {
                                        FontWeight.Bold
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                            val shownDots = dayTasks.take(CALENDAR_MAX_DOTS)
                            val dotSize = if (shownDots.size > 4) 3.dp else 4.dp
                            val dotSpacing = if (shownDots.size > 4) 1.dp else 2.dp
                            Row(
                                modifier = Modifier.height(6.dp),
                                horizontalArrangement = Arrangement.spacedBy(dotSpacing),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                shownDots.forEach { task ->
                                    Box(
                                        Modifier
                                            .size(dotSize)
                                            .background(
                                                if (task.isCompleted) {
                                                    EasyTodoColors.Green
                                                } else {
                                                    EasyTodoColors.Blue
                                                },
                                                CircleShape,
                                            ),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthButton(
    label: String,
    description: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(Color(0xFFFFFDF6))
            .border(1.dp, EasyTodoColors.Red, CircleShape)
            .semantics { contentDescription = description }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = EasyTodoColors.Red,
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleLarge,
        )
    }
}

@Composable
private fun HolidayRefreshButton(
    calendar: HolidayCalendar,
    state: HolidayState,
    year: Int,
    onMessage: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var refreshing by remember(calendar) { mutableStateOf(false) }
    val loading = refreshing || state.manualFetchInProgress
    val description = when {
        loading -> "节假日刷新中"
        state.manualFetchFailed -> "节假日刷新失败，点击重试"
        else -> "刷新节假日"
    }
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .semantics { contentDescription = description }
            .clickable(enabled = !loading) {
                scope.launch {
                    refreshing = true
                    val message = try {
                        when (calendar.manualRefresh(year)) {
                            ManualFetchResult.Success -> "节假日已更新"
                            ManualFetchResult.Failed -> "节假日刷新失败，请稍后重试"
                            ManualFetchResult.AlreadyFetchedToday -> "今天已刷新过节假日"
                        }
                    } finally {
                        refreshing = false
                    }
                    onMessage(message)
                }
            }
            .padding(4.dp)
            .testTag("calendar-holiday-refresh"),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = EasyTodoColors.PaperText,
                strokeWidth = 2.dp,
            )
        } else {
            WifiGlyph(
                color = if (state.manualFetchFailed) {
                    Color(0xFFFFD7CF)
                } else {
                    EasyTodoColors.PaperText
                },
            )
        }
    }
}

@Composable
private fun HolidayBadge(date: LocalDate, kind: HolidayKind) {
    val label = kind.badgeText() ?: return
    val color = when (kind) {
        HolidayKind.Holiday -> EasyTodoColors.Red
        HolidayKind.AdjustedWorkday -> EasyTodoColors.Blue
        HolidayKind.None -> return
    }
    Text(
        text = label,
        modifier = Modifier
            .padding(1.dp)
            .background(color)
            .padding(horizontal = 2.dp)
            .testTag("calendar-holiday-badge-$date"),
        color = Color.White,
        fontSize = 8.sp,
        lineHeight = 9.sp,
        fontWeight = FontWeight.Black,
    )
}

@Composable
private fun WifiGlyph(color: Color = EasyTodoColors.PaperText) {
    Canvas(
        modifier = Modifier
            .size(24.dp)
            .semantics { contentDescription = "Wifi" },
    ) {
        val strokeWidth = 2.dp.toPx()
        val centerX = size.width / 2f
        val centerY = size.height * 0.82f
        listOf(11.dp.toPx(), 7.5.dp.toPx(), 4.dp.toPx()).forEach { radius ->
            drawArc(
                color = color,
                startAngle = 225f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(centerX - radius, centerY - radius),
                size = androidx.compose.ui.geometry.Size(radius * 2f, radius * 2f),
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
            )
        }
        drawCircle(
            color = color,
            radius = 1.5.dp.toPx(),
            center = Offset(centerX, centerY),
        )
    }
}

private fun DrawScope.drawCalendarBindings() {
    val ringCount = ((size.width - 72.dp.toPx()) / 48.dp.toPx()).toInt().coerceIn(3, 8)
    val left = 40.dp.toPx()
    val right = size.width - 24.dp.toPx()
    val spacing = if (ringCount > 1) (right - left) / (ringCount - 1) else 0f

    repeat(ringCount) { index ->
        val x = left + spacing * index
        drawBindingRing(x)
        drawBindingRing(x + 4.dp.toPx())
    }
}

private fun DrawScope.drawBindingRing(x: Float) {
    val width = 8.dp.toPx()
    val top = -3.dp.toPx()
    val bottom = 20.dp.toPx()
    val path = Path().apply {
        moveTo(x, bottom)
        cubicTo(x - width, bottom, x - width, top, x, top)
        cubicTo(x + width, top, x + width, bottom, x, bottom)
        close()
    }

    drawPath(
        path = path,
        color = Color(0x66000000),
        style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
    drawPath(
        path = path,
        color = Color(0xFF4A4037),
        style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
    drawPath(
        path = path,
        color = Color(0xFFD8C7A4),
        style = Stroke(width = 0.7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}

private fun DrawScope.drawDiagonalHatching() {
    clipRect {
        val spacing = 8.dp.toPx()
        var startX = -size.height
        while (startX < size.width) {
            drawLine(
                color = Color(0x1A8A6D3F),
                start = Offset(startX, size.height),
                end = Offset(startX + size.height, 0f),
                strokeWidth = 1f,
            )
            startX += spacing
        }
    }
}

private const val CALENDAR_MONTH_ANIM_MILLIS = 220
private const val CALENDAR_MAX_DOTS = 8
