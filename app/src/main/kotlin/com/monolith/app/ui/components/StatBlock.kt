package com.monolith.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.monolith.app.R
import com.monolith.app.ui.theme.mono
import com.monolith.app.util.formatDuration
import androidx.compose.ui.res.pluralStringResource

/** One fact: what it is, and how much. */
data class Stat(val label: String, val value: String)

/**
 * Secondary numbers, set as type rather than pills: a small muted label over a mono value, side
 * by side under a hairline. The value is the thing to read, so it is the larger of the two.
 * [onClick] makes the whole block a way through (a chevron says so).
 */
@Composable
fun StatBlock(
    stats: List<Stat>,
    modifier: Modifier = Modifier,
    spread: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        HorizontalDivider(
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = HairlineAlpha),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
                .padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (spread) Arrangement.SpaceBetween else Arrangement.spacedBy(32.dp),
        ) {
            stats.forEach { stat ->
                Column {
                    Text(
                        stat.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        stat.value,
                        style = MaterialTheme.typography.titleLarge.mono().copy(fontWeight = FontWeight.Normal),
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }
            if (onClick != null) {
                Spacer(Modifier.weight(1f))
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

private const val DAY_MILLIS = 24 * 60 * 60 * 1000L

/** A streak as people say it: days once it has lasted one, hours and minutes before that. */
@Composable
fun streakValue(streakMillis: Long): String {
    val days = (streakMillis / DAY_MILLIS).toInt()
    return if (days >= 1) {
        pluralStringResource(R.plurals.streak_days, days, days)
    } else {
        formatDuration(streakMillis)
    }
}
