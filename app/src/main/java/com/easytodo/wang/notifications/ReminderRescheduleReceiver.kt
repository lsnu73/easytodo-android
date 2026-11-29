package com.easytodo.wang.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

internal class ReminderRescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            -> {
                ReminderWorker.enqueuePeriodic(context)
                ReminderWorker.enqueueNow(context)
            }
        }
    }
}
