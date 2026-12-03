package com.monolith.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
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
        val layoutId = when (layout.shape) {
            WidgetShape.STONE -> R.layout.widget_stone
            WidgetShape.STONE_WIDE -> R.layout.widget_stone_wide
            WidgetShape.WEEK -> R.layout.widget_week
        }
        val views = RemoteViews(context.packageName, layoutId)

        // The host reuses inflated views when the layout id hasn't changed and applies only what
        // this object says, so every view's state is stated on every render, never left implied.
        views.setInt(R.id.widget_root, "setBackgroundResource", skyFor(layout.shape, state.night))

        val stone = when (layout.shape) {
            WidgetShape.STONE -> WidgetSceneRenderer.stone(WidgetSceneRenderer.STONE_SLAB_DP, state.stoneLit, density)
            WidgetShape.STONE_WIDE -> {
                val slab = min((heightDp - WIDE_SLAB_INSET_DP).toFloat(), WidgetSceneRenderer.WIDE_SLAB_MAX_DP).coerceAtLeast(16f)
                WidgetSceneRenderer.stone(slab, state.stoneLit, density)
            }
            WidgetShape.WEEK -> WidgetSceneRenderer.weekStone(state.stoneLit, density)
        }
        views.setImageViewBitmap(R.id.widget_stone, stone)

        applyFigure(context, views, layout, state, colours)

        // The logo, as Home's wordmark: the mark and "monolith" in the text colour of this sky.
        views.setViewVisibility(R.id.widget_logo, if (layout.showLogo) View.VISIBLE else View.GONE)
        views.setInt(R.id.widget_logo_mark, "setColorFilter", colours.text)
        views.setTextColor(R.id.widget_logo_text, colours.text)

        if (layout.shape == WidgetShape.WEEK) {
            val barsWidth = (widthDp - WidgetSceneRenderer.BARS_LEFT_DP - WidgetSceneRenderer.BARS_RIGHT_DP).coerceAtLeast(1f)
            views.setImageViewBitmap(R.id.widget_bars, WidgetSceneRenderer.bars(state.weekFractions, state.night, barsWidth, density))
            views.setContentDescription(R.id.widget_bars, context.getString(R.string.widget_week_description))
            views.setImageViewBitmap(
                R.id.widget_glass,
                WidgetSceneRenderer.glass(widthDp, heightDp, state.night, state.stoneLit, state.weekFractions),
            )
            views.setInt(
                R.id.widget_glass_border,
                "setBackgroundResource",
                if (state.night) R.drawable.widget_glass_border_night else R.drawable.widget_glass_border_day,
            )
            views.setTextViewText(R.id.widget_week_total, formatDuration(state.weekMillis))
            views.setTextColor(R.id.widget_week_total, colours.text)
            views.setTextViewText(R.id.widget_week_caption, context.getString(R.string.widget_past_week))
            views.setTextColor(R.id.widget_week_caption, colours.muted)
        }

        if (layout.shape != WidgetShape.STONE_WIDE) applyApps(context, views, layout, state, colours)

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
     * The number and its caption. Off: today's time gained, a still number. Locked in: Home's
     * "away" clock, which the launcher ticks on its own between updates.
     */
    private fun applyFigure(context: Context, views: RemoteViews, layout: WidgetLayout, state: WidgetState, colours: Colours) {
        if (state.night) {
            views.setViewVisibility(R.id.widget_number, View.GONE)
            views.setViewVisibility(R.id.widget_clock, View.VISIBLE)
            views.setChronometer(R.id.widget_clock, SystemClock.elapsedRealtime() - state.awayMillis, null, true)
            views.setTextColor(R.id.widget_clock, colours.text)
        } else {
            views.setViewVisibility(R.id.widget_clock, View.GONE)
            views.setChronometer(R.id.widget_clock, SystemClock.elapsedRealtime(), null, false)
            views.setViewVisibility(R.id.widget_number, View.VISIBLE)
            views.setTextViewText(R.id.widget_number, formatDuration(state.todayMillis))
            views.setTextColor(R.id.widget_number, colours.text)
        }
        // The glass shares its width with the week's figure, so it says "today" where Home says
        // "gained today".
        val caption = context.getString(
            when {
                state.night -> R.string.home_stat_away
                layout.shape == WidgetShape.WEEK -> R.string.widget_today
                else -> R.string.home_stat_gained_today
            },
        )
        views.setTextViewText(R.id.widget_caption, caption)
        views.setTextColor(R.id.widget_caption, colours.muted)
        views.setViewVisibility(R.id.widget_caption, if (layout.showLabel) View.VISIBLE else View.GONE)
    }

    private fun applyApps(context: Context, views: RemoteViews, layout: WidgetLayout, state: WidgetState, colours: Colours) {
        val rows = layout.appRows
        val shown = if (rows > 0) View.VISIBLE else View.GONE
        views.setViewVisibility(R.id.widget_apps, shown)
        if (layout.shape == WidgetShape.STONE) {
            views.setViewVisibility(R.id.widget_apps_rule, shown)
            views.setInt(R.id.widget_apps_rule, "setBackgroundColor", colours.hairline)
        } else {
            views.setViewVisibility(R.id.widget_apps_label, shown)
            views.setTextViewText(R.id.widget_apps_label, context.getString(R.string.widget_apps_label))
            views.setTextColor(R.id.widget_apps_label, colours.muted)
        }
        views.setContentDescription(R.id.widget_apps, context.getString(R.string.widget_apps_description))
        // The narrow stone has no room for the share bars; the week draws them.
        val bars = layout.shape == WidgetShape.WEEK

        APP_ROW_IDS.forEachIndexed { index, row ->
            val app = if (index < rows) state.topApps.getOrNull(index) else null
            // The first row carries the empty state, so a quiet day reads as a finished list.
            val empty = app == null && index == 0 && rows > 0
            views.setViewVisibility(row.rowId, if (app != null || empty) View.VISIBLE else View.GONE)
            views.setTextViewText(row.labelId, app?.label ?: if (empty) context.getString(R.string.widget_apps_empty) else "")
            views.setTextColor(row.labelId, if (empty) colours.muted else colours.text)
            views.setTextViewText(row.countId, app?.count?.toString() ?: "")
            views.setTextColor(row.countId, colours.muted)
            views.setViewVisibility(row.iconId, if (app?.icon != null) View.VISIBLE else View.GONE)
            app?.icon?.let { views.setImageViewBitmap(row.iconId, it) }
            val showBar = bars && app != null
            views.setViewVisibility(row.barId, if (showBar) View.VISIBLE else View.GONE)
            if (showBar) {
                views.setImageViewBitmap(row.barId, WidgetRowBarRenderer.render(app!!.barFraction))
                views.setInt(row.barId, "setColorFilter", colours.bar)
            }
        }
    }

    private fun skyFor(shape: WidgetShape, night: Boolean): Int = when (shape) {
        WidgetShape.STONE -> if (night) R.drawable.widget_scene_stone_night else R.drawable.widget_scene_stone_day
        WidgetShape.STONE_WIDE -> if (night) R.drawable.widget_scene_wide_night else R.drawable.widget_scene_wide_day
        WidgetShape.WEEK -> if (night) R.drawable.widget_scene_week_night else R.drawable.widget_scene_week_day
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

    /** Ink on the day sky, cream on Midnight, as the app's text; muted is 60%, as Home's captions. */
    private data class Colours(val text: Int, val muted: Int, val hairline: Int, val bar: Int)

    private companion object {
        private fun alpha(color: Int, a: Float) = (color and 0x00FFFFFF) or ((a * 255).toInt() shl 24)

        val DAY = OffPalette.text.toArgb().let { ink ->
            Colours(ink, alpha(ink, 0.6f), alpha(ink, 0.12f), alpha(OffPalette.data.toArgb(), 0.6f))
        }
        val NIGHT = MidnightPalette.text.toArgb().let { cream ->
            Colours(cream, alpha(cream, 0.6f), alpha(MidnightPalette.light.toArgb(), 0.14f), alpha(MidnightPalette.data.toArgb(), 0.75f))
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
