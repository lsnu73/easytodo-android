package com.easytodo.wang.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import com.easytodo.wang.EasyTodoApplication
import com.easytodo.wang.MainActivity
import com.easytodo.wang.R
import com.easytodo.wang.data.HolidayCalendar
import com.easytodo.wang.data.TodoTask
import com.easytodo.wang.data.widget.WidgetTaskItem
import com.easytodo.wang.data.widget.WidgetTaskModel
import com.easytodo.wang.data.widget.WidgetTodayData
import com.easytodo.wang.data.widget.WidgetWeekDay
import com.easytodo.wang.notifications.ACTION_OPEN_TASK
import com.easytodo.wang.notifications.EXTRA_TASK_ID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.ZoneId

object WidgetUpdater {
    private const val REQUEST_ADD_TASK = 4201
    private const val REQUEST_REFRESH_TODAY = 4202
    private const val REQUEST_REFRESH_WEEK = 4203

    fun updateAll(
        context: Context,
        tasks: List<TodoTask>,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ) {
        val application = context.applicationContext as? EasyTodoApplication ?: return
        val calendar = HolidayCalendar { date -> application.holidayCalendar.isWorkday(date) }
        val manager = AppWidgetManager.getInstance(context)
        val today = WidgetTaskModel.today(tasks, nowMillis, zoneId, calendar)
        val week = WidgetTaskModel.week(tasks, nowMillis, zoneId, calendar)
        updateToday(context, manager, today, zoneId)
        updateWeek(context, manager, week, zoneId)
    }

    suspend fun refreshFromStorage(context: Context) {
        val application = context.applicationContext as? EasyTodoApplication ?: return
        application.taskRepository.load()
        withContext(Dispatchers.Main) {
            updateAll(context, application.taskRepository.tasks.value)
        }
    }

    private fun updateToday(
        context: Context,
        manager: AppWidgetManager,
        data: WidgetTodayData,
        zoneId: ZoneId,
    ) {
        val ids = manager.getAppWidgetIds(ComponentName(context, TodayWidgetProvider::class.java))
        if (ids.isEmpty()) return
        val views = buildTodayViews(context, data, zoneId)
        ids.forEach { manager.updateAppWidget(it, views) }
    }

    private fun updateWeek(
        context: Context,
        manager: AppWidgetManager,
        days: List<WidgetWeekDay>,
        zoneId: ZoneId,
    ) {
        val ids = manager.getAppWidgetIds(ComponentName(context, WeekWidgetProvider::class.java))
        if (ids.isEmpty()) return
        val views = buildWeekViews(context, days, zoneId)
        ids.forEach { manager.updateAppWidget(it, views) }
    }

    private fun buildTodayViews(
        context: Context,
        data: WidgetTodayData,
        zoneId: ZoneId,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_today)
        views.setOnClickPendingIntent(R.id.widget_add, addTaskIntent(context))
        views.setOnClickPendingIntent(R.id.widget_refresh, refreshIntent(context, REQUEST_REFRESH_TODAY))
        views.removeAllViews(R.id.widget_task_list)
        data.items.forEach { item ->
            views.addView(R.id.widget_task_list, todayRow(context, item, zoneId))
        }
        views.setViewVisibility(
            R.id.widget_empty,
            if (data.items.isEmpty()) View.VISIBLE else View.GONE,
        )
        if (data.hiddenCount > 0) {
            views.setTextViewText(
                R.id.widget_more,
                context.getString(R.string.widget_hidden_count, data.hiddenCount),
            )
            views.setViewVisibility(R.id.widget_more, View.VISIBLE)
        } else {
            views.setViewVisibility(R.id.widget_more, View.GONE)
        }
        return views
    }

    private fun todayRow(context: Context, item: WidgetTaskItem, zoneId: ZoneId): RemoteViews {
        val row = RemoteViews(context.packageName, R.layout.widget_today_row)
        row.setTextViewText(R.id.widget_task_title, item.title)
        row.setTextViewText(R.id.widget_task_time, WidgetTaskModel.formatDueTime(item.dueAtMillis, zoneId))
        val stepLabel = item.stepLabel
        if (stepLabel.isNullOrEmpty()) {
            row.setViewVisibility(R.id.widget_task_step, View.GONE)
        } else {
            row.setTextViewText(R.id.widget_task_step, stepLabel)
            row.setViewVisibility(R.id.widget_task_step, View.VISIBLE)
        }
        row.setOnClickPendingIntent(R.id.widget_task_check, completeIntent(context, item))
        val openIntent = openTaskIntent(context, item.taskId)
        row.setOnClickPendingIntent(R.id.widget_task_title, openIntent)
        row.setOnClickPendingIntent(R.id.widget_task_time, openIntent)
        return row
    }

    private fun buildWeekViews(
        context: Context,
        days: List<WidgetWeekDay>,
        zoneId: ZoneId,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_week)
        views.setOnClickPendingIntent(R.id.widget_add, addTaskIntent(context))
        views.setOnClickPendingIntent(R.id.widget_refresh, refreshIntent(context, REQUEST_REFRESH_WEEK))
        views.removeAllViews(R.id.widget_week_columns)
        val itemIds = intArrayOf(
            R.id.widget_week_item_1,
            R.id.widget_week_item_2,
            R.id.widget_week_item_3,
        )
        days.forEach { day ->
            val column = RemoteViews(context.packageName, R.layout.widget_week_column)
            column.setTextViewText(R.id.widget_week_date, day.dateLabel)
            column.setTextColor(
                R.id.widget_week_date,
                ContextCompat.getColor(
                    context,
                    if (day.isToday) R.color.widget_today else R.color.widget_text,
                ),
            )
            itemIds.forEachIndexed { index, id ->
                val item = day.items.getOrNull(index)
                if (item == null) {
                    column.setTextViewText(id, "")
                    column.setViewVisibility(id, View.GONE)
                } else {
                    column.setTextViewText(
                        id,
                        "${WidgetTaskModel.formatDueTime(item.dueAtMillis, zoneId)} ${item.title}",
                    )
                    column.setViewVisibility(id, View.VISIBLE)
                    column.setOnClickPendingIntent(id, openTaskIntent(context, item.taskId))
                }
            }
            if (day.hiddenCount > 0) {
                column.setTextViewText(
                    R.id.widget_week_more,
                    context.getString(R.string.widget_week_hidden_count, day.hiddenCount),
                )
                column.setViewVisibility(R.id.widget_week_more, View.VISIBLE)
            } else {
                column.setViewVisibility(R.id.widget_week_more, View.GONE)
            }
            views.addView(R.id.widget_week_columns, column)
        }
        return views
    }

    private fun addTaskIntent(context: Context): PendingIntent {
        val intent = Intent(context, WidgetAddTaskActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return PendingIntent.getActivity(
            context,
            REQUEST_ADD_TASK,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun refreshIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, WidgetActionReceiver::class.java)
            .setAction(WidgetActionReceiver.ACTION_REFRESH)
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun completeIntent(context: Context, item: WidgetTaskItem): PendingIntent {
        val intent = Intent(context, WidgetActionReceiver::class.java)
            .setAction(WidgetActionReceiver.ACTION_COMPLETE_TASK)
            .putExtra(EXTRA_TASK_ID, item.taskId)
            .putExtra(WidgetActionReceiver.EXTRA_EXPECTED_DUE_AT_MILLIS, item.dueAtMillis)
        return PendingIntent.getBroadcast(
            context,
            (item.taskId + ":" + item.dueAtMillis).hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun openTaskIntent(context: Context, taskId: String): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = ACTION_OPEN_TASK
            putExtra(EXTRA_TASK_ID, taskId)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            context,
            taskId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
