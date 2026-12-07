package com.monolith.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import kotlin.math.roundToInt

/**
 * The nested squares: two rings and the core, every band and gap the same width. Drawn as filled
 * squares rather than stroked ones, so the corners stay square at any size (a stroked vector
 * loaded through Compose bevels its corners, its miter limit defaulting to 1).
 *
 * In units of [size] / 46: ring 0..6, gap 6..10, ring 10..16, gap 16..20, core 20..26, mirrored.
 */
@Composable
fun MonolithMark(color: Color, size: Dp, modifier: Modifier = Modifier, coreColor: Color = color) {
    Canvas(modifier.size(size)) {
        val u = this.size.width / 46f
        fun square(inset: Float) = Rect(Offset(inset * u, inset * u), Offset((46f - inset) * u, (46f - inset) * u))
        val rings = Path().apply {
            fillType = PathFillType.EvenOdd
            addRect(square(0f))
            addRect(square(6f))
            addRect(square(10f))
            addRect(square(16f))
        }
        drawPath(rings, color)
        drawRect(coreColor, topLeft = Offset(20f * u, 20f * u), size = Size(6f * u, 6f * u))
    }
}

/** The mark's side as a share of the wordmark's font size: about Geist's cap height, so it holds its own beside the word. */
private const val MARK_EM = 0.86f

/** The space between the mark and the word, as a share of the font size: close, so the two read as one. */
private const val GAP_EM = 0.32f

/** Geist's lowercase x-height as a share of its font size. */
private const val X_HEIGHT_EM = 0.547f

/**
 * The mark beside the "monolith" wordmark. The wordmark is all lower case, so the mark is centred
 * on the letters' x-height, not on the line box (which would lift it toward the ascenders): its
 * foot sits a little under the baseline by as much as its head clears the x-height.
 *
 * Mark and word share their own row: children aligned by a line sit at the top of a row and
 * ignore its vertical alignment, so the pair is wrapped as one. That row is then nudged so the
 * x-height's centre, and so the mark's, falls on the row's own centre: centred in the header, the
 * mark lines up with the icon buttons beside it, and only the ascenders rise above. Turn
 * [centreOnXHeight] off where the lockup stands alone in a column, with nothing to line up with.
 */
@Composable
fun MonolithLockup(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    centreOnXHeight: Boolean = true,
) {
    val density = LocalDensity.current
    val fontPx = with(density) { style.fontSize.toPx() }
    val markPx = fontPx * MARK_EM
    val dropPx = fontPx * (MARK_EM - X_HEIGHT_EM) / 2f
    Row(
        modifier.layout { measurable, constraints ->
            val placeable = measurable.measure(constraints)
            val baseline = placeable[FirstBaseline]
            val lift = if (!centreOnXHeight || baseline == AlignmentLine.Unspecified) {
                0
            } else {
                (baseline - fontPx * X_HEIGHT_EM / 2f - placeable.height / 2f).roundToInt()
            }
            layout(placeable.width, placeable.height) { placeable.place(0, -lift) }
        },
    ) {
        MonolithMark(
            color = color,
            size = with(density) { markPx.toDp() },
            modifier = Modifier.alignBy { (it.measuredHeight - dropPx).toInt() },
        )
        Spacer(Modifier.width(with(density) { (fontPx * GAP_EM).toDp() }))
        Text(text = text, style = style, color = color, modifier = Modifier.alignBy(FirstBaseline))
    }
}
