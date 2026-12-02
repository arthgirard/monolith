package com.monolith.app.ui.components.glass

import android.os.Build
import android.view.View
import android.view.WindowManager
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import java.util.function.Consumer

/** How far a dialog or sheet blurs the screen behind it. */
val WindowBlurRadius = 28.dp

/** The dim over the screen behind a blurred dialog: lighter than Material's, the blur does the rest. */
private const val BlurredDim = 0.32f

/**
 * Asks the window this composable lives in (a dialog's or a sheet's) to blur everything behind it,
 * the way glass inside a screen blurs its scene. Returns whether the blur is on: only from
 * Android 12, and only while the system allows it (battery saver and some devices turn it off,
 * and it can change while the window is open). When it is off, glass should take its stronger
 * fallback tint.
 */
@Composable
fun rememberWindowBlurBehind(radius: Dp = WindowBlurRadius): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
    val view = LocalView.current
    val radiusPx = with(LocalDensity.current) { radius.roundToPx() }
    val windowManager = remember(view) { view.context.getSystemService(WindowManager::class.java) }
    var enabled by remember(windowManager) { mutableStateOf(windowManager?.isCrossWindowBlurEnabled == true) }

    DisposableEffect(windowManager) {
        val wm = windowManager ?: return@DisposableEffect onDispose { }
        val listener = Consumer<Boolean> { enabled = it }
        wm.addCrossWindowBlurEnabledListener(view.context.mainExecutor, listener)
        onDispose { wm.removeCrossWindowBlurEnabledListener(listener) }
    }

    DisposableEffect(view, enabled, radiusPx) {
        applyBlurBehind(view, windowManager, if (enabled) radiusPx else 0)
        onDispose { }
    }
    return enabled
}

@RequiresApi(Build.VERSION_CODES.S)
private fun applyBlurBehind(view: View, windowManager: WindowManager?, radiusPx: Int) {
    // A Material dialog hands over its window; a bottom sheet is a bare view added to the window
    // manager, so its layout params are updated in place.
    val window = (view.parent as? DialogWindowProvider)?.window
    if (window != null) {
        if (radiusPx > 0) {
            window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            window.attributes = window.attributes.apply { blurBehindRadius = radiusPx }
            window.setDimAmount(BlurredDim)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
        }
        return
    }
    val root = view.rootView ?: return
    val params = root.layoutParams as? WindowManager.LayoutParams ?: return
    if (radiusPx > 0) {
        params.flags = params.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
        params.blurBehindRadius = radiusPx
    } else {
        params.flags = params.flags and WindowManager.LayoutParams.FLAG_BLUR_BEHIND.inv()
    }
    runCatching { windowManager?.updateViewLayout(root, params) }
}
