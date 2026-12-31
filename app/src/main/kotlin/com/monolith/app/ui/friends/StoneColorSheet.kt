package com.monolith.app.ui.friends

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.monolith.app.R
import com.monolith.app.domain.model.StoneColor
import com.monolith.app.ui.components.glass.GlassBottomSheet
import com.monolith.app.ui.theme.MidnightPalette

/** The light in a stone of this colour: its grooves, its core and the glow at its foot. */
val StoneColor.light: Color
    get() = when (this) {
        StoneColor.PEARL -> MidnightPalette.light
        StoneColor.SKY -> Color(0xFF8FC4F8)
        StoneColor.COBALT -> Color(0xFF5F86F7)
        StoneColor.VIOLET -> Color(0xFFB595F5)
        StoneColor.ORCHID -> Color(0xFFE283EE)
        StoneColor.PINK -> Color(0xFFF79AB8)
        StoneColor.CORAL -> Color(0xFFF59A78)
        StoneColor.AMBER -> Color(0xFFF4C66E)
        StoneColor.LIME -> Color(0xFFCBE07F)
        StoneColor.MINT -> Color(0xFF8FE0C0)
    }

@get:StringRes
private val StoneColor.label: Int
    get() = when (this) {
        StoneColor.PEARL -> R.string.stone_color_pearl
        StoneColor.SKY -> R.string.stone_color_sky
        StoneColor.COBALT -> R.string.stone_color_cobalt
        StoneColor.VIOLET -> R.string.stone_color_violet
        StoneColor.ORCHID -> R.string.stone_color_orchid
        StoneColor.PINK -> R.string.stone_color_pink
        StoneColor.CORAL -> R.string.stone_color_coral
        StoneColor.AMBER -> R.string.stone_color_amber
        StoneColor.LIME -> R.string.stone_color_lime
        StoneColor.MINT -> R.string.stone_color_mint
    }

private const val SwatchesPerRow = 5

/**
 * The colour of this member's own stone in the group. A tap is the choice, there is nothing to
 * confirm: the stone on the horizon above changes with it, so the sheet leaves the screen clear.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoneColorSheet(
    selected: StoneColor,
    message: FriendsMessage?,
    onPick: (StoneColor) -> Unit,
    onDismiss: () -> Unit,
) {
    GlassBottomSheet(onDismissRequest = onDismiss, clearBehind = true) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
        ) {
            Row(Modifier.fillMaxWidth()) {
                Text(
                    stringResource(R.string.friends_color),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f).alignByBaseline(),
                )
                Text(
                    stringResource(selected.label),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.alignByBaseline(),
                )
            }
            Text(
                stringResource(R.string.friends_color_caption),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, bottom = 16.dp),
            )
            message?.let {
                Text(stringResource(it.text), color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(bottom = 16.dp))
            }
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StoneColor.entries.chunked(SwatchesPerRow).forEach { colors ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        colors.forEach { color -> Swatch(color, color == selected, { onPick(color) }, Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Swatch(color: StoneColor, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val name = stringResource(color.label)
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .height(60.dp)
            .clip(shape)
            .then(if (selected) Modifier.border(1.5.dp, MaterialTheme.colorScheme.onBackground, shape) else Modifier)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = name },
        contentAlignment = Alignment.Center,
    ) {
        StoneSwatch(color, 32.dp)
    }
}

/** A stone's top seen close: a lit ring and core in a piece of the slab, the same day and night. */
@Composable
internal fun StoneSwatch(color: StoneColor, size: Dp) {
    val light = color.light
    Canvas(Modifier.size(size)) {
        val unit = this.size.width / 28f
        drawRect(MidnightPalette.slab)
        drawRect(light, Offset(5f * unit, 5f * unit), Size(18f * unit, 18f * unit), style = Stroke(3.4f * unit))
        drawRect(light, Offset(11f * unit, 11f * unit), Size(6f * unit, 6f * unit))
    }
}
