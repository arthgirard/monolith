package com.monolith.app.ui.components.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.monolith.app.ui.theme.GlassControlShape
import com.monolith.app.ui.theme.OffPalette
import com.monolith.app.ui.theme.SmallControlShape
import com.monolith.app.ui.theme.mono

/** Room a tab screen leaves at the bottom for the floating tab bar and its margin. */
val TabBarReservedHeight = 72.dp

private val SegmentShape = RoundedCornerShape(8.dp)

/** How far a disabled glass button's label fades. */
fun glassButtonContentAlpha(enabled: Boolean): Float = if (enabled) 1f else 0.4f

/** The soft fill under the chosen segment of a plain picker: ink at this alpha. */
fun plainSelectedAlpha(lockedIn: Boolean): Float = if (lockedIn) 0.10f else 0.07f

/** The selected item's fill inside a glass control, with a hairline shadow when off. */
@Composable
private fun Modifier.selectedFill(selected: Boolean, shape: Shape): Modifier {
    if (!selected) return this
    val lockedIn = isLockedInTheme()
    val style = glassStyle(lockedIn, blur = false)
    return this
        .then(if (lockedIn) Modifier else Modifier.shadow(1.dp, shape, ambientColor = OffPalette.text.copy(alpha = 0.12f), spotColor = OffPalette.text.copy(alpha = 0.12f)))
        .background(style.selected, shape)
}

/**
 * A choice of view (a period, a window) as equal segments, plain on the scene; the chosen one
 * sits on a soft fill of ink.
 */
@Composable
fun <T> SegmentedPicker(
    items: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val fill = MaterialTheme.colorScheme.onBackground.copy(alpha = plainSelectedAlpha(isLockedInTheme()))
    Row(
        modifier = modifier
            .fillMaxWidth()
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        items.forEach { item ->
            val isSelected = item == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 40.dp)
                    .clip(SegmentShape)
                    .then(if (isSelected) Modifier.background(fill, SegmentShape) else Modifier)
                    .selectable(selected = isSelected, role = Role.Tab, onClick = { onSelect(item) }),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label(item),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = if (isSelected) 1f else 0.55f),
                    maxLines = 1,
                )
            }
        }
    }
}

/** A plain icon on the scene, in the full ink of the logo or title it sits beside: the gear, the back arrow. 48dp to hit. */
@Composable
fun PlainIconButton(icon: ImageVector, contentDescription: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClickLabel = contentDescription, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(24.dp))
    }
}

/** An outlined button with a word on it, like the group switcher. */
@Composable
fun OutlinedWordButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingIcon: ImageVector? = null,
    mono: Boolean = false,
) {
    val ink = MaterialTheme.colorScheme.onBackground
    Row(
        modifier = modifier
            .clip(SmallControlShape)
            .border(1.dp, ink.copy(alpha = 0.2f), SmallControlShape)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 36.dp)
            .padding(start = 16.dp, end = if (trailingIcon != null) 8.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val style = MaterialTheme.typography.labelLarge
        Text(
            text,
            style = if (mono) style.mono() else style,
            color = ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 160.dp),
        )
        if (trailingIcon != null) {
            Spacer(Modifier.width(2.dp))
            Icon(trailingIcon, contentDescription = null, tint = ink, modifier = Modifier.size(20.dp))
        }
    }
}

/**
 * A screen's one main action, on glass: Continue, Submit, Go to home screen. Everything else on a
 * screen is plain, so this is the one thing that floats.
 */
@Composable
fun GlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
) {
    val ink = MaterialTheme.colorScheme.onBackground.copy(alpha = glassButtonContentAlpha(enabled))
    GlassSurface(modifier = modifier, shape = GlassControlShape, elevation = ControlElevation) {
        // The whole button takes the tap; the label wraps and sits centred, so the button is as
        // wide as its words unless the caller stretches it.
        Box(
            Modifier
                .matchParentSize()
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .semantics { contentDescription = text },
        )
        Row(
            modifier = Modifier
                .align(Alignment.Center)
                // Read once, from the tap target above.
                .clearAndSetSemantics { }
                .heightIn(min = 52.dp)
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leadingIcon != null) {
                Icon(leadingIcon, contentDescription = null, tint = ink, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                color = ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** A glass button for adding: a schedule, a person. */
@Composable
fun GlassFab(icon: ImageVector, contentDescription: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    GlassSurface(modifier = modifier.size(56.dp), shape = GlassControlShape, elevation = ControlElevation) {
        Box(
            Modifier
                .size(56.dp)
                .clickable(onClickLabel = contentDescription, role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = contentDescription, tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(24.dp))
        }
    }
}

/**
 * A row of words on a floating glass bar, the chosen one on the selected fill. The tab bar.
 */
@Composable
fun <T> GlassTabBar(
    items: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassSurface(modifier = modifier, shape = GlassControlShape, elevation = ControlElevation) {
        Row(
            modifier = Modifier
                .padding(4.dp)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            items.forEach { item ->
                val isSelected = item == selected
                Box(
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .clip(SmallControlShape)
                        .selectedFill(isSelected, SmallControlShape)
                        .selectable(selected = isSelected, role = Role.Tab, onClick = { onSelect(item) })
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label(item),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = if (isSelected) 1f else 0.55f),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
