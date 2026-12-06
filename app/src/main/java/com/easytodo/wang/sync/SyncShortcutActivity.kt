package com.easytodo.wang.sync

import android.app.Activity
import android.os.Bundle

/** 桌面长按快捷方式的透明跳板：只触发连接并结束，不打开主界面。 */
class SyncShortcutActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val host = intent.getStringExtra(SyncShortcuts.EXTRA_SYNC_HOST_URL)
        if (!host.isNullOrBlank()) SyncService.connectRecentHost(this, host)
        finish()
    }
}