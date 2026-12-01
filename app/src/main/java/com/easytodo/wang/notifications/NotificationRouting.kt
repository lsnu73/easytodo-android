package com.easytodo.wang.notifications

import com.easytodo.wang.data.NotificationKind

internal fun usesSystemPopup(kind: NotificationKind): Boolean = kind == NotificationKind.REMINDER
