package com.monolith.app.ui.components.glass

import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollConfiguration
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.monolith.app.R
import com.monolith.app.ui.components.MonolithIcons
import com.monolith.app.ui.components.stone.drawSceneSky
import com.monolith.app.ui.theme.rememberAnimationsEnabled

/** The header's least height. */
private val MinHeader = 96.dp

/** The least band of sky, so a short title still stands in a sky of about 120dp. */
private val MinSky = 120.dp

/** Where the horizon falls: at the header's foot (below the status bar), never higher than the least sky. */
internal fun scaffoldHorizon(headerBottomPx: Float, minSkyPx: Float): Float = maxOf(headerBottomPx, minSkyPx)

/**
 * A secondary screen: a short scene (a band of sky down to the horizon, ground below, no stone),
 * the back arrow and [title] over the sky, then [content] straight on the ground. No panel: glass
 * is kept for the screen's one main button ([bottomBar], [floatingActionButton]). The scene stays
 * put; the page scrolls over it.
 *
 * Onboarding screens pass [step] ("2 of 5") and [subtitle], which sit in the sky under the title.
 * [bottomBar] holds a fixed action (onboarding's Continue). With [scrollable] false the content
 * fills the rest of the screen and scrolls itself (a lazy list).
 *
 * [scene] is for a page with something standing on its horizon: it goes in the sky under the title,
 * edge to edge, and reaches [sceneFoot] past the horizon into the ground. Such a sky can be most of
 * a small screen, so there the whole page scrolls if it doesn't fit, horizon and all. It doesn't stretch when pulled
 * past its ends: the sky is drawn behind the page, so what stands on the horizon would come off it.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SceneScaffold(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    scene: (@Composable ColumnScope.() -> Unit)? = null,
    sceneFoot: Dp = 0.dp,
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
    // Where the header ends, in the window. The header never scrolls, so the horizon under it
    // stays put and the page slides beneath it.
    var headerBottomInWindow by remember { mutableFloatStateOf(0f) }
    val minSkyPx = with(LocalDensity.current) { MinSky.toPx() }
    lateinit var backdrop: SceneBackdrop
    backdrop = rememberSceneBackdrop {
        val headerBottom = headerBottomInWindow - backdrop.originInWindow.y
        // Under a scene the horizon goes where the scene does, off the top included.
        drawSceneSky(if (scene == null) scaffoldHorizon(headerBottom, minSkyPx) else headerBottom.coerceAtLeast(1f), night)
    }
    val headerBottom = headerBottomInWindow - backdrop.originInWindow.y

    CompositionLocalProvider(LocalSceneBackdrop provides backdrop) {
        Box(modifier.fillMaxSize().sceneBackdrop(backdrop)) {
            Scaffold(
                containerColor = Color.Transparent,
                snackbarHost = snackbarHost,
                bottomBar = bottomBar,
                floatingActionButton = floatingActionButton,
            ) { padding ->
                if (scene != null) {
                    val foot = with(LocalDensity.current) { sceneFoot.toPx() }
                    CompositionLocalProvider(LocalOverscrollConfiguration provides null) {
                        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())) {
                            Column(Modifier.fillMaxWidth().onGloballyPositioned { headerBottomInWindow = it.rectInWindow().bottom - foot }) {
                                SceneHeader(title = title, onBack = onBack, subtitle = subtitle, step = step, bottomSpace = 0.dp)
                                scene()
                            }
                            // No room of its own at the foot: a page that fits must not scroll for the sake of it.
                            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp), content = content)
                        }
                    }
                    return@Scaffold
                }
                Column(Modifier.fillMaxSize().padding(padding)) {
                    SceneHeader(
                        title = title,
                        onBack = onBack,
                        subtitle = subtitle,
                        step = step,
                        modifier = Modifier.onGloballyPositioned {
                            headerBottomInWindow = it.boundsInWindow().bottom
                        },
                    )
                    if (headerBottom > 0f && headerBottom < minSkyPx) {
                        Spacer(Modifier.height(with(LocalDensity.current) { (minSkyPx - headerBottom).toDp() }))
                    }
                    // The ground. Only this scrolls, and it is cut at the horizon: rows slide
                    // under the horizon line instead of carrying the sky away with them.
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clipToBounds()
                            .then(if (scrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (scrollable) Modifier else Modifier.weight(1f))
                                .padding(start = 24.dp, end = 24.dp, top = 12.dp),
                            content = content,
                        )
                        Spacer(Modifier.height(if (scrollable) 24.dp else 12.dp))
                    }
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
    bottomSpace: Dp = 16.dp,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = MinHeader)
            .padding(start = 12.dp, end = 24.dp, top = 8.dp, bottom = bottomSpace),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) {
                PlainIconButton(
                    icon = MonolithIcons.Back,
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
