package com.monolith.app.ui.components.glass

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.toSize

/**
 * Where this sits in the window, at its full size. Unlike `boundsInWindow`, the part past the
 * screen's edge counts, so what is drawn from it keeps its shape while its page slides away.
 */
fun LayoutCoordinates.rectInWindow(): Rect = Rect(positionInWindow(), size.toSize())
