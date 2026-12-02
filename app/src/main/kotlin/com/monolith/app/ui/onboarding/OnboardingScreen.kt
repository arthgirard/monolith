package com.monolith.app.ui.onboarding

import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.monolith.app.ui.components.glass.GlassButton
import com.monolith.app.ui.components.glass.SceneBox
import com.monolith.app.ui.components.stone.StoneGeometry
import com.monolith.app.ui.components.stone.rememberStoneSceneDraw
import com.monolith.app.ui.components.stone.StoneLightFrame
import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.hilt.navigation.compose.hiltViewModel
import com.monolith.app.R
import com.monolith.app.ui.theme.MonolithButtonShape

/**
 * The permission step. [recovery] is for someone who already finished setup and had a permission
 * taken back by Android: same cards, wording that doesn't pretend this is a first run, and
 * [onFinished] drops them straight back into the app instead of into app picking.
 */
@Composable
fun OnboardingScreen(
    onFinished: () -> Unit,
    recovery: Boolean = false,
    viewModel: OnboardingViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsState()

    var pendingRestrictedCheck by remember { mutableStateOf(false) }
    var showRestrictedHint by remember { mutableStateOf(false) }

    val postNotificationsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { viewModel.refresh() }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refresh()
                if (pendingRestrictedCheck) {
                    pendingRestrictedCheck = false
                    if (!viewModel.uiState.value.anyGranted) {
                        showRestrictedHint = true
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // The Home scene, the stone dark on its horizon: the first thing a new user sees is the object
    // the whole app turns on. The horizon is high and the stone small, so the steps read on flat
    // ground below it. The stone stays put; the list scrolls under the horizon, never over it.
    val sceneDraw = rememberStoneSceneDraw(
        light = StoneLightFrame.Dark,
        breathing = false,
        showSky = false,
        daySky = true,
        slabIn = { canvas -> onboardingSlab(canvas, StoneTop.toPx(), StoneHeight.toPx()) },
    )
    SceneBox(draw = sceneDraw, modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize(),
        ) {
            Spacer(Modifier.height(StoneTop + StoneHeight))
            Column(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clipToBounds()
                    .verticalScroll(rememberScrollState()),
            ) {
                Column(Modifier.padding(start = 24.dp, end = 24.dp, top = GroundTopGap, bottom = 16.dp)) {
                    Text(
                        text = stringResource(
                            if (recovery) R.string.permissions_recovery_title else R.string.onboarding_title,
                        ),
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(
                            if (recovery) R.string.permissions_recovery_subtitle else R.string.onboarding_subtitle,
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(24.dp))

                    if (showRestrictedHint && !uiState.anyGranted) {
                        RestrictedSettingsHint(
                            onOpenAppInfo = {
                                context.startActivity(
                                    Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.parse("package:${context.packageName}"),
                                    ),
                                )
                            },
                        )

                        Spacer(Modifier.height(24.dp))
                    }

                    PermissionCard(
                        title = stringResource(R.string.perm_usage_title),
                        description = stringResource(R.string.perm_usage_desc),
                        granted = uiState.usageAccessGranted,
                        onGrant = {
                            pendingRestrictedCheck = true
                            context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                        },
                    )
                    Spacer(Modifier.height(16.dp))
                    PermissionCard(
                        title = stringResource(R.string.perm_overlay_title),
                        description = stringResource(R.string.perm_overlay_desc),
                        granted = uiState.overlayGranted,
                        onGrant = {
                            pendingRestrictedCheck = true
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}"),
                                ),
                            )
                        },
                    )
                    Spacer(Modifier.height(16.dp))
                    PermissionCard(
                        title = stringResource(R.string.perm_accessibility_title),
                        description = stringResource(R.string.perm_accessibility_desc),
                        granted = uiState.accessibilityGranted,
                        onGrant = {
                            pendingRestrictedCheck = true
                            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        },
                    )
                    Spacer(Modifier.height(16.dp))
                    PermissionCard(
                        title = stringResource(R.string.perm_notifications_title),
                        description = stringResource(R.string.perm_notifications_desc),
                        granted = uiState.notificationAccessGranted,
                        onGrant = {
                            pendingRestrictedCheck = true
                            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                        },
                    )
                    Spacer(Modifier.height(16.dp))
                    PermissionCard(
                        title = stringResource(R.string.perm_post_notifications_title),
                        description = stringResource(R.string.perm_post_notifications_desc),
                        granted = uiState.postNotificationsGranted,
                        onGrant = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                postNotificationsLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                    )

                    Spacer(Modifier.height(24.dp))

                    GlassButton(
                        text = stringResource(
                            if (recovery) R.string.permissions_recovery_continue else R.string.onboarding_continue,
                        ),
                        onClick = onFinished,
                        enabled = uiState.allGranted,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

private val StoneTop = 40.dp
private val StoneHeight = 120.dp

/** Room between the horizon and the title, so the first words sit on flat ground. */
private val GroundTopGap = 28.dp

/** The slab standing [height] tall from [top], centred. */
private fun onboardingSlab(canvas: Size, top: Float, height: Float): Rect {
    val width = height * (StoneGeometry.slabRight - StoneGeometry.slabLeft) / (StoneGeometry.horizonY - StoneGeometry.slabTop)
    val centre = canvas.width / 2f
    return Rect(centre - width / 2f, top, centre + width / 2f, top + height)
}

@Composable
private fun RestrictedSettingsHint(onOpenAppInfo: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(vertical = 12.dp)) {
            Text(stringResource(R.string.restricted_settings_title), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(R.string.restricted_settings_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = onOpenAppInfo, shape = MonolithButtonShape) {
                Text(stringResource(R.string.restricted_settings_open))
            }
        }
    }
}

@Composable
private fun PermissionCard(
    title: String,
    description: String,
    granted: Boolean,
    onGrant: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (granted) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (granted) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(12.dp))
            if (!granted) {
                OutlinedButton(onClick = onGrant, shape = MonolithButtonShape) {
                    Text(stringResource(R.string.perm_grant))
                }
            }
        }
    }
}
