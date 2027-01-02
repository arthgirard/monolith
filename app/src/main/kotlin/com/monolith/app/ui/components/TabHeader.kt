package com.monolith.app.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.monolith.app.ui.theme.MonolithBrandStyle

/**
 * The top of a tab. Home, Progress and Friends slide side by side, so what stands at their top must
 * stand on one line: the same height, icons and buttons centred in it, and every word, the logo's
 * included, on the same baseline (see [TabTitle]).
 *
 * [endPadding] is less where the row ends in an icon button, whose own room makes up the rest.
 */
@Composable
fun TabHeader(endPadding: Dp = 24.dp, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = endPadding)
            .height(64.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** A tab's name in its [TabHeader], on the baseline of Home's logo. */
@Composable
fun TabTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.onBackground,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.centreOnXHeight(MonolithBrandStyle.fontSize),
    )
}
