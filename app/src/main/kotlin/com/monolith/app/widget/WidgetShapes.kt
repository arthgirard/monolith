package com.monolith.app.widget

/** The widget's two looks: the stone alone (upright or on its side) and the week under glass. */
enum class WidgetShape { STONE, STONE_WIDE, WEEK }

/**
 * What one placed widget draws: its [shape], how many app rows fit under it, whether the
 * sideways stone has room for the label beside its number, and for the logo above it.
 */
data class WidgetLayout(val shape: WidgetShape, val appRows: Int, val showLabel: Boolean, val showLogo: Boolean = true)

/**
 * Picks the widget's look from the size the launcher reports. Kept free of Android so the
 * thresholds can be tested without a launcher. The dp values are the layouts' own geometry
 * (widget_stone.xml, widget_week.xml): change one, change both.
 */
object WidgetShapes {

    /** The stone's horizon, from the widget's top. */
    const val STONE_HORIZON_DP = 84

    /** The week's horizon, from the widget's top. */
    const val WEEK_HORIZON_DP = 96

    /** Where the first app row starts under each shape. */
    const val STONE_APPS_TOP_DP = 148
    const val WEEK_APPS_TOP_DP = 156

    const val APP_ROW_DP = 22
    const val BOTTOM_PAD_DP = 12
    const val MAX_APP_ROWS = 6

    /** A single row reads as a cut-off list, so the band waits until two fit. */
    const val MIN_APP_ROWS = 2

    /**
     * Below this height the upright shapes would be cut off at the bottom: the stone's caption
     * ends about 133dp down and the week's glass at 128dp. Their stone goes on its side instead.
     */
    const val WIDE_BELOW_HEIGHT_DP = 136

    /** Below this width the week's bars have no room; the sideways stone drops its label. */
    const val NARROW_BELOW_WIDTH_DP = 200

    /** The sideways stone stacks the logo over its number from this height up (16 + 2 + 26dp, with air). */
    const val WIDE_LOGO_MIN_HEIGHT_DP = 70

    /** For the moment between placing a widget and the launcher reporting its size: a 4x2. */
    const val DEFAULT_WIDTH_DP = 250
    const val DEFAULT_HEIGHT_DP = 148

    fun forSize(widthDp: Int, heightDp: Int): WidgetLayout {
        val width = widthDp.takeIf { it > 0 } ?: DEFAULT_WIDTH_DP
        val height = heightDp.takeIf { it > 0 } ?: DEFAULT_HEIGHT_DP
        return when {
            height < WIDE_BELOW_HEIGHT_DP -> {
                val roomy = width >= NARROW_BELOW_WIDTH_DP
                WidgetLayout(
                    WidgetShape.STONE_WIDE,
                    appRows = 0,
                    showLabel = roomy,
                    showLogo = roomy && height >= WIDE_LOGO_MIN_HEIGHT_DP,
                )
            }
            width < NARROW_BELOW_WIDTH_DP ->
                WidgetLayout(WidgetShape.STONE, appRowsFor(height, STONE_APPS_TOP_DP), showLabel = true)
            else ->
                WidgetLayout(WidgetShape.WEEK, appRowsFor(height, WEEK_APPS_TOP_DP), showLabel = true)
        }
    }

    private fun appRowsFor(height: Int, top: Int): Int {
        val fits = (height - top - BOTTOM_PAD_DP).coerceAtLeast(0) / APP_ROW_DP
        return if (fits < MIN_APP_ROWS) 0 else fits.coerceAtMost(MAX_APP_ROWS)
    }
}
