package com.monolith.app.ui.components.stone

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import com.monolith.app.ui.theme.rememberAnimationsEnabled

/**
 * How far the light has reached: [climb] is the share of the spiral lit from the ground up,
 * [core] the core's brightness before breathing. Both 0..1.
 */
data class StoneLightFrame(val climb: Float, val core: Float) {
    companion object {
        val Dark = StoneLightFrame(0f, 0f)
        val Lit = StoneLightFrame(1f, 1f)
    }
}

/** The lock-in moment's timings. Kept beside the timeline that uses them, not in MonolithMotion. */
object StoneTiming {
    /** Light climbing the grooves from the ground to the inner tip. */
    const val ClimbMillis = 2500

    /** The core coming on once the light reaches it. */
    const val CoreMillis = 400

    /** One breath of the core while locked in. */
    const val BreathMillis = 5000

    /** Unlock: the core goes out, the light drains back into the ground. */
    const val DrainMillis = 900

    /** How long the core takes to go out at the start of a drain. */
    const val CoreOutMillis = 200
}

// Symmetric, so the light is halfway up at half time: it neither leaps nor crawls at the start.
private val ClimbEasing = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)

/**
 * The light at [elapsedMillis] into a lock-in ([lighting] true: climb, then core) or an unlock
 * ([lighting] false: core out first, then the light drains). Pure, so the timeline is testable.
 */
fun stoneLightAt(
    elapsedMillis: Long,
    lighting: Boolean,
    climbMillis: Int = StoneTiming.ClimbMillis,
    coreMillis: Int = StoneTiming.CoreMillis,
): StoneLightFrame {
    val t = elapsedMillis.coerceAtLeast(0L).toFloat()
    return if (lighting) {
        val climb = ClimbEasing.transform((t / climbMillis).coerceIn(0f, 1f))
        val core = ((t - climbMillis) / coreMillis).coerceIn(0f, 1f)
        StoneLightFrame(climb, core)
    } else {
        val core = 1f - (t / StoneTiming.CoreOutMillis).coerceIn(0f, 1f)
        val climb = 1f - ClimbEasing.transform((t / StoneTiming.DrainMillis).coerceIn(0f, 1f))
        StoneLightFrame(climb, core)
    }
}

/**
 * The stone's light, following [lit]. The first composition shows the current state as it is;
 * after that, turning on runs the climb and turning off runs the drain. With animations off
 * (system-wide or [animate] false) it snaps.
 */
@Composable
fun rememberStoneLight(
    lit: Boolean,
    animate: Boolean = true,
    climbMillis: Int = StoneTiming.ClimbMillis,
    coreMillis: Int = StoneTiming.CoreMillis,
): State<StoneLightFrame> {
    val animationsEnabled = rememberAnimationsEnabled()
    val frame = remember { mutableStateOf(if (lit) StoneLightFrame.Lit else StoneLightFrame.Dark) }
    var shown by remember { mutableStateOf(lit) }

    LaunchedEffect(lit) {
        if (lit == shown) return@LaunchedEffect
        shown = lit
        val end = if (lit) StoneLightFrame.Lit else StoneLightFrame.Dark
        if (!animate || !animationsEnabled) {
            frame.value = end
            return@LaunchedEffect
        }
        val total = if (lit) climbMillis + coreMillis else StoneTiming.DrainMillis
        val start = withFrameMillis { it }
        while (true) {
            val elapsed = withFrameMillis { it } - start
            frame.value = stoneLightAt(elapsed, lit, climbMillis, coreMillis)
            if (elapsed >= total) break
        }
        frame.value = end
    }
    return frame
}
