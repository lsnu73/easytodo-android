package com.easytodo.wang.data

import kotlinx.serialization.Serializable

enum class AnimationMode {
    OFF,
    FAST,
    FULL,
}

@Serializable
data class AppSettings(
    val instantNotifications: Boolean = true,
    val hideFromRecents: Boolean = true,
    val animationMode: AnimationMode = AnimationMode.FULL,
    val aiPrivacyConfirmed: Boolean = false,
)
