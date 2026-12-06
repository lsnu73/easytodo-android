package com.easytodo.wang.sync

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.easytodo.wang.EasyTodoApplication
import com.easytodo.wang.MainActivity
import com.easytodo.wang.R
import com.easytodo.wang.data.NotificationAction
import com.easytodo.wang.data.NotificationActionKind
import com.easytodo.wang.data.NotificationKind
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** 保持局域网同步的 SSE 长连接存活；前台通知展示连接状态并提供取消/重试/设置入口。 */
internal class SyncService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val app: EasyTodoApplication get() = application as EasyTodoApplication

    @Volatile private var notificationDismissed = false
    @Volatile private var latestRuntime = SyncRuntimeState()
    @Volatile private var retryStoppedNotified = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        postForeground()
        checkNotificationAvailability()
        scope.launch {
            runCatching { app.syncController.initialize() }
            app.syncController.runtime.collect { runtime ->
                latestRuntime = runtime
                if (runtime.retryStopped) {
                    if (!retryStoppedNotified) {
                        retryStoppedNotified = true
                        publishOfflineNotice()
                    }
                } else {
                    retryStoppedNotified = false
                }
                refreshNotification()
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_NOTIFICATION_DISMISSED -> {
                notificationDismissed = true
                publishNotificationNotice()
            }
            ACTION_CANCEL_CONNECTION -> scope.launch { app.syncController.disconnect() }
            ACTION_RETRY_CONNECTION -> scope.launch { app.syncController.connect() }
            ACTION_CONNECT_RECENT_HOST -> {
                val host = intent?.getStringExtra(EXTRA_SYNC_HOST_URL).orEmpty()
                if (host.isNotBlank()) {
                    scope.launch {
                        runCatching { app.syncController.initialize() }
                        app.syncController.connectToRecentHost(host)
                    }
                }
            }
            else -> {
                if (notificationDismissed) checkNotificationAvailability() else postForeground()
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun postForeground() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    /** 系统通知未关闭时刷新连接状态；被用户移除或禁用后不再强推，改为应用内提醒。 */
    private fun refreshNotification() {
        if (notificationDismissed) return
        checkNotificationAvailability()
        if (!notificationsAvailable()) return
        runCatching { NotificationManagerCompat.from(this).notify(NOTIFICATION_ID, buildNotification()) }
    }

    private fun buildNotification(): Notification {
        val runtime = latestRuntime
        val text = when {
            runtime.retryStopped -> "已达到重试上限，已停止自动连接"
            runtime.connection == SyncConnectionState.ONLINE -> "已连接主机"
            runtime.connection == SyncConnectionState.PAIRING -> "正在配对…"
            runtime.message.isNotBlank() -> runtime.message
            else -> "正在尝试连接主机…"
        }
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_easytodo)
            .setLargeIcon(Icon.createWithResource(this, R.mipmap.ic_launcher))
            .setContentTitle("待办同步")
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setSilent(true)
            .setShowWhen(false)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setContentIntent(openAppIntent())
            .setDeleteIntent(dismissIntent())
        if (runtime.retryStopped) {
            builder.addAction(R.drawable.ic_notification, "重新尝试", retryIntent())
        } else {
            builder.addAction(R.drawable.ic_notification, "取消连接", cancelIntent())
        }
        builder.addAction(R.drawable.ic_notification, "同步设置", settingsIntent())
        return builder.build()
    }

    private fun notificationsAvailable(): Boolean {
        if (!NotificationManagerCompat.from(this).areNotificationsEnabled()) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = getSystemService(NotificationManager::class.java).getNotificationChannel(CHANNEL_ID)
            if (channel != null && channel.importance == NotificationManager.IMPORTANCE_NONE) return false
        }
        return true
    }

    private fun checkNotificationAvailability() {
        if (!notificationsAvailable()) publishNotificationNotice()
    }

    /** 通知被关闭或前台通知被移除时，在应用内通知中心留下一则提醒。 */
    private fun publishNotificationNotice() {
        scope.launch {
            val repository = app.notificationRepository
            val record = runCatching {
                repository.publish(
                    kind = NotificationKind.SOFTWARE_ERROR,
                    title = "需要开启通知",
                    message = "同步需要常驻通知。请允许 EasyTodo 通知并开启“同步前台”渠道，否则后台同步可能中断。",
                    sourceKey = "sync:notification-required:${LocalDate.now()}",
                )
            }.getOrNull() ?: return@launch
            // 应用内提示即可，避免系统通知再次被关闭时反复投递。
            runCatching { repository.markSystemNotificationSuppressed(record.id) }
        }
    }

    /** SSE 停止自动重连后，在应用内通知中心告知离线并提供同步设置入口。 */
    private fun publishOfflineNotice() {
        scope.launch {
            val repository = app.notificationRepository
            val record = runCatching {
                repository.publish(
                    kind = NotificationKind.SYNC_OFFLINE,
                    title = "同步已离线",
                    message = "局域网同步已停止自动重连，当前处于离线状态。请检查主机和网络后重新连接。",
                    sourceKey = "sync:offline:${LocalDate.now()}",
                    action = NotificationAction("前往待办同步设置", NotificationActionKind.OPEN_SYNC_SETTINGS),
                )
            }.getOrNull() ?: return@launch
            runCatching { repository.markSystemNotificationSuppressed(record.id) }
        }
    }

    private fun openAppIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            this,
            OPEN_APP_REQUEST,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun settingsIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            action = MainActivity.ACTION_OPEN_SYNC_SETTINGS
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            this,
            SETTINGS_REQUEST,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun cancelIntent(): PendingIntent = serviceActionIntent(ACTION_CANCEL_CONNECTION, CANCEL_REQUEST)

    private fun retryIntent(): PendingIntent = serviceActionIntent(ACTION_RETRY_CONNECTION, RETRY_REQUEST)

    private fun serviceActionIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, SyncService::class.java).setAction(action)
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun dismissIntent(): PendingIntent = serviceActionIntent(ACTION_NOTIFICATION_DISMISSED, DISMISS_REQUEST)

    private fun ensureChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "同步前台", NotificationManager.IMPORTANCE_MIN).apply {
                description = "系统要求的前台服务常驻通知；静默显示，不发出提示音"
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            },
        )
        manager.deleteNotificationChannel(LEGACY_CHANNEL_ID)
    }

    companion object {
        private const val CHANNEL_ID = "sync_foreground_v2"
        private const val LEGACY_CHANNEL_ID = "sync_foreground"
        private const val NOTIFICATION_ID = 58080
        private const val OPEN_APP_REQUEST = 58081
        private const val CANCEL_REQUEST = 58082
        private const val RETRY_REQUEST = 58083
        private const val SETTINGS_REQUEST = 58084
        private const val DISMISS_REQUEST = 58085
        internal const val ACTION_NOTIFICATION_DISMISSED = "com.easytodo.wang.sync.NOTIFICATION_DISMISSED"
        internal const val ACTION_CANCEL_CONNECTION = "com.easytodo.wang.sync.CANCEL_CONNECTION"
        internal const val ACTION_RETRY_CONNECTION = "com.easytodo.wang.sync.RETRY_CONNECTION"
        internal const val ACTION_CONNECT_RECENT_HOST = "com.easytodo.wang.sync.CONNECT_RECENT_HOST"
        internal const val EXTRA_SYNC_HOST_URL = "com.easytodo.wang.extra.SYNC_HOST_URL"

        fun start(context: Context) {
            runCatching {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, SyncService::class.java),
                )
            }
        }

        fun connectRecentHost(context: Context, hostUrl: String) {
            runCatching {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, SyncService::class.java).apply {
                        action = ACTION_CONNECT_RECENT_HOST
                        putExtra(EXTRA_SYNC_HOST_URL, hostUrl)
                    },
                )
            }
        }

        fun stop(context: Context) {
            runCatching { context.stopService(Intent(context, SyncService::class.java)) }
        }
    }
}