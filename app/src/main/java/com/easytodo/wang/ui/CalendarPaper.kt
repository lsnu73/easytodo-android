package com.easytodo.wang.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.easytodo.wang.data.TodoTask
import com.easytodo.wang.ui.theme.EasyTodoColors
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

@Composable
fun CalendarPaper(
    tasks: List<TodoTask>,
    selectedDate: LocalDate?,
    onDateSelected: (LocalDate) -> Unit,
) {
    var month by remember { mutableStateOf(YearMonth.now()) }
    val today = LocalDate.now()
    val zoneId = ZoneId.systemDefault()
    val firstOffset = (month.atDay(1).dayOfWeek.value + 6) % 7
    val tasksByDay = tasks.groupBy { task ->
        task.dueAtMillis?.let { Instant.ofEpochMilli(it).atZone(zoneId).toLocalDate() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 54.dp, end = 8.dp, top = 4.dp, bottom = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.size(30.dp).clip(CircleShape)
                    .background(Color(0xFFFFFDF6))
                    .border(1.dp, EasyTodoColors.Red, CircleShape)
                    .clickable { month = month.minusMonths(1) },
                contentAlignment = Alignment.Center,
            ) { Text("‹", color = EasyTodoColors.Red, fontFamily = FontFamily.Serif, style = MaterialTheme.typography.titleMedium) }
            Text(
                text = "${month.year} 年 ${month.monthValue} 月",
                modifier = Modifier.padding(horizontal = 14.dp),
                color = EasyTodoColors.Red,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Black,
                style = MaterialTheme.typography.titleMedium,
            )
            Box(
                modifier = Modifier.size(30.dp).clip(CircleShape)
                    .background(Color(0xFFFFFDF6))
                    .border(1.dp, EasyTodoColors.Red, CircleShape)
                    .clickable { month = month.plusMonths(1) },
                contentAlignment = Alignment.Center,
            ) { Text("›", color = EasyTodoColors.Red, fontFamily = FontFamily.Serif, style = MaterialTheme.typography.titleMedium) }
        }
        Row(modifier = Modifier.fillMaxWidth().height(24.dp)) {
            listOf("一", "二", "三", "四", "五", "六", "日").forEachIndexed { index, label ->
                Text(
                    text = label,
                    modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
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
                .border(1.dp, EasyTodoColors.PaperBorder),
        ) {
            repeat(6) { row ->
                Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    repeat(7) { column ->
                        val day = row * 7 + column - firstOffset + 1
                        val date = if (day in 1..month.lengthOfMonth()) month.atDay(day) else null
                        val dayTasks = date?.let { tasksByDay[it].orEmpty() }.orEmpty()
                        val selected = date != null && date == selectedDate
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .background(
                                    when {
                                        selected -> Color(0x242F5D8A)
                                        date == null -> Color(0x668A6D3F)
                                        else -> Color(0xFFFFFDF6)
                                    },
                                )
                                .border(
                                    width = if (selected) 2.dp else 0.7.dp,
                                    color = if (selected) EasyTodoColors.Blue else Color(0x388A6D3F),
                                )
                                .clickable(enabled = date != null) { date?.let(onDateSelected) }
                                .then(if (date != null) Modifier.testTag("calendar-day-$date") else Modifier),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    modifier = if (date == today) {
                                        Modifier
                                            .size(24.dp)
                                            .border(1.5.dp, EasyTodoColors.Red, CircleShape)
                                    } else {
                                        Modifier.size(24.dp)
                                    },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = date?.dayOfMonth?.toString().orEmpty(),
                                        color = when {
                                            date == null -> Color.Transparent
                                            date == today || date.dayOfWeek.value >= 6 -> EasyTodoColors.Red
                                            else -> EasyTodoColors.Ink
                                        },
                                        fontFamily = FontFamily.Serif,
                                        fontWeight = if (date == today) FontWeight.Black else FontWeight.Bold,
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                }
                                if (dayTasks.isNotEmpty()) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                        dayTasks.take(4).forEach { task ->
                                            Box(
                                                Modifier
                                                    .size(4.dp)
                                                    .background(
                                                        if (task.isCompleted) EasyTodoColors.Green else EasyTodoColors.Blue,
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
    }
}
