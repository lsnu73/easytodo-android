package com.easytodo.wang.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.easytodo.wang.MainActivity
import com.easytodo.wang.R
import com.easytodo.wang.data.AppNotification
import com.easytodo.wang.data.NotificationKind
import com.easytodo.wang.data.TodoTask
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

internal const val ACTION_OPEN_TASK = "com.easytodo.wang.action.OPEN_TASK"
internal const val ACTION_OPEN_NOTIFICATIONS = "com.easytodo.wang.action.OPEN_NOTIFICATIONS"
internal const val ACTION_COMPLETE_TASK = "com.easytodo.wang.action.COMPLETE_TASK"
internal const val ACTION_SNOOZE_TASK = "com.easytodo.wang.action.SNOOZE_TASK"
internal const val EXTRA_NOTIFICATION_ID = "com.easytodo.wang.extra.NOTIFICATION_ID"
internal const val EXTRA_SYSTEM_NOTIFICATION_ID = "com.easytodo.wang.extra.SYSTEM_NOTIFICATION_ID"
internal const val EXTRA_SNOOZE_MINUTES = "com.easytodo.wang.extra.SNOOZE_MINUTES"
internal const val EXTRA_EXPECTED_DUE_AT_MILLIS = "com.easytodo.wang.extra.EXPECTED_DUE_AT_MILLIS"
internal const val EXTRA_EXPECTED_REMINDER_AT_MILLIS = "com.easytodo.wang.extra.EXPECTED_REMINDER_AT_MILLIS"

internal class SystemNotificationPresenter(private val context: Context) {
    private val notificationManager = NotificationManagerCompat.from(context)

    fun post(notification: AppNotification, instant: Boolean, task: TodoTask? = null): Boolean {
        if (!canPost()) return false
        val channelId = if (instant && isChannelAllowed(CHANNEL_IMMEDIATE)) {
            CHANNEL_IMMEDIATE
        } else {
            CHANNEL_SILENT
        }
        if (!isChannelAllowed(channelId)) return false

        val systemNotificationId = systemNotificationId(notification)
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(notification.title)
            .setContentText(notification.message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(notification.message))
            .setColor(colorFor(notification.kind))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setOnlyAlertOnce(false)
            .setContentIntent(contentIntent(notification))

        if (instant) {
            builder.setPriority(NotificationCompat.PRIORITY_HIGH)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        }

        if (notification.taskId != null && task != null) {
            builder.addAction(
                R.drawable.ic_notification,
                "完成任务",
                actionIntent(notification, ACTION_COMPLETE_TASK, task),
            )
            if (notification.kind == NotificationKind.REMINDER) {
                builder.addAction(
                    R.drawable.ic_notification,
                    "推迟15分钟",
                    actionIntent(notification, ACTION_SNOOZE_TASK, task),
                )
            }
        }

        if (notification.kind == NotificationKind.REMINDER && task != null) {
            val views = RemoteViews(context.packageName, R.layout.notification_reminder)
            views.setTextViewText(R.id.reminder_task, notification.title)
            views.setTextViewText(R.id.reminder_time, formatReminderTime(notification.occurredAtMillis))
            views.setOnClickPendingIntent(
                R.id.reminder_complete,
                actionIntent(notification, ACTION_COMPLETE_TASK, task),
            )
            views.setOnClickPendingIntent(
                R.id.reminder_snooze,
                actionIntent(notification, ACTION_SNOOZE_TASK, task),
            )
            builder.setCustomContentView(views)
                .setCustomBigContentView(views)
                .setCustomHeadsUpContentView(views)
        }

        return try {
            notificationManager.notify(systemNotificationId, builder.build())
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun cancel(systemNotificationId: Int) {
        notificationManager.cancel(systemNotificationId)
    }

    fun cancel(notification: AppNotification) {
        cancel(systemNotificationId(notification))
    }

    fun cancelAll() {
        notificationManager.cancelAll()
    }

    private fun isChannelAllowed(channelId: String): Boolean =
        context.getSystemService(NotificationManager::class.java)
            .getNotificationChannel(channelId)
            ?.importance != NotificationManager.IMPORTANCE_NONE

    private fun canPost(): Boolean {
        if (!notificationManager.areNotificationsEnabled()) return false
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    }

    private fun contentIntent(notification: AppNotification): PendingIntent {
        val intent = if (notification.taskId != null) {
            Intent(context, MainActivity::class.java).apply {
                action = ACTION_OPEN_TASK
                putExtra(EXTRA_TASK_ID, notification.taskId)
                putExtra(EXTRA_NOTIFICATION_ID, notification.id)
            }
        } else {
            Intent(context, MainActivity::class.java).apply {
                action = ACTION_OPEN_NOTIFICATIONS
                putExtra(EXTRA_NOTIFICATION_ID, notification.id)
            }
        }.apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            context,
            systemNotificationId(notification),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun actionIntent(
        notification: AppNotification,
        action: String,
        task: TodoTask,
    ): PendingIntent {
        val intent = Intent(context, NotificationActionReceiver::class.java).apply {
            this.action = action
            putExtra(EXTRA_TASK_ID, notification.taskId)
            putExtra(EXTRA_NOTIFICATION_ID, notification.id)
            putExtra(EXTRA_SYSTEM_NOTIFICATION_ID, systemNotificationId(notification))
            putExtra(EXTRA_SNOOZE_MINUTES, 15)
            putExtra(EXTRA_EXPECTED_DUE_AT_MILLIS, task.dueAtMillis ?: Long.MIN_VALUE)
            putExtra(EXTRA_EXPECTED_REMINDER_AT_MILLIS, task.nextReminderAtMillis() ?: Long.MIN_VALUE)
        }
        return PendingIntent.getBroadcast(
            context,
            systemNotificationId(notification) xor action.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun systemNotificationId(notification: AppNotification): Int =
        (notification.sourceKey ?: notification.id).hashCode()

    private fun formatReminderTime(millis: Long): String =
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("HH:mm"))

    private fun colorFor(kind: NotificationKind): Int = when (kind) {
        NotificationKind.TODO_DUE -> 0xFF2B5A4C.toInt()
        NotificationKind.OVERDUE -> 0xFFB07522.toInt()
        NotificationKind.REMINDER -> 0xFF2B5A4C.toInt()
        NotificationKind.SOFTWARE_ERROR -> 0xFFA32B2B.toInt()
        NotificationKind.AI_CONFIGURATION -> 0xFF65558C.toInt()
        NotificationKind.REMINDER_SCAN -> 0xFF4D4740.toInt()
        NotificationKind.MILESTONE -> 0xFF2F4FA2.toInt()
        NotificationKind.SYNC_OFFLINE -> 0xFFA32B2B.toInt()
    }

    companion object {
        internal const val CHANNEL_IMMEDIATE = "notifications_immediate"
        private const val CHANNEL_SILENT = "notifications_silent"

        fun ensureChannels(context: Context) {
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_IMMEDIATE,
                    "通知",
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    description = "任务提醒与通知横幅"
                    enableVibration(true)
                },
            )
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_SILENT,
                    "静默通知",
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    description = "仅保留在通知栏，不显示横幅"
                    enableVibration(false)
                    setSound(null, null)
                },
            )
        }
    }
}
