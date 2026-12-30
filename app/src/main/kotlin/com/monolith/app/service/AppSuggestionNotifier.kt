package com.monolith.app.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.monolith.app.R
import com.monolith.app.domain.screentime.AppSuggestionRule
import com.monolith.app.domain.screentime.SuggestionCheck
import com.monolith.app.ui.MainActivity
import com.monolith.app.util.AppLocale
import com.monolith.app.util.formatDuration
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/** How tall each of [week]'s days stands, from 0 to 1, against the longest of them. */
internal fun weekBars(week: List<Long>): List<Float> {
    val top = week.maxOrNull()?.takeIf { it > 0 } ?: return week.map { 0f }
    return week.map { it.toFloat() / top }
}

/**
 * The question about an app used a lot that isn't blocked: its week as bars on the horizon, the
 * heavy days in cobalt, and the two answers. Silent and popping up, like the break reminder, on a
 * channel of its own.
 */
@Singleton
class AppSuggestionNotifier @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val density = context.resources.displayMetrics.density

    fun notify(suggestion: SuggestionCheck.Suggest) {
        val localized = AppLocale.wrapAlways(context)
        val app = appLabel(suggestion.packageName)
        val time = formatDuration(suggestion.week.last())
        val detail = localized.getString(R.string.suggest_detail, suggestion.heavyDays)

        val strip = RemoteViews(context.packageName, R.layout.notification_app_suggestion_strip)
        appIcon(suggestion.packageName)?.let { strip.setImageViewBitmap(R.id.suggestion_icon, it) }
        strip.setTextViewText(R.id.suggestion_name, app)
        strip.setTextViewText(R.id.suggestion_ask, localized.getString(R.string.suggest_ask))
        strip.setImageViewBitmap(R.id.suggestion_bars, bars(suggestion.week, STRIP_BARS_WIDTH_DP, STRIP_BARS_HEIGHT_DP))

        val opened = RemoteViews(context.packageName, R.layout.notification_app_suggestion)
        opened.setTextViewText(R.id.suggestion_total, time)
        opened.setTextViewText(R.id.suggestion_caption, localized.getString(R.string.suggest_caption, app))
        opened.setTextViewText(R.id.suggestion_ask, detail)
        opened.setImageViewBitmap(R.id.suggestion_bars, bars(suggestion.week, SCENE_BARS_WIDTH_DP, SCENE_BARS_HEIGHT_DP))

        val notification = builder(localized)
            // For whatever shows the words instead of the picture: a watch, a car.
            .setContentTitle(localized.getString(R.string.suggest_notification_title, time, app))
            .setContentText(detail)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(strip)
            .setCustomHeadsUpContentView(strip)
            .setCustomBigContentView(opened)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .addAction(0, localized.getString(R.string.suggest_block), answer(AppSuggestionReceiver.ACTION_BLOCK, suggestion.packageName))
            .addAction(0, localized.getString(R.string.suggest_dismiss), answer(AppSuggestionReceiver.ACTION_DISMISS, suggestion.packageName))
            .setTimeoutAfter(QUESTION_MILLIS)
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }

    /** What "Block it" did, in the question's place for a moment. */
    fun confirmBlocked(packageName: String) {
        val localized = AppLocale.wrapAlways(context)
        val text = localized.getString(R.string.suggest_done, appLabel(packageName))
        val notification = builder(localized)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setOnlyAlertOnce(true)
            .setTimeoutAfter(CONFIRM_MILLIS)
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }

    fun cancel() = manager.cancel(NOTIFICATION_ID)

    private fun builder(localized: Context): NotificationCompat.Builder {
        ensureChannel(localized)
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_monolith_mark)
            .setColor(ContextCompat.getColor(context, R.color.monolith_pearl))
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .setContentIntent(openHome())
            .setAutoCancel(true)
    }

    private fun openHome(): PendingIntent = PendingIntent.getActivity(
        context,
        NOTIFICATION_ID,
        Intent(context, MainActivity::class.java).apply {
            action = MainActivity.ACTION_OPEN_HOME
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_HOME, true)
        },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun answer(action: String, packageName: String): PendingIntent = PendingIntent.getBroadcast(
        context,
        NOTIFICATION_ID,
        Intent(context, AppSuggestionReceiver::class.java).setAction(action).putExtra(AppSuggestionReceiver.EXTRA_PACKAGE, packageName),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** The week standing on the picture's horizon, drawn at the exact size of its view. */
    private fun bars(week: List<Long>, widthDp: Int, heightDp: Int): Bitmap {
        val width = (widthDp * density).roundToInt()
        val height = (heightDp * density).roundToInt()
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val heavy = ContextCompat.getColor(context, R.color.monolith_cobalt)
        // The ink, faint.
        val light = (ContextCompat.getColor(context, R.color.monolith_ink) and 0x00FFFFFF) or (0x3D shl 24)
        val paint = Paint()
        // Bars twice as wide as the gaps between them, the last flush with the right edge.
        val gap = width / (week.size * 3f - 1f)
        val least = 2 * density
        weekBars(week).forEachIndexed { day, share ->
            paint.color = if (week[day] >= AppSuggestionRule.HEAVY_DAY_MILLIS) heavy else light
            val left = day * 3 * gap
            canvas.drawRect(left, height - maxOf(least, share * height), left + 2 * gap, height.toFloat(), paint)
        }
        return bitmap
    }

    private fun appLabel(packageName: String): String = runCatching {
        context.packageManager.getApplicationLabel(context.packageManager.getApplicationInfo(packageName, 0)).toString()
    }.getOrDefault(packageName)

    private fun appIcon(packageName: String): Bitmap? {
        val sizePx = (ICON_DP * density).roundToInt().coerceAtLeast(1)
        return runCatching { context.packageManager.getApplicationIcon(packageName).toBitmap(sizePx, sizePx) }.getOrNull()
    }

    private fun ensureChannel(localized: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            localized.getString(R.string.suggest_title),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = localized.getString(R.string.suggest_supporting)
            setSound(null, null)
            enableVibration(false)
        }
        manager.createNotificationChannel(channel)
    }

    private companion object {
        const val CHANNEL_ID = "monolith_app_suggestions"
        const val NOTIFICATION_ID = 1004

        /** "Today" in it stops being true, so it doesn't stay for ever. */
        const val QUESTION_MILLIS = 12 * 60 * 60_000L
        const val CONFIRM_MILLIS = 8_000L

        /** The bars' size in each layout, where their view is the same. */
        const val STRIP_BARS_WIDTH_DP = 80
        const val STRIP_BARS_HEIGHT_DP = 26
        const val SCENE_BARS_WIDTH_DP = 140
        const val SCENE_BARS_HEIGHT_DP = 50
        const val ICON_DP = 24
    }
}
