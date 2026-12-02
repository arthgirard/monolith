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

/** Secondary text: the text colour at 55%. */
private const val MUTED_ALPHA = 0x8C

private fun withAlpha(color: Int, alpha: Int): Int = (color and 0x00FFFFFF) or (alpha shl 24)

fun widgetPalette(enforcing: Boolean): WidgetPalette = if (enforcing) {
    WidgetPalette(background = MIDNIGHT, text = CREAM, muted = withAlpha(CREAM, MUTED_ALPHA), bar = PEARL, accent = PEARL)
} else {
    WidgetPalette(background = PAPER, text = INK, muted = withAlpha(INK, MUTED_ALPHA), bar = INK, accent = INK)
}
