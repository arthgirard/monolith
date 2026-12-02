package com.monolith.app.widget

import android.content.res.Configuration

/**
 * The widget's colours: light by day, Midnight with Pearl at night, following the system theme.
 * RemoteViews can't read MaterialTheme, so these mirror ui/theme/Color.kt as ARGB ints and the
 * provider applies them to every view on each update.
 *
 * [background] is the opaque panel; res/drawable/widget_background.xml and its drawable-night
 * twin draw the same colour. [muted] is for text, where alpha fades. [mutedSolid] is the same ink
 * already laid on the panel, for icons: an image tint with alpha mixes with the white mask rather
 * than fading it, so a translucent tint comes out near white.
 */
data class WidgetPalette(
    val background: Int,
    val text: Int,
    val muted: Int,
    val mutedSolid: Int,
    val bar: Int,
    val accent: Int,
)

private const val INK = 0xFF1B1D23.toInt()
private const val PAPER = 0xFFEFF0F3.toInt()
private const val MIDNIGHT = 0xFF0F1422.toInt()
private const val CREAM = 0xFFF3EFE6.toInt()
private const val PEARL = 0xFFD8D7EE.toInt()

/** The data colour (cobalt), as on the Progress chart. */
private const val DATA_OFF = 0xFF4058C8.toInt()
private const val DATA_MIDNIGHT = 0xFF8FA2F0.toInt()

/** Secondary text: the text colour at 55%. */
private const val MUTED_ALPHA = 0x8C

private fun withAlpha(color: Int, alpha: Int): Int = (color and 0x00FFFFFF) or (alpha shl 24)

/** [color] at [alpha]/255 laid over the opaque [under], as one opaque colour. */
private fun over(color: Int, alpha: Int, under: Int): Int {
    fun channel(shift: Int): Int {
        val top = (color shr shift) and 0xFF
        val bottom = (under shr shift) and 0xFF
        return Math.round(top * alpha / 255f + bottom * (255 - alpha) / 255f)
    }
    return (0xFF shl 24) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
}

/**
 * [night] picks the palette and follows the system's dark theme, not Monolith's state: the widget
 * lives on the user's home screen, among their other widgets, and shouldn't flip colours every time
 * blocking starts or stops. Only the mark says whether Monolith is holding: full strength while
 * [enforcing], muted otherwise.
 */
fun widgetPalette(night: Boolean, enforcing: Boolean = false): WidgetPalette = if (night) {
    val mutedSolid = over(CREAM, MUTED_ALPHA, MIDNIGHT)
    WidgetPalette(
        background = MIDNIGHT,
        text = CREAM,
        muted = withAlpha(CREAM, MUTED_ALPHA),
        mutedSolid = mutedSolid,
        bar = DATA_MIDNIGHT,
        accent = if (enforcing) PEARL else mutedSolid,
    )
} else {
    val mutedSolid = over(INK, MUTED_ALPHA, PAPER)
    WidgetPalette(
        background = PAPER,
        text = INK,
        muted = withAlpha(INK, MUTED_ALPHA),
        mutedSolid = mutedSolid,
        bar = DATA_OFF,
        accent = if (enforcing) INK else mutedSolid,
    )
}

/** Whether a configuration's [uiMode] is the system's dark theme. */
fun isNightMode(uiMode: Int): Boolean =
    (uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
