package com.monolith.app.ui.theme

import android.app.Activity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import kotlinx.coroutines.flow.drop

// Every M3 role is set explicitly in both schemes. Any role left unset falls back to Material's
// baseline purple. `surface` is the card colour in both (grouped rows, dialogs); `background` is
// the ground; `surfaceContainer` is the tab bar; `secondary` is the one accent: graphite when off,
// Pearl when locked in.

private val OffColors = lightColorScheme(
    primary = OffPalette.text,
    onPrimary = OffPalette.background,
    primaryContainer = Color(0xFFE2E4E9),
    onPrimaryContainer = OffPalette.text,
    inversePrimary = OffPalette.background,

    secondary = OffPalette.text,
    onSecondary = OffPalette.card,
    secondaryContainer = Color(0xFFE2E4E9),
    onSecondaryContainer = OffPalette.text,
    tertiary = OffPalette.data,
    onTertiary = OffPalette.card,
    tertiaryContainer = Color(0xFFE2E4E9),
    onTertiaryContainer = OffPalette.text,

    background = OffPalette.background,
    onBackground = OffPalette.text,
    surface = OffPalette.card,
    onSurface = OffPalette.text,
    surfaceTint = OffPalette.card,
    surfaceVariant = Color(0xFFE4E6EA),
    onSurfaceVariant = Color(0xFF707176),
    surfaceDim = Color(0xFFE2E4E9),
    surfaceBright = OffPalette.card,
    surfaceContainerLowest = OffPalette.card,
    surfaceContainerLow = OffPalette.card,
    surfaceContainer = OffPalette.tabBar,
    surfaceContainerHigh = Color(0xFFE9EBEE),
    surfaceContainerHighest = Color(0xFFE2E4E9),

    error = MonolithRed,
    onError = OffPalette.card,
    errorContainer = RedWashLight,
    onErrorContainer = MonolithRed,

    outline = Color(0xFFD5D7DC),
    outlineVariant = Color(0xFFE4E6EA),
    scrim = OffPalette.text,

    // Snackbars read these.
    inverseSurface = OffPalette.text,
    inverseOnSurface = OffPalette.background,
)

private val MidnightColors = darkColorScheme(
    primary = MidnightPalette.text,
    onPrimary = MidnightPalette.ground,
    primaryContainer = Color(0xFF1C2336),
    onPrimaryContainer = MidnightPalette.text,
    inversePrimary = MidnightPalette.ground,

    secondary = MidnightPalette.light,
    onSecondary = MidnightPalette.ground,
    secondaryContainer = Color(0xFF2A2F42),
    onSecondaryContainer = MidnightPalette.light,
    tertiary = MidnightPalette.data,
    onTertiary = MidnightPalette.ground,
    tertiaryContainer = Color(0xFF2A2F42),
    onTertiaryContainer = MidnightPalette.light,

    background = MidnightPalette.ground,
    onBackground = MidnightPalette.text,
    surface = MidnightPalette.card,
    onSurface = MidnightPalette.text,
    surfaceTint = MidnightPalette.card,
    surfaceVariant = Color(0xFF1A2132),
    onSurfaceVariant = Color(0xFFACADBA),
    surfaceDim = MidnightPalette.skyTop,
    surfaceBright = Color(0xFF232B40),
    surfaceContainerLowest = MidnightPalette.card,
    surfaceContainerLow = Color(0xFF141A29),
    surfaceContainer = MidnightPalette.tabBar,
    surfaceContainerHigh = Color(0xFF1C2336),
    surfaceContainerHighest = Color(0xFF232B40),

    error = RedSoft,
    onError = MidnightPalette.ground,
    errorContainer = RedWashDark,
    onErrorContainer = RedSoft,

    outline = Color(0xFF3A4258),
    outlineVariant = Color(0xFF232B40),
    scrim = MidnightPalette.skyTop,

    inverseSurface = MidnightPalette.text,
    inverseOnSurface = MidnightPalette.ground,
)

/**
 * Whether the theme is Midnight. Glass reads this rather than comparing colours, which are
 * mid-crossfade for a moment after every lock change.
 */
val LocalLockedIn = staticCompositionLocalOf { false }

/** The scheme for Monolith's state: Off while it is off, Midnight while it is on. */
fun monolithColorScheme(lockedIn: Boolean): ColorScheme = if (lockedIn) MidnightColors else OffColors

@Composable
fun MonolithTheme(
    lockedIn: Boolean,
    content: @Composable () -> Unit,
) {
    val target = monolithColorScheme(lockedIn)
    val spec = tween<Color>(MonolithMotion.CrossfadeMillis)
    // The roles that paint whole screens fade between palettes; the rest snap, unseen under them.
    val background by animateColorAsState(target.background, spec, label = "background")
    val surface by animateColorAsState(target.surface, spec, label = "surface")
    val onBackground by animateColorAsState(target.onBackground, spec, label = "onBackground")
    val onSurface by animateColorAsState(target.onSurface, spec, label = "onSurface")
    val secondary by animateColorAsState(target.secondary, spec, label = "secondary")
    val tertiary by animateColorAsState(target.tertiary, spec, label = "tertiary")
    val colorScheme = target.copy(
        background = background,
        surface = surface,
        onBackground = onBackground,
        onSurface = onSurface,
        secondary = secondary,
        tertiary = tertiary,
    )
    val view = LocalView.current

    if (!view.isInEditMode) {
        // Applied per palette, and put back when this theme leaves: a nested theme (the
        // onboarding finish, the tap flash) would otherwise leave its bars behind, since the
        // outer theme only re-applies when its own lockedIn changes.
        DisposableEffect(lockedIn) {
            val window = (view.context as Activity).window
            val insets = WindowCompat.getInsetsController(window, view)
            val previousStatus = window.statusBarColor
            val previousNav = window.navigationBarColor
            val previousLightStatus = insets.isAppearanceLightStatusBars
            val previousLightNav = insets.isAppearanceLightNavigationBars
            val (statusBar, navigationBar) = windowBarColors(lockedIn)
            window.statusBarColor = statusBar.toArgb()
            window.navigationBarColor = navigationBar.toArgb()
            insets.isAppearanceLightStatusBars = !lockedIn
            insets.isAppearanceLightNavigationBars = !lockedIn
            onDispose {
                window.statusBarColor = previousStatus
                window.navigationBarColor = previousNav
                insets.isAppearanceLightStatusBars = previousLightStatus
                insets.isAppearanceLightNavigationBars = previousLightNav
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = MonolithTypography,
        shapes = MonolithShapes,
    ) {
        // MaterialTheme does not provide LocalTextStyle, so anything reading it falls back to
        // TextStyle.Default -- i.e. Roboto. That is what a text field's *typed* input uses, while
        // its placeholder picks up bodyLarge from the decoration box. Providing it here keeps the
        // two in the same family.
        CompositionLocalProvider(
            LocalTextStyle provides MonolithTypography.bodyLarge,
            // Screens draw on the scene, not inside a Surface, so nothing else sets the ink: text
            // and icons without their own colour would otherwise be black, unreadable at night.
            LocalContentColor provides colorScheme.onBackground,
            LocalLockedIn provides lockedIn,
            content = content,
        )
    }
}

/** The system bars continue the scene: the status bar is the top of the sky, the navigation bar the ground. */
internal fun windowBarColors(lockedIn: Boolean): Pair<Color, Color> = windowBarColors(if (lockedIn) 1f else 0f)

/** As above, [night] of the way from day to Midnight. */
internal fun windowBarColors(night: Float): Pair<Color, Color> =
    lerp(DayPalette.skyTop, MidnightPalette.skyTop, night) to lerp(DayPalette.ground, MidnightPalette.ground, night)

/**
 * The system bars going dark with the scene while the stone is held, ahead of the lock. The theme
 * has them again once it is on. [iconsTurned] says when their icons go light.
 */
@Composable
fun HoldNightWindowBars(night: () -> Float, iconsTurned: (Float) -> Boolean) {
    val view = LocalView.current
    val lockedIn = LocalLockedIn.current
    LaunchedEffect(lockedIn) {
        if (lockedIn) return@LaunchedEffect
        val window = (view.context as Activity).window
        val insets = WindowCompat.getInsetsController(window, view)
        // The first value is the day the theme has just applied.
        snapshotFlow(night).drop(1).collect { at ->
            val (statusBar, navigationBar) = windowBarColors(at)
            window.statusBarColor = statusBar.toArgb()
            window.navigationBarColor = navigationBar.toArgb()
            insets.isAppearanceLightStatusBars = !iconsTurned(at)
            insets.isAppearanceLightNavigationBars = !iconsTurned(at)
        }
    }
}
