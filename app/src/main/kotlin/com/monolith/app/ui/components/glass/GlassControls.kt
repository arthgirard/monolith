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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import androidx.compose.ui.util.lerp
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.alpha
import com.monolith.app.ui.theme.GlassControlShape
import com.monolith.app.ui.theme.MidnightPalette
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

/** The selected item's fill inside a glass control, with a hairline shadow by day that goes as [night] comes. */
private fun Modifier.selectedFill(night: Float, shape: Shape): Modifier {
    val shadow = OffPalette.text.copy(alpha = 0.12f * (1f - night))
    return this
        .then(if (night >= 1f) Modifier else Modifier.shadow(1.dp, shape, ambientColor = shadow, spotColor = shadow))
        .background(glassStyle(night, blur = false).selected, shape)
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

/** The least height of a word on the tab bar. */
private val TabHeight = 40.dp

/**
 * How far words have gone to Midnight's ink at [night]. They turn quickly, halfway: changing as
 * slowly as the glass, both would meet at the same grey and the words would vanish.
 */
internal fun inkNight(night: Float): Float = ((night - 0.4f) / 0.2f).coerceIn(0f, 1f)

/** How strongly a tab that isn't chosen reads. */
private const val RESTING_TAB_ALPHA = 0.55f

/** How near the highlight at [position] is to the tab at [index]: 1 on it, 0 a whole tab away. */
internal fun tabNearness(position: Float, index: Int): Float = (1f - abs(position - index)).coerceIn(0f, 1f)

/**
 * Where the highlight lies at [position], a tab index with a fraction while the pages move: its
 * start and width, between the two tabs it is passing, from their [starts] and [widths].
 */
internal fun highlightSpan(position: Float, starts: List<Int>, widths: List<Int>): Pair<Int, Int> {
    val at = position.coerceIn(0f, starts.lastIndex.toFloat())
    val from = at.toInt()
    val to = (from + 1).coerceAtMost(starts.lastIndex)
    val t = at - from
    return lerp(starts[from], starts[to], t) to lerp(widths[from], widths[to], t)
}

/**
 * A row of words on a floating glass bar, the chosen one on the selected fill. The tab bar.
 * [position] is where the highlight lies, as a tab index with a fraction, so it can follow the
 * pages as they slide. It is only read while measuring and drawing. While the stone is held the
 * bar darkens with the sky (see [LocalHoldNight]).
 */
@Composable
fun <T> GlassTabBar(
    items: List<T>,
    selected: T,
    position: () -> Float,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val holdNight = LocalHoldNight.current.floatValue
    val night = if (isLockedInTheme()) 1f else holdNight
    val ink = lerp(MaterialTheme.colorScheme.onBackground, MidnightPalette.text, inkNight(holdNight))
    GlassSurface(modifier = modifier, shape = GlassControlShape, night = night, elevation = ControlElevation) {
        Layout(
            modifier = Modifier
                .padding(4.dp)
                .selectableGroup(),
            content = {
                Box(Modifier.selectedFill(night, SmallControlShape))
                items.forEachIndexed { index, item ->
                    val isSelected = item == selected
                    val style = MaterialTheme.typography.labelLarge
                    Box(
                        modifier = Modifier
                            .heightIn(min = TabHeight)
                            .clip(SmallControlShape)
                            .selectable(selected = isSelected, role = Role.Tab, onClick = { onSelect(item) })
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        // Keeps the bolder word's room, so the bar holds its width as the choice moves.
                        Text(
                            label(item),
                            style = style.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            modifier = Modifier.alpha(0f).clearAndSetSemantics {},
                        )
                        Text(
                            label(item),
                            style = style.copy(fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium),
                            color = ink,
                            maxLines = 1,
                            modifier = Modifier.graphicsLayer {
                                alpha = RESTING_TAB_ALPHA + (1f - RESTING_TAB_ALPHA) * tabNearness(position(), index)
                            },
                        )
                    }
                }
            },
        ) { measurables, constraints ->
            val gap = 2.dp.roundToPx()
            val room = (constraints.maxWidth - gap * (items.size - 1)).coerceAtLeast(0)
            var left = room
            val tabs = measurables.drop(1).map { tab ->
                tab.measure(Constraints(maxWidth = left)).also { left -= it.width }
            }
            val starts = tabs.runningFold(0) { x, tab -> x + tab.width + gap }.dropLast(1)
            val height = tabs.maxOf { it.height }
            layout(starts.last() + tabs.last().width, height) {
                val (start, width) = highlightSpan(position(), starts, tabs.map { it.width })
                measurables.first().measure(Constraints.fixed(width, height)).placeRelative(start, 0)
                tabs.forEachIndexed { i, tab -> tab.placeRelative(starts[i], (height - tab.height) / 2) }
            }
        }
    }
}
