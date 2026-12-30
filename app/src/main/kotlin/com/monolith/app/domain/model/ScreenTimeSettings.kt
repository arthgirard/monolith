package com.monolith.app.domain.model

import kotlin.math.roundToInt

/** The screen time alert: whether it comes, and the day's limit it comes just ahead of. */
data class ScreenTimeSettings(
    val enabled: Boolean = true,
    val limitMinutes: Int = DEFAULT_LIMIT_MINUTES,
) {
    companion object {
        const val DEFAULT_LIMIT_MINUTES = 180
        const val MIN_LIMIT_MINUTES = 60
        const val MAX_LIMIT_MINUTES = 480
        const val STEP_MINUTES = 30

        /** The limit nearest [hours]: a half hour, from one to eight. */
        fun snap(hours: Float): Int =
            ((hours * 60f / STEP_MINUTES).roundToInt() * STEP_MINUTES).coerceIn(MIN_LIMIT_MINUTES, MAX_LIMIT_MINUTES)
    }
}
