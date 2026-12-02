package com.monolith.app.ui.home

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/** How many ticks the light gives on its way up; the top itself is the lock. */
const val HoldTickSteps = 12

/** How many of the climb's [steps] ticks a light at [climb] has passed. The last step is the lock. */
fun holdTicksPassed(climb: Float, steps: Int = HoldTickSteps): Int =
    (climb.coerceIn(0f, 1f) * steps).toInt().coerceAtMost(steps - 1)

/** Tick [index] (1-based) of [steps]: faint at the bottom, firmer near the top. */
fun holdTickScale(index: Int, steps: Int = HoldTickSteps): Float =
    0.15f + 0.6f * (index - 1).coerceAtLeast(0) / (steps - 2).coerceAtLeast(1)

/**
 * What the hold feels like: a light touch on press, ticks that firm up as the light climbs, a
 * deep thud and a click when it locks, a double buzz when the lock could not come on. Uses the
 * richer haptic primitives where the phone has them, and the plain predefined effects otherwise.
 */
class HoldHaptics(context: Context) {
    private val vibrator: Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Vibrator::class.java)
        }

    // Callers pass Composition.PRIMITIVE_* only; lint can't follow a vararg's constants.
    @SuppressLint("WrongConstant")
    @RequiresApi(Build.VERSION_CODES.S)
    private fun supports(vararg primitives: Int): Boolean = vibrator?.areAllPrimitivesSupported(*primitives) == true


    fun press() = tick(0.3f)

    fun tick(scale: Float) {
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && supports(VibrationEffect.Composition.PRIMITIVE_LOW_TICK) -> play(
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, scale.coerceIn(0f, 1f))
                    .compose(),
            )
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> play(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
            else -> play(VibrationEffect.createOneShot(8L, (40 + 160 * scale).toInt().coerceIn(1, 255)))
        }
    }

    fun lock() {
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                supports(VibrationEffect.Composition.PRIMITIVE_THUD, VibrationEffect.Composition.PRIMITIVE_CLICK) -> play(
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 1f)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.9f, 70)
                    .compose(),
            )
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> play(VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK))
            else -> play(VibrationEffect.createWaveform(longArrayOf(0, 40, 60, 20), intArrayOf(0, 255, 0, 180), -1))
        }
    }

    fun fail() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            play(VibrationEffect.createPredefined(VibrationEffect.EFFECT_DOUBLE_CLICK))
        } else {
            play(VibrationEffect.createWaveform(longArrayOf(0, 20, 80, 20), -1))
        }
    }

    private fun play(effect: VibrationEffect) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        // As touch feedback, so the phone's own haptics setting turns it off.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            v.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH))
        } else {
            v.vibrate(effect)
        }
    }
}

@Composable
fun rememberHoldHaptics(): HoldHaptics {
    val context = LocalContext.current
    return remember(context) { HoldHaptics(context.applicationContext) }
}
