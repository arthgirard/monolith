package com.monolith.app.ui.components.glass

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.monolith.app.R
import com.monolith.app.ui.components.stone.drawSceneSky
import com.monolith.app.ui.theme.rememberAnimationsEnabled

/** How far a secondary screen's panel rises over the horizon. */
private val PanelOverlap = 24.dp

/** The header's least height, so the sky band is about 120dp even with a short title. */
private val MinHeader = 96.dp

/**
 * A secondary screen: a short scene (a band of sky down to the horizon, ground below, no stone),
 * the back arrow and [title] over the sky, then one glass panel rising over the horizon holding
 * [content]. The scene stays put; the page scrolls over it.
 *
 * Onboarding screens pass [step] ("2 of 5") and [subtitle], which sit in the sky under the title.
 * [bottomBar] holds a fixed action (onboarding's Continue). With [scrollable] false the panel
 * fills the rest of the screen and [content] scrolls itself (a lazy list).
 */
@Composable
fun SceneScaffold(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    step: Pair<Int, Int>? = null,
    scrollable: Boolean = true,
    snackbarHost: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val lockedIn = isLockedInTheme()
    val night by animateFloatAsState(
        if (lockedIn) 1f else 0f,
        tween(if (rememberAnimationsEnabled()) 600 else 0),
        label = "night",
    )
    // The header's height doesn't change as the page scrolls, so the horizon under it stays fixed.
    var headerHeight by remember { mutableIntStateOf(0) }
    val overlapPx = with(LocalDensity.current) { PanelOverlap.toPx() }
    val minHorizonPx = with(LocalDensity.current) { (MinHeader + PanelOverlap).toPx() }
    val backdrop = rememberSceneBackdrop {
        drawSceneSky(maxOf(headerHeight + overlapPx, minHorizonPx), night)
    }

    CompositionLocalProvider(LocalSceneBackdrop provides backdrop) {
        Box(modifier.fillMaxSize().sceneBackdrop(backdrop)) {
            Scaffold(
                containerColor = Color.Transparent,
                snackbarHost = snackbarHost,
                bottomBar = bottomBar,
                floatingActionButton = floatingActionButton,
            ) { padding ->
                Column(
                    Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .then(if (scrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier),
                ) {
                    SceneHeader(
                        title = title,
                        onBack = onBack,
                        subtitle = subtitle,
                        step = step,
                        modifier = Modifier.onSizeChanged { headerHeight = it.height },
                    )
                    GlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .then(if (scrollable) Modifier else Modifier.weight(1f)),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (scrollable) Modifier else Modifier.fillMaxSize())
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            content = content,
                        )
                    }
                    Spacer(Modifier.height(if (scrollable) 24.dp else 12.dp))
                }
            }
        }
    }
}

@Composable
private fun SceneHeader(
    title: String,
    onBack: (() -> Unit)?,
    subtitle: String?,
    step: Pair<Int, Int>?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = MinHeader)
            .padding(start = 12.dp, end = 24.dp, top = 8.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) {
                PlainIconButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.navigate_back),
                    onClick = onBack,
                )
            } else {
                Spacer(Modifier.height(48.dp))
            }
            Spacer(Modifier.weight(1f))
            if (step != null) {
                Text(
                    stringResource(R.string.onboarding_step_indicator, step.first, step.second),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(
            title,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 12.dp, top = 4.dp),
        )
        if (subtitle != null) {
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 12.dp),
            )
        }
    }
}
