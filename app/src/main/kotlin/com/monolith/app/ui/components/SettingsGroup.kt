package com.monolith.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.monolith.app.ui.theme.DisabledAlpha

/**
 * A list of rows: settings, destinations, group actions. Plain, on the page itself, with
 * hairlines between rows and the screen's own margin as the only inset. No card: the calm pass
 * lets type and space carry the grouping, so a box around every list is one shape too many.
 */
@Composable
fun SettingsGroup(content: @Composable ColumnScope.() -> Unit) {
    Column(modifier = Modifier.fillMaxWidth(), content = content)
}

/**
 * A row in [SettingsGroup]. [value] is the setting's current state where it has one, shown
 * before the chevron.
 *
 * A disabled row keeps its place rather than disappearing: a list that changes shape depending
 * on whether Monolith is running hides the setting from the people still learning it exists,
 * and reads as a bug rather than as the lock it is. The banner above the group says why.
 */
@Composable
fun SettingsRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    value: String? = null,
    /** While Monolith is on and this row is the tag's to change: a lock instead of the arrow. */
    locked: Boolean = false,
    /** A line under the label, for a destination whose name needs a word of context. */
    supporting: String? = null,
    /** Shown before the arrow, for a value that is seen rather than read, like a colour. */
    trailing: @Composable (() -> Unit)? = null,
) {
    val contentAlpha = if (enabled) 1f else DisabledAlpha
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha),
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(IconGap))
        // The label takes the room and wraps; the value stays on one line. Long labels
        // ("Rechercher des mises à jour") otherwise squeezed the value into a vertical stack.
        Column(Modifier.weight(1f)) {
            Text(
                label,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha),
            )
            if (supporting != null) {
                Text(
                    supporting,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha),
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        if (value != null) {
            Text(
                value,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha),
                maxLines = 1,
            )
            Spacer(Modifier.width(8.dp))
        }
        if (trailing != null) {
            trailing()
            Spacer(Modifier.width(8.dp))
        }
        Icon(
            if (locked) MonolithIcons.Lock else MonolithIcons.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha),
            modifier = Modifier.size(if (locked) 16.dp else 20.dp),
        )
    }
}

/**
 * A [SettingsRow] whose whole surface toggles a switch; the switch itself only displays.
 * [supporting] is a line under the label for a toggle whose name can't say everything it does.
 * [icon] puts it in the icon column, for a toggle that sits among [SettingsRow]s.
 * [supportingMinLines] keeps the row's height when [supporting] changes with the setting.
 */
@Composable
fun SettingsToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    supporting: String? = null,
    icon: ImageVector? = null,
    supportingMinLines: Int = 1,
) {
    val contentAlpha = if (enabled) 1f else DisabledAlpha
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha),
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(IconGap))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                label,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha),
            )
            if (supporting != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    supporting,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha),
                    minLines = supportingMinLines,
                )
            }
        }
        Spacer(Modifier.width(16.dp))
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

/** The icon column: a 20dp icon and the gap after it, on the 4dp grid. */
private val IconGap = 16.dp
private val IconColumn = 20.dp + IconGap

/**
 * A hairline between rows, inset past the icon column ([startInset], 36dp by default) so the
 * rows read as one list. Rows without an icon pass 0.
 */
@Composable
fun SettingsDivider(startInset: Dp = IconColumn) {
    HorizontalDivider(
        thickness = 1.dp,
        color = MaterialTheme.colorScheme.onBackground.copy(alpha = HairlineAlpha),
        modifier = Modifier.padding(start = startInset),
    )
}

/** Hairlines everywhere: rows, the stat block's top rule. */
const val HairlineAlpha = 0.10f

/** A small label over each group of rows. */
@Composable
fun GroupLabel(text: String, first: Boolean = false) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = if (first) 12.dp else 20.dp, bottom = 4.dp),
    )
}
