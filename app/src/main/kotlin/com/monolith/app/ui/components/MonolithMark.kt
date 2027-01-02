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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import kotlin.math.roundToInt

/** Cut's width as a share of its height. */
private const val CUT_ASPECT = 34f / 46f

/**
 * The outline of Cut, Monolith's mark, [height] tall: a solid slab with two grooves cut up from
 * the ground, so it is a standing stone and an m at once. On a 34 x 46 grid the legs are 8 wide,
 * the grooves 5, and the cuts stop 16 below the top.
 */
internal fun cutOutline(height: Float): List<Offset> {
    val u = height / 46f
    return listOf(
        Offset(0f, 0f), Offset(34f, 0f),
        Offset(34f, 46f), Offset(26f, 46f), Offset(26f, 16f), Offset(21f, 16f),
        Offset(21f, 46f), Offset(13f, 46f), Offset(13f, 16f), Offset(8f, 16f),
        Offset(8f, 46f), Offset(0f, 46f),
    ).map { it * u }
}

/** Monolith's mark in one colour, [height] tall. See [cutOutline]. */
@Composable
fun MonolithMark(color: Color, height: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(width = height * CUT_ASPECT, height = height)) {
        val outline = Path().apply {
            cutOutline(size.height).forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
            close()
        }
        drawPath(outline, color)
    }
}

/** The mark's height as a share of the wordmark's font size: Geist's ascenders, so it stands as tall as the l and the h. */
private const val MARK_EM = 0.71f

/** The space between the mark and the word, as a share of the font size: close, so the two read as one. */
private const val GAP_EM = 0.3f

/** Geist's lowercase x-height as a share of its font size. */
private const val X_HEIGHT_EM = 0.547f

/**
 * Nudges words so that the centre of a lowercase letter of [fontSize] on their baseline falls on
 * their own centre. Words of any size given the same [fontSize] share a baseline in a centred row.
 */
internal fun Modifier.centreOnXHeight(fontSize: TextUnit): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val baseline = placeable[FirstBaseline]
    val lift = if (baseline == AlignmentLine.Unspecified) {
        0
    } else {
        (baseline - fontSize.toPx() * X_HEIGHT_EM / 2f - placeable.height / 2f).roundToInt()
    }
    layout(placeable.width, placeable.height) { placeable.place(0, -lift) }
}

/**
 * The mark beside the "monolith" wordmark, standing on the word's baseline like a letter, as tall
 * as its ascenders.
 *
 * Mark and word share their own row: children aligned by a line sit at the top of a row and
 * ignore its vertical alignment, so the pair is wrapped as one. That row is then nudged so the
 * x-height's centre falls on the row's own centre: centred in the header, the lowercase letters
 * line up with the icon buttons beside them, and only the mark and the ascenders rise above. Turn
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
    Row(
        if (centreOnXHeight) modifier.centreOnXHeight(style.fontSize) else modifier,
    ) {
        MonolithMark(
            color = color,
            height = with(density) { markPx.toDp() },
            // Its foot is its baseline.
            modifier = Modifier.alignBy { it.measuredHeight },
        )
        Spacer(Modifier.width(with(density) { (fontPx * GAP_EM).toDp() }))
        Text(text = text, style = style, color = color, modifier = Modifier.alignBy(FirstBaseline))
    }
}
