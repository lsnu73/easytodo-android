package com.easytodo.wang.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.easytodo.wang.data.AnimationMode

val PaperMotionEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

fun paperMotionDuration(mode: AnimationMode): Int = when (mode) {
    AnimationMode.OFF -> 0
    AnimationMode.FAST -> 150
    AnimationMode.FULL -> 300
}

internal fun paperWidth(narrow: Boolean, width: Dp): Dp =
    if (narrow) width * 0.94f else minOf(width * 0.92f, 620.dp)

internal fun paperHeight(narrow: Boolean, height: Dp): Dp =
    if (narrow) height * 0.78f else minOf(height * 0.84f, 640.dp)

internal fun paperBaseScale(narrow: Boolean, width: Dp, height: Dp): Float =
    if (narrow) 1f else minOf(
        1f,
        minOf((height - 190.dp) / 521.dp, (width - 320.dp) / 620.dp),
    ).coerceAtLeast(0.1f)
