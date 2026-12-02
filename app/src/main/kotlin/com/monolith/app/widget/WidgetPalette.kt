package com.monolith.app.widget

/**
 * The widget's colours, picked by state like the app's theme: light when Monolith is off,
 * Midnight with Pearl while it is on. RemoteViews can't read MaterialTheme, so these mirror
 * ui/theme/Color.kt as ARGB ints and the provider applies them to every view on each update.
 */
data class WidgetPalette(
    val background: Int,
    val text: Int,
    val muted: Int,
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

/**
 * [lockedIn] picks the palette, like the app's theme: a bypass or an unlock keeps Midnight.
 * [enforcing] only dims the mark while something is let through.
 */
fun widgetPalette(lockedIn: Boolean, enforcing: Boolean = lockedIn): WidgetPalette = if (lockedIn) {
    val muted = withAlpha(CREAM, MUTED_ALPHA)
    WidgetPalette(background = MIDNIGHT, text = CREAM, muted = muted, bar = DATA_MIDNIGHT, accent = if (enforcing) PEARL else muted)
} else {
    WidgetPalette(background = PAPER, text = INK, muted = withAlpha(INK, MUTED_ALPHA), bar = DATA_OFF, accent = INK)
}
