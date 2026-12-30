package com.monolith.app.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.view.View
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.monolith.app.R
import com.monolith.app.domain.screentime.AppTime
import com.monolith.app.domain.screentime.ScreenTimeDay
import com.monolith.app.ui.MainActivity
import com.monolith.app.util.AppLocale
import com.monolith.app.util.formatDuration
import com.monolith.app.util.formatLimit
import com.monolith.app.widget.WidgetRowBarRenderer
import com.monolith.app.widget.WidgetSceneRenderer
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** The apps worth naming in the alert: the most used first, without the ones barely opened. */
internal fun topApps(day: ScreenTimeDay): List<AppTime> =
    day.apps.filter { it.millis >= MIN_APP_MILLIS }.take(MAX_APPS)

private const val MAX_APPS = 3
private const val MIN_APP_MILLIS = 5 * 60_000L

/**
 * The screen time alert: the day as a line along the horizon, walking up to the stone at the limit,
 * and a question. Monolith is off whenever it comes, so its sky is the day's.
 *
 * Its own channel, so it can be silenced in Android's settings too. High importance is what lets it
 * pop up over the app in use; it makes no sound, since whoever it asks is already looking.
 */
@Singleton
class ScreenTimeNotifier @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    /** [past] when the limit itself has gone by. Gone by itself after [untilMidnight]: it is about today. */
    fun notify(day: ScreenTimeDay, limitMinutes: Int, past: Boolean, untilMidnight: Long) {
        // The service's context doesn't reliably carry the app's own language.
        val localized = AppLocale.wrapAlways(context)
        ensureChannel(localized)

        val total = formatDuration(day.totalMillis)
        val ask = localized.getString(
            if (past) R.string.screen_time_ask_past else R.string.screen_time_ask_close,
            formatLimit(limitMinutes),
        )
        val fraction = day.totalMillis / (limitMinutes * 60_000f)
        val strip = scene(R.layout.notification_screen_time_strip, STRIP_STONE_DP, total, fraction, past)
        strip.setTextViewText(R.id.screen_time_ask, localized.getString(R.string.screen_time_ask))
        val opened = scene(R.layout.notification_screen_time, SCENE_STONE_DP, total, fraction, past)
        opened.setTextViewText(R.id.screen_time_caption, localized.getString(R.string.screen_time_caption))
        opened.setTextViewText(R.id.screen_time_ask, ask)
        fillApps(opened, topApps(day))

        val contentIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            Intent(context, MainActivity::class.java).apply {
                action = MainActivity.ACTION_OPEN_HOME
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_OPEN_HOME, true)
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_monolith_mark)
            .setColor(ContextCompat.getColor(context, R.color.monolith_pearl))
            // For whatever shows the words instead of the picture: a watch, a car.
            .setContentTitle(localized.getString(R.string.screen_time_notification_title, total))
            .setContentText(ask)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(strip)
            .setCustomHeadsUpContentView(strip)
            .setCustomBigContentView(opened)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setTimeoutAfter(untilMidnight)
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }

    fun cancel() = manager.cancel(NOTIFICATION_ID)

    /** What both sizes share: the total, the line and the stone. */
    private fun scene(layout: Int, stoneDp: Float, total: String, fraction: Float, past: Boolean): RemoteViews {
        val views = RemoteViews(context.packageName, layout)
        views.setTextViewText(R.id.screen_time_total, total)
        views.setImageViewBitmap(R.id.screen_time_stone, WidgetSceneRenderer.darkSlab(stoneDp, context.resources.displayMetrics.density))
        views.setViewVisibility(R.id.screen_time_line, if (past) View.GONE else View.VISIBLE)
        views.setViewVisibility(R.id.screen_time_line_past, if (past) View.VISIBLE else View.GONE)
        if (!past) bar(views, R.id.screen_time_line, fraction, R.color.monolith_cobalt)
        return views
    }

    private fun fillApps(views: RemoteViews, apps: List<AppTime>) {
        val top = apps.firstOrNull()?.millis ?: return
        apps.zip(APP_ROWS).forEach { (app, row) ->
            views.setViewVisibility(row.root, View.VISIBLE)
            appIcon(app.packageName)?.let { views.setImageViewBitmap(row.icon, it) }
            views.setTextViewText(row.name, appLabel(app.packageName))
            views.setTextViewText(row.time, formatDuration(app.millis))
            bar(views, row.bar, app.millis.toFloat() / top, R.color.monolith_cobalt_light)
        }
    }

    private fun bar(views: RemoteViews, id: Int, fraction: Float, color: Int) {
        views.setImageViewBitmap(id, WidgetRowBarRenderer.render(fraction))
        views.setInt(id, "setColorFilter", ContextCompat.getColor(context, color))
    }

    private fun appLabel(packageName: String): String = runCatching {
        context.packageManager.getApplicationLabel(context.packageManager.getApplicationInfo(packageName, 0)).toString()
    }.getOrDefault(packageName)

    private fun appIcon(packageName: String): Bitmap? {
        val sizePx = (ICON_DP * context.resources.displayMetrics.density).toInt().coerceAtLeast(1)
        return runCatching { context.packageManager.getApplicationIcon(packageName).toBitmap(sizePx, sizePx) }.getOrNull()
    }

    private fun ensureChannel(localized: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            localized.getString(R.string.screen_time_title),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = localized.getString(R.string.screen_time_channel_description)
            setSound(null, null)
            enableVibration(false)
        }
        manager.createNotificationChannel(channel)
    }

    private class AppRow(val root: Int, val icon: Int, val name: Int, val bar: Int, val time: Int)

    private companion object {
        const val CHANNEL_ID = "monolith_screen_time"
        const val NOTIFICATION_ID = 1003

        /** The slab's height in each layout; its view there is as tall, and as wide as the slab rounded up. */
        const val STRIP_STONE_DP = 30f
        const val SCENE_STONE_DP = 50f
        const val ICON_DP = 20

        val APP_ROWS = listOf(
            AppRow(R.id.screen_time_app_1, R.id.screen_time_app_1_icon, R.id.screen_time_app_1_name, R.id.screen_time_app_1_bar, R.id.screen_time_app_1_time),
            AppRow(R.id.screen_time_app_2, R.id.screen_time_app_2_icon, R.id.screen_time_app_2_name, R.id.screen_time_app_2_bar, R.id.screen_time_app_2_time),
            AppRow(R.id.screen_time_app_3, R.id.screen_time_app_3_icon, R.id.screen_time_app_3_name, R.id.screen_time_app_3_bar, R.id.screen_time_app_3_time),
        )
    }
}
