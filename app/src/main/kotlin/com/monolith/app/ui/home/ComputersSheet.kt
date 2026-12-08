package com.monolith.app.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.monolith.app.R
import com.monolith.app.ui.components.MonolithMark
import com.monolith.app.ui.components.SettingsDivider
import com.monolith.app.ui.components.glass.GlassBottomSheet
import com.monolith.app.ui.components.glass.PlainIconButton
import com.monolith.app.ui.components.glass.isLockedInTheme
import com.monolith.app.ui.computers.ComputerStatus
import com.monolith.app.ui.computers.ComputersUiState
import com.monolith.app.ui.computers.statusLine
import com.monolith.app.ui.theme.MidnightPalette

/** The mark when a computer isn't with you: the stone's slab with its light off. */
private val DarkMark = Color(0xFF3A4054)

/** Home's computer button: the outlined computer, with a small dot when one went quiet. */
@Composable
fun ComputerButton(showDot: Boolean, onClick: () -> Unit) {
    Box {
        PlainIconButton(icon = Icons.Outlined.Computer, contentDescription = stringResource(R.string.home_computers), onClick = onClick)
        if (showDot) {
            // Not red: a heads-up, not an error. Pearl with its glow at night, the data colour by day.
            val night = isLockedInTheme()
            val dot = if (night) MidnightPalette.light else MaterialTheme.colorScheme.tertiary
            Box(modifier = Modifier.align(Alignment.TopEnd).padding(top = 10.dp, end = 10.dp).size(8.dp)) {
                if (night) {
                    Canvas(Modifier.size(8.dp).blur(4.dp)) { drawCircle(dot.copy(alpha = 0.8f), radius = size.minDimension) }
                }
                Canvas(Modifier.size(8.dp)) { drawCircle(dot) }
            }
        }
    }
}

/** "Your computers": each with the mark lit (with you) or dark, its status, and the way to Settings. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComputersSheet(state: ComputersUiState, onManage: () -> Unit, onDismiss: () -> Unit) {
    GlassBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp)) {
            Text(
                stringResource(R.string.home_computers),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            state.computers.forEachIndexed { i, row ->
                if (i > 0) SettingsDivider(startInset = 36.dp)
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Mark(lit = row.status == ComputerStatus.LOCKED_IN_WITH_YOU)
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(row.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        Text(statusLine(row, state.now), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.computers_manage) + " ›",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.clickable(role = Role.Button, onClick = onManage).padding(vertical = 12.dp),
            )
        }
    }
}

@Composable
private fun Mark(lit: Boolean) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(20.dp)) {
        if (lit) {
            Canvas(Modifier.size(20.dp).blur(6.dp)) {
                drawCircle(
                    Brush.radialGradient(listOf(MidnightPalette.light.copy(alpha = 0.45f), Color.Transparent)),
                    radius = size.minDimension,
                    center = Offset(size.width / 2, size.height / 2),
                )
            }
            MonolithMark(color = MidnightPalette.light, coreColor = MidnightPalette.core, size = 20.dp)
        } else {
            MonolithMark(color = DarkMark, size = 20.dp)
        }
    }
}
