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
 * thresholds can be tested without a launcher.
 *
 * The upright shapes stand on the widget's bottom edge: the ground is as tall as what's drawn on
 * it (the figures, the glass, the app rows), and the sky takes whatever height is left. So the
 * layouts never need the reported height to place anything; these numbers only decide which
 * shape, and how many rows, a size can hold. They are the layouts' own measures
 * (widget_stone.xml, widget_week.xml): change one, change both.
 */
object WidgetShapes {

    /** The least sky each upright shape needs: logo, air, slab. Stone 8 + 16 + 8 + 48, week 10 + 16 + 10 + 56. */
    const val STONE_MIN_SKY_DP = 80
    const val WEEK_MIN_SKY_DP = 92

    /** The ground with no app rows: the stone's figures, or the glass's lower part. */
    const val STONE_GROUND_DP = 60
    const val WEEK_GROUND_DP = 46

    /** What the apps band adds besides its rows: the stone's rule, the week's label. */
    const val STONE_APPS_EXTRA_DP = 12
    const val WEEK_APPS_EXTRA_DP = 26

    const val APP_ROW_DP = 22
    const val MAX_APP_ROWS = 6

    /** A single row reads as a cut-off list, so the band waits until two fit. */
    const val MIN_APP_ROWS = 2

    /** Below this height neither upright shape fits (stone 80 + 60, week 92 + 46): the stone lies down. */
    const val WIDE_BELOW_HEIGHT_DP = 140

    /** Below this width the week's bars have no room; the sideways stone drops its label. */
    const val NARROW_BELOW_WIDTH_DP = 200

    /** The sideways stone stacks the logo over its number from this height up. */
    const val WIDE_LOGO_MIN_HEIGHT_DP = 70

    /** For the moment between placing a widget and the launcher reporting its size: a 4x2. */
    const val DEFAULT_WIDTH_DP = 250
    const val DEFAULT_HEIGHT_DP = 148

    fun minSkyDp(shape: WidgetShape): Int = when (shape) {
        WidgetShape.STONE -> STONE_MIN_SKY_DP
        WidgetShape.WEEK -> WEEK_MIN_SKY_DP
        WidgetShape.STONE_WIDE -> 0
    }

    /** The ground's height under an upright [shape] drawing [appRows] rows. */
    fun groundDp(shape: WidgetShape, appRows: Int): Int {
        val rows = if (appRows > 0) appRows * APP_ROW_DP else 0
        return when (shape) {
            WidgetShape.STONE -> STONE_GROUND_DP + (if (appRows > 0) STONE_APPS_EXTRA_DP else 0) + rows
            WidgetShape.WEEK -> WEEK_GROUND_DP + (if (appRows > 0) WEEK_APPS_EXTRA_DP else 0) + rows
            WidgetShape.STONE_WIDE -> 0
        }
    }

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
            width < NARROW_BELOW_WIDTH_DP -> WidgetLayout(WidgetShape.STONE, appRowsFor(WidgetShape.STONE, height), showLabel = true)
            else -> WidgetLayout(WidgetShape.WEEK, appRowsFor(WidgetShape.WEEK, height), showLabel = true)
        }
    }

    private fun appRowsFor(shape: WidgetShape, height: Int): Int {
        val extra = if (shape == WidgetShape.STONE) STONE_APPS_EXTRA_DP else WEEK_APPS_EXTRA_DP
        val room = height - minSkyDp(shape) - groundDp(shape, 0) - extra
        val fits = room.coerceAtLeast(0) / APP_ROW_DP
        return if (fits < MIN_APP_ROWS) 0 else fits.coerceAtMost(MAX_APP_ROWS)
    }
}
