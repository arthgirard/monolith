package com.monolith.app.widget

/**
 * How big a line of widget text can be and still fit. Launchers report a widget's size loosely
 * and a 2-cell widget is narrow, so a number shrinks rather than being cut off; past its floor it
 * stays at the floor and the caller ellipsizes. Free of Android so it can be tested.
 */
object WidgetTextFit {

    /** The smallest a line shrinks to, as a share of its size. */
    const val FLOOR = 0.7f

    /** [size] if text measuring [widthAtSize] at that size fits in [maxWidth], else smaller, down to the floor. */
    fun sizeFor(widthAtSize: Float, size: Float, maxWidth: Float): Float {
        if (widthAtSize <= maxWidth) return size
        if (widthAtSize <= 0f || maxWidth <= 0f) return size * FLOOR
        return (size * maxWidth / widthAtSize).coerceAtLeast(size * FLOOR)
    }
}
