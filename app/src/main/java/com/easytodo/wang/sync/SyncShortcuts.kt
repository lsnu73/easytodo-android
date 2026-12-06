package com.easytodo.wang.sync

import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.easytodo.wang.R

/** 把最近使用的同步主机发布为桌面长按快捷方式。 */
object SyncShortcuts {
    const val ACTION_CONNECT_SYNC_HOST = "com.easytodo.wang.action.CONNECT_SYNC_HOST"
    const val EXTRA_SYNC_HOST_URL = "com.easytodo.wang.extra.SYNC_HOST_URL"

    fun publish(context: Context, hosts: List<SyncRecentHostInfo>) {
        val candidates = recentSyncHostShortcuts(hosts)
        val shortcuts = candidates.map { host ->
            val intent = Intent(context, SyncShortcutActivity::class.java).apply {
                action = ACTION_CONNECT_SYNC_HOST
                putExtra(EXTRA_SYNC_HOST_URL, host.hostUrl)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val label = "连接主机：${host.name.ifBlank { host.hostUrl }}"
            ShortcutInfoCompat.Builder(context, "sync-host-${host.hostUrl.hashCode()}")
                .setShortLabel(label)
                .setLongLabel(label)
                .setIcon(IconCompat.createWithResource(context, R.mipmap.ic_launcher))
                .setIntent(intent)
                .build()
        }
        runCatching { ShortcutManagerCompat.setDynamicShortcuts(context, shortcuts) }
    }
}