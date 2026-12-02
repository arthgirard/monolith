package com.monolith.app.widget

import android.content.res.Configuration

/**
 * The widget's colours: light by day, Midnight with Pearl at night, following the system theme.
 * RemoteViews can't read MaterialTheme, so these mirror ui/theme/Color.kt as ARGB ints and the
 * provider applies them to every view on each update.
 *
 * [background] and [border] are the panel the widget sits on: a surface of its own on the
 * wallpaper, so it takes the glass panel's shape with a firm tint and a hairline (a widget can't
 * blur). res/drawable/widget_background.xml and its drawable-night twin draw the same values.
 */
data class WidgetPalette(
    val background: Int,
    val border: Int,
    val text: Int,
    val muted: Int,
    val bar: Int,
    val accent: Int,
)

private const val INK = 0xFF1B1D23.toInt()
private const val WHITE = 0xFFFFFFFF.toInt()
private const val MIDNIGHT_PANEL = 0xFF181E30.toInt()
private const val CREAM = 0xFFF3EFE6.toInt()
private const val PEARL = 0xFFD8D7EE.toInt()

/** The data colour (cobalt), as on the Progress chart. */
private const val DATA_OFF = 0xFF4058C8.toInt()
private const val DATA_MIDNIGHT = 0xFF8FA2F0.toInt()

/** Secondary text: the text colour at 55%. */
private const val MUTED_ALPHA = 0x8C

/** The panel's tint: 78% white by day, 82% Midnight at night. Its hairline: 65% white, 14% Pearl. */
private const val DAY_PANEL_ALPHA = 0xC7
private const val NIGHT_PANEL_ALPHA = 0xD1
private const val DAY_BORDER_ALPHA = 0xA6
private const val NIGHT_BORDER_ALPHA = 0x24

private fun withAlpha(color: Int, alpha: Int): Int = (color and 0x00FFFFFF) or (alpha shl 24)

/**
 * [night] picks the palette and follows the system's dark theme, not Monolith's state: the widget
 * lives on the user's home screen, among their other widgets, and shouldn't flip colours every time
 * blocking starts or stops. Only the mark says whether Monolith is holding: full strength while
 * [enforcing], muted otherwise.
 */
fun widgetPalette(night: Boolean, enforcing: Boolean = false): WidgetPalette = if (night) {
    val muted = withAlpha(CREAM, MUTED_ALPHA)
    WidgetPalette(
        background = withAlpha(MIDNIGHT_PANEL, NIGHT_PANEL_ALPHA),
        border = withAlpha(PEARL, NIGHT_BORDER_ALPHA),
        text = CREAM,
        muted = muted,
        bar = DATA_MIDNIGHT,
        accent = if (enforcing) PEARL else muted,
    )
} else {
    val muted = withAlpha(INK, MUTED_ALPHA)
    WidgetPalette(
        background = withAlpha(WHITE, DAY_PANEL_ALPHA),
        border = withAlpha(WHITE, DAY_BORDER_ALPHA),
        text = INK,
        muted = muted,
        bar = DATA_OFF,
        accent = if (enforcing) INK else muted,
    )
}

/** Whether a configuration's [uiMode] is the system's dark theme. */
fun isNightMode(uiMode: Int): Boolean =
    (uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
