package com.monolith.app.ui.home

import android.os.SystemClock
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import com.monolith.app.ui.components.stone.StoneLightFrame
import com.monolith.app.ui.components.stone.StoneTiming
import com.monolith.app.ui.components.stone.holdClimbFrom
import com.monolith.app.ui.components.stone.holdDrainAt
import com.monolith.app.ui.components.stone.holdDrainDuration
import com.monolith.app.ui.components.stone.holdDurationFrom
import com.monolith.app.ui.theme.rememberAnimationsEnabled
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Where a hold on the stone stands. Times are uptime milliseconds. */
sealed interface HoldState {
    data object Idle : HoldState

    /** The finger is down; the light climbs from [fromClimb] (0 unless pressed during a drain). */
    data class Holding(val startedAt: Long, val fromClimb: Float = 0f) : HoldState

    /** Let go before the top: the light runs back down from [fromClimb]. */
    data class Draining(val fromClimb: Float, val startedAt: Long) : HoldState

    /** The light reached the top; the lock is being turned on and the core comes up. */
    data class Locking(val startedAt: Long) : HoldState
}

sealed interface HoldEvent {
    data class Press(val at: Long) : HoldEvent
    data class Release(val at: Long) : HoldEvent
    data class Tick(val at: Long) : HoldEvent
    data class Activated(val success: Boolean, val at: Long) : HoldEvent
}

/**
 * The next state after [event], and whether the lock must be turned on now. That second value is
 * true exactly once per hold: the moment the light reaches the top, whether a frame or the
 * release noticed it first.
 */
fun holdReduce(state: HoldState, event: HoldEvent): Pair<HoldState, Boolean> = when (state) {
    HoldState.Idle -> when (event) {
        is HoldEvent.Press -> HoldState.Holding(event.at) to false
        else -> state to false
    }
    is HoldState.Holding -> when (event) {
        is HoldEvent.Tick, is HoldEvent.Release -> {
            val at = if (event is HoldEvent.Tick) event.at else (event as HoldEvent.Release).at
            val held = at - state.startedAt
            when {
                held >= holdDurationFrom(state.fromClimb) -> HoldState.Locking(at) to true
                event is HoldEvent.Release -> HoldState.Draining(holdClimbFrom(state.fromClimb, held).climb, at) to false
                else -> state to false
            }
        }
        else -> state to false
    }
    is HoldState.Draining -> when (event) {
        is HoldEvent.Tick ->
            if (event.at - state.startedAt >= holdDrainDuration(state.fromClimb)) HoldState.Idle to false else state to false
        is HoldEvent.Press ->
            HoldState.Holding(event.at, holdDrainAt(state.fromClimb, event.at - state.startedAt).climb) to false
        else -> state to false
    }
    is HoldState.Locking -> when (event) {
        is HoldEvent.Activated ->
            if (event.success) HoldState.Idle to false else HoldState.Draining(1f, event.at) to false
        else -> state to false
    }
}

/** How long a touch waits before it counts as a press, so a swipe that starts on the stone passes unfelt. */
private const val PRESS_DELAY_MILLIS = 80L

/** From here a hold is clearly a hold, and a thumb drifting sideways no longer swipes to the next tab. */
internal const val HOLD_STEADY_MILLIS = 300L

/** Whether [state] at [now] is a hold far enough along to keep the pages still. */
fun holdSteady(state: HoldState, now: Long): Boolean = when (state) {
    is HoldState.Holding -> now - state.startedAt >= HOLD_STEADY_MILLIS
    is HoldState.Locking -> true
    else -> false
}

/** The light to draw for [state] at [now]. Idle has none of its own: the caller shows the lock state. */
fun holdFrame(state: HoldState, now: Long): StoneLightFrame = when (state) {
    HoldState.Idle -> StoneLightFrame.Dark
    is HoldState.Holding -> holdClimbFrom(state.fromClimb, now - state.startedAt)
    is HoldState.Draining -> holdDrainAt(state.fromClimb, now - state.startedAt)
    is HoldState.Locking ->
        StoneLightFrame(1f, ((now - state.startedAt).toFloat() / StoneTiming.CoreMillis).coerceIn(0f, 1f))
}

/**
 * Press and hold to lock in. While a hold runs, [onFrame] gets the light to draw each frame, and
 * null once it is over (the caller goes back to the lock state's own light). Reaching the top
 * calls [onActivate], which reports whether the lock came on; if not, the light drains.
 *
 * [onSteady] hears when a hold is far enough along that nothing else should take the touch, and
 * when that ends.
 *
 * TalkBack users get [onClickLabel] as a plain action instead of the hold. With animations off
 * the hold still takes its full time, but the light shows dark, then lit on lock.
 */
@Composable
fun Modifier.holdToLock(
    enabled: Boolean,
    onFrame: (StoneLightFrame?) -> Unit,
    onActivate: (onResult: (Boolean) -> Unit) -> Unit,
    onClickLabel: String,
    onSteady: (Boolean) -> Unit = {},
): Modifier {
    val haptics = rememberHoldHaptics()
    val animations = rememberAnimationsEnabled()
    val frameSink by rememberUpdatedState(onFrame)
    val activate by rememberUpdatedState(onActivate)
    val steadySink by rememberUpdatedState(onSteady)
    var state by remember { mutableStateOf<HoldState>(HoldState.Idle) }
    var steady by remember { mutableStateOf(false) }
    LaunchedEffect(steady) { steadySink(steady) }
    DisposableEffect(Unit) { onDispose { steadySink(false) } }
    // The last climb tick felt, so each one plays once on the way up.
    var ticksFelt by remember { mutableIntStateOf(0) }

    fun publish(now: Long) {
        val s = state
        frameSink(
            when {
                s == HoldState.Idle -> null
                animations -> holdFrame(s, now)
                s is HoldState.Locking -> StoneLightFrame.Lit
                else -> StoneLightFrame.Dark
            },
        )
    }

    fun dispatch(event: HoldEvent) {
        val (next, turnOn) = holdReduce(state, event)
        state = next
        val now = SystemClock.uptimeMillis()
        publish(now)
        steady = holdSteady(next, now)
        if (next is HoldState.Holding) {
            val ticks = holdTicksPassed(holdFrame(next, now).climb)
            if (event is HoldEvent.Press) {
                ticksFelt = ticks
                haptics.press()
            } else if (ticks > ticksFelt) {
                ticksFelt = ticks
                haptics.tick(holdTickScale(ticks))
            }
        }
        if (event is HoldEvent.Activated && !event.success) haptics.fail()
        if (turnOn) {
            haptics.lock()
            activate { ok -> dispatch(HoldEvent.Activated(ok, SystemClock.uptimeMillis())) }
        }
    }

    // Stopped only by recomposition, never by itself: a press can land between the tick that ends
    // one hold and the recomposition that would notice, and a loop already gone would not come back.
    val running = state != HoldState.Idle
    LaunchedEffect(running) {
        while (running) {
            withFrameMillis { }
            dispatch(HoldEvent.Tick(SystemClock.uptimeMillis()))
        }
    }

    // A hold cut short by the screen changing state (a tag tap mid-hold) just ends.
    LaunchedEffect(enabled) {
        if (!enabled && state != HoldState.Idle && state !is HoldState.Locking) {
            state = HoldState.Idle
            steady = false
            frameSink(null)
        }
    }

    if (!enabled) return this
    return this
        .pointerInput(Unit) {
            detectTapGestures(
                onPress = {
                    val downAt = SystemClock.uptimeMillis()
                    coroutineScope {
                        val press = launch {
                            delay(PRESS_DELAY_MILLIS)
                            dispatch(HoldEvent.Press(downAt))
                        }
                        val lifted = tryAwaitRelease()
                        // A quick tap still answers; a swipe that took the touch away does not.
                        if (press.isActive) {
                            press.cancel()
                            if (lifted) dispatch(HoldEvent.Press(downAt))
                        }
                    }
                    dispatch(HoldEvent.Release(SystemClock.uptimeMillis()))
                },
            )
        }
        .semantics {
            onClick(label = onClickLabel) {
                activate { }
                true
            }
        }
}
