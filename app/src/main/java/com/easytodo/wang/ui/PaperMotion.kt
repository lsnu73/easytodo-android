package com.easytodo.wang.ui

import androidx.compose.animation.core.CubicBezierEasing
import com.easytodo.wang.data.AnimationMode

val PaperMotionEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

fun paperMotionDuration(mode: AnimationMode): Int = when (mode) {
    AnimationMode.OFF -> 0
    AnimationMode.FAST -> 150
    AnimationMode.FULL -> 300
}
