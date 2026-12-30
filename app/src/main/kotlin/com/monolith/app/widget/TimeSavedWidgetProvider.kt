package com.monolith.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import com.monolith.app.R
import com.monolith.app.domain.model.TimePeriodType
import com.monolith.app.domain.repository.AppRepository
import com.monolith.app.domain.usecase.BlockHitLog
import com.monolith.app.domain.usecase.ObserveActiveSessionStartUseCase
import com.monolith.app.domain.usecase.ObserveBlockHitsUseCase
import com.monolith.app.domain.usecase.ObserveBlockSessionsUseCase
import com.monolith.app.domain.usecase.ObserveBlockStateUseCase
import com.monolith.app.domain.usecase.TimeSavedCalculator
import com.monolith.app.ui.MainActivity
import com.monolith.app.ui.theme.MidnightPalette
import com.monolith.app.ui.theme.OffPalette
import com.monolith.app.util.AppLocale
import com.monolith.app.util.formatDuration
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlin.math.min

/**
 * The home-screen widget: the stone on its horizon when small, the week under glass when wide,
 * the apps reached for today when tall (see [WidgetShapes]). Its sky follows Monolith like Home
 * does: day while off, Midnight while locked in, the stone's light out during an emergency
 * bypass. Every number goes through [TimeSavedCalculator], as Home and Progress do.
 *
 * The class keeps its old name so widgets already placed survive the update.
 */
@AndroidEntryPoint
class TimeSavedWidgetProvider : AppWidgetProvider() {

    @Inject lateinit var observeBlockSessions: ObserveBlockSessionsUseCase
    @Inject lateinit var observeBlockState: ObserveBlockStateUseCase
    @Inject lateinit var observeActiveSessionStart: ObserveActiveSessionStartUseCase
    @Inject lateinit var observeBlockHits: ObserveBlockHitsUseCase
    @Inject lateinit var appRepository: AppRepository

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        // Midnight, a manual clock change or a flight across timezones all move which day "today"
        // is; without these the widget would keep drawing yesterday until its next tick.
        if (intent.action in ROLLOVER_ACTIONS) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, TimeSavedWidgetProvider::class.java))
            if (ids.isNotEmpty()) render(context, manager, ids)
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        render(context, appWidgetManager, appWidgetIds)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        // A resize can change the shape, and the bars and glass are drawn for the size.
        render(context, appWidgetManager, intArrayOf(appWidgetId))
    }

    private fun render(base: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        // The launcher's context is on the system language; wrapAlways, not wrap: on Android 13+
        // a broadcast's context can still be on the system language.
        val context = AppLocale.wrapAlways(base)
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val sessions = observeBlockSessions().first()
                val blockState = observeBlockState().first()
                val sessionStart = observeActiveSessionStart().first()
                val now = System.currentTimeMillis()
                val today = LocalDate.now(ZoneId.systemDefault())

                val ongoing = TimeSavedCalculator.ongoingSessions(blockState, sessionStart, now)
                val todayMillis = TimeSavedCalculator.bucketsFor(TimePeriodType.DAY, today, sessions, ongoing)
                    .sumOf { it.durationMillis }
                val week = WidgetWeek.dailyTotals(today, sessions, ongoing)

                val sizes = appWidgetIds.associateWith { sizeOf(context, manager, it) }
                val layouts = sizes.mapValues { (_, size) -> WidgetShapes.forSize(size.first, size.second) }
                val maxRows = layouts.values.maxOfOrNull { it.appRows } ?: 0

                val night = blockState.isActive
                val state = WidgetState(
                    night = night,
                    // An emergency bypass puts the light out while the sky stays night, as on Home.
                    stoneLit = night && !blockState.isBypassActive(now),
                    todayMillis = todayMillis,
                    // Home's "away": the whole session so far, pauses included.
                    awayMillis = if (night && sessionStart != null) (now - sessionStart).coerceAtLeast(0L) else 0L,
                    weekMillis = week.sum(),
                    weekFractions = WidgetWeek.fractions(week),
                    topApps = if (maxRows > 0) topApps(now) else emptyList(),
                )

                appWidgetIds.forEach { id ->
                    val (w, h) = sizes.getValue(id)
                    manager.updateAppWidget(id, buildViews(context, layouts.getValue(id), w, h, state))
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    /**
     * The widget's size in dp as the host reports it for the orientation on screen: the portrait
     * box is MIN_WIDTH x MAX_HEIGHT, the landscape one MAX_WIDTH x MIN_HEIGHT. Zero until the host
     * has reported; [WidgetShapes] falls back for that.
     */
    private fun sizeOf(context: Context, manager: AppWidgetManager, appWidgetId: Int): Pair<Int, Int> {
        val options = manager.getAppWidgetOptions(appWidgetId)
        val portrait = context.resources.configuration.orientation != Configuration.ORIENTATION_LANDSCAPE
        val widthKey = if (portrait) AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH else AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH
        val heightKey = if (portrait) AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT else AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT
        val width = options.getInt(widthKey, 0).takeIf { it > 0 } ?: WidgetShapes.DEFAULT_WIDTH_DP
        val height = options.getInt(heightKey, 0).takeIf { it > 0 } ?: WidgetShapes.DEFAULT_HEIGHT_DP
        return width to height
    }

    /** Today's most reached-for apps that are still blocked, busiest first. */
    private suspend fun topApps(now: Long): List<TopApp> {
        val hits = observeBlockHits().first()
        // A hit on an app that's since been unblocked shouldn't keep it on the list.
        val blocked = appRepository.observeBlockedPackages().first()
        val ranked = BlockHitLog.topPackagesToday(hits.filter { it.packageName in blocked }, now, WidgetShapes.MAX_APP_ROWS)
        val top = ranked.firstOrNull()?.second ?: 0
        return ranked.map { (packageName, count) ->
            TopApp(
                label = appRepository.getAppLabel(packageName),
                icon = appRepository.getAppIcon(packageName, APP_ICON_DP),
                count = count,
                barFraction = WidgetRowBarRenderer.fraction(count, top),
            )
        }
    }

    private fun buildViews(context: Context, layout: WidgetLayout, widthDp: Int, heightDp: Int, state: WidgetState): RemoteViews {
        val density = context.resources.displayMetrics.density
        val colours = if (state.night) NIGHT else DAY
        val fonts = Fonts.of(context)
        val layoutId = when (layout.shape) {
            WidgetShape.STONE -> R.layout.widget_stone
            WidgetShape.STONE_WIDE -> R.layout.widget_stone_wide
            WidgetShape.WEEK -> R.layout.widget_week
        }
        val views = RemoteViews(context.packageName, layoutId)
        val ink = Ink(views, colours)

        // The host reuses inflated views when the layout id hasn't changed and applies only what
        // this object says, so every view's state is stated on every render, never left implied.
        views.setInt(R.id.widget_sky, "setBackgroundResource", if (state.night) R.drawable.widget_sky_night else R.drawable.widget_sky_day)
        views.setInt(R.id.widget_ground, "setBackgroundResource", if (state.night) R.drawable.widget_ground_night else R.drawable.widget_ground_day)

        val stone = when (layout.shape) {
            WidgetShape.STONE -> WidgetSceneRenderer.stone(WidgetSceneRenderer.STONE_SLAB_DP, state.stoneLit, density)
            WidgetShape.STONE_WIDE -> {
                val slab = min((heightDp - WIDE_SLAB_INSET_DP).toFloat(), WidgetSceneRenderer.WIDE_SLAB_MAX_DP).coerceAtLeast(16f)
                WidgetSceneRenderer.stone(slab, state.stoneLit, density)
            }
            WidgetShape.WEEK -> WidgetSceneRenderer.weekStone(state.stoneLit, density)
        }
        views.setImageViewBitmap(R.id.widget_stone, stone)

        // The logo, as Home's wordmark: the mark and "monolith" in the text colour of this sky.
        views.setViewVisibility(R.id.widget_logo, if (layout.showLogo) View.VISIBLE else View.GONE)
        views.setInt(R.id.widget_logo_mark, "setColorFilter", colours.text)
        ink.text(R.id.widget_logo_text, WidgetSceneRenderer.text(context.getString(R.string.home_wordmark), fonts.medium, LOGO_DP, density, letterSpacing = LOGO_TRACKING))

        val rows = if (layout.appRows == 0) 0 else state.topApps.size.coerceIn(1, layout.appRows)
        applyFigures(context, views, ink, fonts, layout, widthDp, state, density)
        if (layout.shape != WidgetShape.STONE_WIDE) applyApps(context, views, ink, fonts, layout, rows, widthDp, state, density)

        if (layout.shape == WidgetShape.WEEK) {
            val barsWidth = (widthDp - WidgetSceneRenderer.BARS_LEFT_DP - WidgetSceneRenderer.BARS_RIGHT_DP).coerceAtLeast(1f)
            views.setImageViewBitmap(R.id.widget_bars, WidgetSceneRenderer.bars(state.weekFractions, state.night, barsWidth, density))
            views.setContentDescription(R.id.widget_bars, context.getString(R.string.widget_week_description))
            // The sky is whatever the ground leaves; the blur behind the glass needs to know where
            // the horizon falls, and the reported height is the best guess there is.
            val skyDp = heightDp - WidgetShapes.groundDp(WidgetShape.WEEK, rows)
            views.setImageViewBitmap(
                R.id.widget_glass,
                WidgetSceneRenderer.glass(widthDp, skyDp, state.night, state.stoneLit, state.weekFractions),
            )
            views.setInt(
                R.id.widget_glass_border,
                "setBackgroundResource",
                if (state.night) R.drawable.widget_glass_border_night else R.drawable.widget_glass_border_day,
            )
        }

        val open = if (layout.shape == WidgetShape.WEEK) {
            Intent(context, MainActivity::class.java).apply {
                action = MainActivity.ACTION_OPEN_TIME_SAVED
                putExtra(MainActivity.EXTRA_OPEN_TIME_SAVED, true)
            }
        } else {
            Intent(context, MainActivity::class.java).apply { putExtra(MainActivity.EXTRA_OPEN_HOME, true) }
        }
        open.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        views.setOnClickPendingIntent(
            R.id.widget_root,
            PendingIntent.getActivity(
                context,
                if (layout.shape == WidgetShape.WEEK) OPEN_PROGRESS_REQUEST_CODE else OPEN_HOME_REQUEST_CODE,
                open,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            ),
        )
        return views
    }

    /**
     * The number and its caption, and the week's figure on the glass. Off: today's time gained.
     * Locked in: Home's "away", to the minute (the service redraws the widget each minute while
     * locked in; a ticking Chronometer would have to be in the launcher's font). Every line
     * shrinks to fit the width the launcher reports, and a caption gives way before a number does.
     */
    private fun applyFigures(
        context: Context,
        views: RemoteViews,
        ink: Ink,
        fonts: Fonts,
        layout: WidgetLayout,
        widthDp: Int,
        state: WidgetState,
        density: Float,
    ) {
        val number = formatDuration(if (state.night) state.awayMillis else state.todayMillis)
        val caption = context.getString(
            when {
                state.night -> R.string.home_stat_away
                // The glass shares its width with the week's figure, so it says "today" where Home
                // says "gained today".
                layout.shape == WidgetShape.WEEK -> R.string.widget_today
                else -> R.string.home_stat_gained_today
            },
        )
        fun width(value: String, size: Float, font: Typeface) = WidgetSceneRenderer.textWidthDp(value, font, size)

        when (layout.shape) {
            WidgetShape.STONE -> {
                val room = widthDp - 2 * SIDE_DP
                ink.text(R.id.widget_number, WidgetSceneRenderer.text(number, fonts.mono, 19f, density, room))
                ink.text(R.id.widget_caption, WidgetSceneRenderer.text(caption, fonts.sans, CAPTION_DP, density, room), muted = true)
            }
            WidgetShape.STONE_WIDE -> {
                val room = widthDp - WIDE_TEXT_START_DP - SIDE_DP
                val captionWidth = width(caption, CAPTION_DP, fonts.sans)
                val numberWidth = width(number, WIDE_NUMBER_DP, fonts.mono)
                val withCaption = layout.showLabel &&
                    numberWidth * WidgetTextFit.FLOOR <= room - CAPTION_GAP_DP - captionWidth
                val numberRoom = if (withCaption) room - CAPTION_GAP_DP - captionWidth else room
                ink.text(R.id.widget_number, WidgetSceneRenderer.text(number, fonts.mono, WIDE_NUMBER_DP, density, numberRoom))
                ink.text(R.id.widget_caption, WidgetSceneRenderer.text(caption, fonts.sans, CAPTION_DP, density), muted = true)
                views.setViewVisibility(R.id.widget_caption, if (withCaption) View.VISIBLE else View.GONE)
            }
            WidgetShape.WEEK -> {
                val week = formatDuration(state.weekMillis)
                val weekCaption = context.getString(R.string.widget_past_week)
                val room = widthDp - 2 * WidgetSceneRenderer.GLASS_SIDE_DP - 2 * SIDE_DP
                val numbers = width(number, GLASS_NUMBER_DP, fonts.mono) + width(week, GLASS_NUMBER_DP, fonts.mono) + 8f
                val leftCaption = 6f + width(caption, CAPTION_DP, fonts.sans)
                val rightCaption = 6f + width(weekCaption, CAPTION_DP, fonts.sans)
                // Everything shrinks together; past the floor the captions give way, "today" first.
                var showLeft = true
                var showRight = true
                fun need() = numbers + (if (showLeft) leftCaption else 0f) + (if (showRight) rightCaption else 0f)
                if (need() * WidgetTextFit.FLOOR > room) showLeft = false
                if (need() * WidgetTextFit.FLOOR > room) showRight = false
                val scale = (room / need()).coerceIn(WidgetTextFit.FLOOR, 1f)
                ink.text(R.id.widget_number, WidgetSceneRenderer.text(number, fonts.mono, GLASS_NUMBER_DP * scale, density))
                ink.text(R.id.widget_caption, WidgetSceneRenderer.text(caption, fonts.sans, CAPTION_DP * scale, density), muted = true)
                ink.text(R.id.widget_week_total, WidgetSceneRenderer.text(week, fonts.mono, GLASS_NUMBER_DP * scale, density))
                ink.text(R.id.widget_week_caption, WidgetSceneRenderer.text(weekCaption, fonts.sans, CAPTION_DP * scale, density), muted = true)
                views.setViewVisibility(R.id.widget_caption, if (showLeft) View.VISIBLE else View.GONE)
                views.setViewVisibility(R.id.widget_week_caption, if (showRight) View.VISIBLE else View.GONE)
            }
        }
        views.setContentDescription(R.id.widget_number, "$number $caption")
    }

    private fun applyApps(
        context: Context,
        views: RemoteViews,
        ink: Ink,
        fonts: Fonts,
        layout: WidgetLayout,
        rows: Int,
        widthDp: Int,
        state: WidgetState,
        density: Float,
    ) {
        val shown = if (rows > 0) View.VISIBLE else View.GONE
        views.setViewVisibility(R.id.widget_apps, shown)
        // The narrow stone has no room for the share bars; the week draws them.
        val bars = layout.shape == WidgetShape.WEEK
        if (layout.shape == WidgetShape.STONE) {
            views.setViewVisibility(R.id.widget_apps_rule, shown)
            views.setInt(R.id.widget_apps_rule, "setBackgroundColor", ink.colours.hairline)
        } else {
            views.setViewVisibility(R.id.widget_apps_label, shown)
            val label = context.getString(R.string.widget_apps_label)
            ink.text(R.id.widget_apps_label, WidgetSceneRenderer.text(label, fonts.medium, 12f, density, widthDp - 2 * SIDE_DP), muted = true)
            views.setContentDescription(R.id.widget_apps_label, label)
        }
        views.setContentDescription(R.id.widget_apps, context.getString(R.string.widget_apps_description))
        // Row: icon 16 + 8, the name, the bar (8 + 72) in the week, the count's 24.
        val labelRoom = widthDp - 2 * SIDE_DP - 24f - 24f - 8f - (if (bars) 80f else 0f)

        APP_ROW_IDS.forEachIndexed { index, row ->
            val app = if (index < rows) state.topApps.getOrNull(index) else null
            // The first row carries the empty state, so a quiet day reads as a finished list.
            val empty = app == null && index == 0 && rows > 0
            views.setViewVisibility(row.rowId, if (app != null || empty) View.VISIBLE else View.GONE)
            if (app == null && !empty) return@forEachIndexed
            val name = app?.label ?: context.getString(R.string.widget_apps_empty)
            val room = if (empty) widthDp - 2 * SIDE_DP else labelRoom
            ink.text(row.labelId, WidgetSceneRenderer.text(name, fonts.sans, ROW_DP, density, room), muted = empty)
            views.setContentDescription(row.labelId, name)
            ink.text(row.countId, WidgetSceneRenderer.text(app?.count?.toString() ?: "", fonts.mono, ROW_DP, density), muted = true)
            views.setViewVisibility(row.iconId, if (app?.icon != null) View.VISIBLE else View.GONE)
            app?.icon?.let { views.setImageViewBitmap(row.iconId, it) }
            val showBar = bars && app != null
            views.setViewVisibility(row.barId, if (showBar) View.VISIBLE else View.GONE)
            if (app != null && showBar) {
                views.setImageViewBitmap(row.barId, WidgetRowBarRenderer.render(app.barFraction))
                views.setInt(row.barId, "setColorFilter", ink.colours.bar)
            }
        }
    }

    /** Drawn text into an ImageView, tinted with this sky's ink, muted ones at 60%. */
    private class Ink(private val views: RemoteViews, val colours: Colours) {
        fun text(id: Int, bitmap: Bitmap, muted: Boolean = false) {
            views.setImageViewBitmap(id, bitmap)
            views.setInt(id, "setColorFilter", colours.text)
            views.setInt(id, "setImageAlpha", if (muted) MUTED_ALPHA else 255)
        }
    }

    /** The app's fonts, loaded here in its own process, where they can be. */
    private class Fonts(val mono: Typeface, val sans: Typeface, val medium: Typeface) {
        companion object {
            fun of(context: Context): Fonts {
                fun font(id: Int, fallback: Typeface) = runCatching { ResourcesCompat.getFont(context, id) }.getOrNull() ?: fallback
                return Fonts(
                    mono = font(R.font.geist_mono_regular, Typeface.MONOSPACE),
                    sans = font(R.font.geist_regular, Typeface.SANS_SERIF),
                    medium = font(R.font.geist_medium, Typeface.SANS_SERIF),
                )
            }
        }
    }

    private data class WidgetState(
        val night: Boolean,
        val stoneLit: Boolean,
        val todayMillis: Long,
        val awayMillis: Long,
        val weekMillis: Long,
        val weekFractions: List<Float>,
        val topApps: List<TopApp>,
    )

    private data class TopApp(val label: String, val icon: Bitmap?, val count: Int, val barFraction: Float)

    private data class AppRowIds(val rowId: Int, val iconId: Int, val barId: Int, val labelId: Int, val countId: Int)

    /** Ink on the day sky, cool white on Midnight, as the app's text. */
    private data class Colours(val text: Int, val hairline: Int, val bar: Int)

    private companion object {
        private fun alpha(color: Int, a: Float) = (color and 0x00FFFFFF) or ((a * 255).toInt() shl 24)

        val DAY = OffPalette.text.toArgb().let { ink ->
            Colours(ink, alpha(ink, 0.12f), alpha(OffPalette.data.toArgb(), 0.6f))
        }
        val NIGHT = MidnightPalette.text.toArgb().let { white ->
            Colours(white, alpha(MidnightPalette.light.toArgb(), 0.14f), alpha(MidnightPalette.data.toArgb(), 0.75f))
        }

        val APP_ROW_IDS = listOf(
            AppRowIds(R.id.widget_app_1, R.id.widget_app_1_icon, R.id.widget_app_1_bar, R.id.widget_app_1_label, R.id.widget_app_1_count),
            AppRowIds(R.id.widget_app_2, R.id.widget_app_2_icon, R.id.widget_app_2_bar, R.id.widget_app_2_label, R.id.widget_app_2_count),
            AppRowIds(R.id.widget_app_3, R.id.widget_app_3_icon, R.id.widget_app_3_bar, R.id.widget_app_3_label, R.id.widget_app_3_count),
            AppRowIds(R.id.widget_app_4, R.id.widget_app_4_icon, R.id.widget_app_4_bar, R.id.widget_app_4_label, R.id.widget_app_4_count),
            AppRowIds(R.id.widget_app_5, R.id.widget_app_5_icon, R.id.widget_app_5_bar, R.id.widget_app_5_label, R.id.widget_app_5_count),
            AppRowIds(R.id.widget_app_6, R.id.widget_app_6_icon, R.id.widget_app_6_bar, R.id.widget_app_6_label, R.id.widget_app_6_count),
        )

        /** Matches the 16dp ImageView each app row lays out to its left. */
        const val APP_ICON_DP = 16

        /** Secondary text: the ink at 60%, as Home's captions. */
        const val MUTED_ALPHA = 153

        const val LOGO_DP = 14f

        /** The wordmark's tracking, in em, as on Home. */
        const val LOGO_TRACKING = -0.025f
        const val CAPTION_DP = 11f
        const val WIDE_NUMBER_DP = 20f
        const val GLASS_NUMBER_DP = 16f
        const val ROW_DP = 12f
        const val SIDE_DP = 14f
        const val CAPTION_GAP_DP = 8f

        /** The sideways stone's number starts here, past the stone's 72dp view. */
        const val WIDE_TEXT_START_DP = 80f

        /** The sideways stone's slab is the widget's height less 10dp above and 14dp of ground. */
        const val WIDE_SLAB_INSET_DP = 24

        const val OPEN_HOME_REQUEST_CODE = 100
        const val OPEN_PROGRESS_REQUEST_CODE = 101

        val ROLLOVER_ACTIONS = setOf(
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
        )
    }
}
