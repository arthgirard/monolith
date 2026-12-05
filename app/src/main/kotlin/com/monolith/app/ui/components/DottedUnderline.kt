package com.monolith.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp

/**
 * The quiet choice beside a bright one: muted text marked as an action by a faint dotted
 * underline instead of a colour, as Home's bypass line is.
 */
@Composable
fun QuietLink(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val muted = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f)
    val dots = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.45f)
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = muted,
        onTextLayout = { layout = it },
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp)
            .drawBehind { layout?.let { dottedUnderline(it, 0, text.length, dots) } },
    )
}

/** Round dots under [start, end) of the text, line by line, so a wrapped action stays marked. */
fun DrawScope.dottedUnderline(layout: TextLayoutResult, start: Int, end: Int, color: Color) {
    if (start >= end) return
    val effect = PathEffect.dashPathEffect(floatArrayOf(0.01f, 3.dp.toPx()))
    val drop = 3.dp.toPx()
    // Lines share one height, so each baseline sits as far below its top as the first one does.
    val baselineInLine = layout.firstBaseline - layout.getLineTop(0)
    for (line in layout.getLineForOffset(start)..layout.getLineForOffset(end - 1)) {
        val lineEnd = layout.getLineEnd(line, visibleEnd = true)
        val from = maxOf(start, layout.getLineStart(line))
        val to = minOf(end, lineEnd)
        if (from >= to) continue
        val x1 = layout.getHorizontalPosition(from, usePrimaryDirection = true)
        val x2 = if (to == lineEnd) layout.getLineRight(line) else layout.getHorizontalPosition(to, usePrimaryDirection = true)
        val y = layout.getLineTop(line) + baselineInLine + drop
        drawLine(
            color,
            Offset(minOf(x1, x2), y),
            Offset(maxOf(x1, x2), y),
            strokeWidth = 1.dp.toPx(),
            cap = StrokeCap.Round,
            pathEffect = effect,
        )
    }
}

