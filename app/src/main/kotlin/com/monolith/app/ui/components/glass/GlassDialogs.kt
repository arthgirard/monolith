package com.monolith.app.ui.components.glass

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.material3.LocalContentColor
import com.monolith.app.ui.theme.GlassSheetShape

/**
 * An alert on glass: the same slots as Material's AlertDialog, on a glass panel. A dialog is its
 * own window, so the window blurs the screen behind it where the phone allows; elsewhere the glass
 * takes its stronger fallback tint.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
) {
    BasicAlertDialog(onDismissRequest = onDismissRequest, modifier = modifier) {
        val blurred = rememberWindowBlurBehind()
        CompositionLocalProvider(LocalSceneBackdrop provides null) {
            GlassSurface(modifier = Modifier.fillMaxWidth(), style = popupGlassStyle(isLockedInTheme(), blurred)) {
                Column(Modifier.padding(24.dp)) {
                    if (title != null) {
                        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
                            ProvideTextStyle(MaterialTheme.typography.titleLarge) { title() }
                        }
                    }
                    if (text != null) {
                        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant) {
                            ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
                                Column(Modifier.padding(top = if (title != null) 16.dp else 0.dp)) { text() }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        dismissButton?.invoke()
                        confirmButton()
                    }
                }
            }
        }
    }
}

/**
 * A bottom sheet on glass: its window blurs the screen behind it where the phone allows (else
 * the stronger fallback tint), the sheet shape, no tonal lift. Opens all the way: the app's sheets
 * are short, and a half-open one hid its last rows (and "Leave group") behind a drag.
 *
 * [clearBehind] leaves the screen above it sharp and undimmed, for a sheet that changes something
 * up there while it is open.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassBottomSheet(
    onDismissRequest: () -> Unit,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    clearBehind: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val lockedIn = isLockedInTheme()
    // The sheet's window is only reachable from inside it, so the tint follows what it reports.
    var blurred by remember { mutableStateOf(false) }
    val style = popupGlassStyle(lockedIn, windowBlurred = blurred)
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        shape = GlassSheetShape,
        containerColor = style.tint,
        contentColor = MaterialTheme.colorScheme.onBackground,
        tonalElevation = 0.dp,
        // Still there when transparent: a tap above the sheet closes it.
        scrimColor = if (clearBehind) Color.Transparent else BottomSheetDefaults.ScrimColor,
    ) {
        if (!clearBehind) blurred = rememberWindowBlurBehind()
        CompositionLocalProvider(LocalSceneBackdrop provides null) {
            Column(content = content)
        }
    }
}
