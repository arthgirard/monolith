package com.monolith.app.ui.components.stone

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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

    /** The sky turning to night or back once the lock changes. */
    const val SkyMillis = 600

    /** One breath of the core while locked in. */
    const val BreathMillis = 5000

    /** Unlock: the core goes out, the light drains back into the ground. */
    const val DrainMillis = 900

    /** How long the core takes to go out at the start of a drain. */
    const val CoreOutMillis = 200

    /**
     * Holding the stone to lock in: the light climbs faster than a tag-tap lock-in, since the
     * finger has to stay down the whole time.
     */
    const val HoldClimbMillis = 1200

    /** The shortest drain after a hold is let go, so a brief touch still reads as light leaving. */
    const val HoldDrainMinMillis = 150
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

/** The light [heldMillis] into a hold from dark: the climb only, the core waits for the lock. */
fun holdLightAt(heldMillis: Long): StoneLightFrame = holdClimbFrom(0f, heldMillis)

/**
 * A hold that started with the light already at [fromClimb] (a press during a drain): the rest
 * of the climb, in the share of [StoneTiming.HoldClimbMillis] that is left.
 */
internal fun holdClimbFrom(fromClimb: Float, heldMillis: Long): StoneLightFrame {
    val duration = holdDurationFrom(fromClimb)
    if (duration <= 0L) return StoneLightFrame(1f, 0f)
    val t = (heldMillis.coerceAtLeast(0L).toFloat() / duration).coerceIn(0f, 1f)
    return StoneLightFrame(fromClimb + (1f - fromClimb) * ClimbEasing.transform(t), 0f)
}

/** How long a hold starting at [fromClimb] must last to reach the top. */
internal fun holdDurationFrom(fromClimb: Float): Long =
    (StoneTiming.HoldClimbMillis * (1f - fromClimb.coerceIn(0f, 1f))).toLong()

/** The light [elapsedMillis] after a hold let go at [fromClimb]: back down to dark. */
fun holdDrainAt(fromClimb: Float, elapsedMillis: Long): StoneLightFrame {
    val duration = holdDrainDuration(fromClimb)
    val t = (elapsedMillis.coerceAtLeast(0L).toFloat() / duration).coerceIn(0f, 1f)
    return StoneLightFrame(fromClimb * (1f - ClimbEasing.transform(t)), 0f)
}

/** A drain's length, in proportion to how far the light had climbed. */
internal fun holdDrainDuration(fromClimb: Float): Long =
    maxOf(StoneTiming.HoldDrainMinMillis.toLong(), (StoneTiming.DrainMillis * fromClimb.coerceIn(0f, 1f)).toLong())

/**
 * The stone's light, following [lit]. The first composition shows the current state as it is;
 * after that, turning on runs the climb and turning off runs the drain. With animations off
 * (system-wide or [animate] false) it snaps. [snapNext] snaps the next change too: after a hold
 * the light has already climbed, and must not climb again when the lock arrives.
 */
@Composable
fun rememberStoneLight(
    lit: Boolean,
    animate: Boolean = true,
    climbMillis: Int = StoneTiming.ClimbMillis,
    coreMillis: Int = StoneTiming.CoreMillis,
    snapNext: Boolean = false,
): State<StoneLightFrame> {
    val animationsEnabled = rememberAnimationsEnabled()
    val frame = remember { mutableStateOf(if (lit) StoneLightFrame.Lit else StoneLightFrame.Dark) }
    var shown by remember { mutableStateOf(lit) }
    // Read when the change lands, not when it was composed: the caller may only learn it should
    // snap (a hold already showed the climb) in the same frame the lock state flips.
    val snap by rememberUpdatedState(snapNext)

    LaunchedEffect(lit) {
        if (lit == shown) return@LaunchedEffect
        shown = lit
        val end = if (lit) StoneLightFrame.Lit else StoneLightFrame.Dark
        if (!animate || !animationsEnabled || snap) {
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
