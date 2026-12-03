package com.monolith.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.IBinder
import android.os.SystemClock
import android.text.format.DateFormat
import android.view.View
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.monolith.app.R
import com.monolith.app.domain.model.BlockHit
import com.monolith.app.domain.model.BlockSession
import com.monolith.app.domain.model.BlockState
import com.monolith.app.domain.model.TimePeriodType
import com.monolith.app.domain.repository.AppUnlockRepository
import com.monolith.app.domain.repository.BlockRepository
import com.monolith.app.domain.usecase.TimeSavedCalculator
import com.monolith.app.ui.MainActivity
import com.monolith.app.util.AppLocale
import com.monolith.app.util.formatDuration
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Date
import javax.inject.Inject
import kotlin.math.ceil

/**
 * Keeps this process alive and foreground-prioritized for as long as Monolith is on. Without
 * this, Android can cache-kill an idle Monolith process between blocked-app attempts; the next
 * time a blocked app opens, [AppBlockAccessibilityService] has to cold-start the whole process
 * (Hilt graph, DataStore's first read, ...) before it can react, leaving a multi-second window
 * where the blocked app is visible. Started by [com.monolith.app.MonolithApplication] the moment
 * Monolith turns on (including right after a cold start, if it turns out to still be on); stops
 * itself the moment it observes Monolith turning off.
 *
 * Its notification is the session horizon: one silent ongoing notification whose expanded body
 * draws the cycle on the app's night horizon (see [HorizonRenderer]) above three stats.
 */
@AndroidEntryPoint
class EnforcementForegroundService : Service() {

    @Inject lateinit var blockRepository: BlockRepository
    @Inject lateinit var appUnlockRepository: AppUnlockRepository

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val palette by lazy { HorizonPalette.from(this) }

    // Keeps the drawn session honest between state changes. It walks a breach's countdown down a
    // minute at a time and draws the last one at the moment the window closes -- so the
    // chronometer resumes the instant it's over even though nothing writes to the block-state
    // store then -- and then keeps going at a slower step, because the horizon's right edge is
    // now and the newest held time is missing from the bitmap until something redraws it.
    // Re-armed (and any stale prior instance cancelled) on every change.
    private var renderJob: Job? = null

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocale.wrap(newBase))
    }

    override fun onCreate() {
        super.onCreate()
        // Nothing has been read yet, so this first post claims only what is certain: Monolith is
        // on, the session is at zero, and the wall is whole. The real frame lands on the next render.
        val now = System.currentTimeMillis()
        startForeground(
            NOTIFICATION_ID,
            buildNotification(
                Frame(
                    status = EnforcementStatus.Enforcing,
                    elapsedMillis = 0L,
                    cycleStart = now,
                    now = now,
                    spans = emptyList(),
                    hits = emptyList(),
                    pausedMillis = 0L,
                    todayMillis = 0L,
                ),
            ),
        )

        combine(
            blockRepository.observeBlockState(),
            blockRepository.observeActiveSessionStart(),
            appUnlockRepository.observeUnlockedPackages(),
            blockRepository.observeCycleStart(),
            blockRepository.observeBlockSessions(),
        ) { state, sessionStart, unlocks, cycleStart, sessions ->
            Snapshot(state, sessionStart, unlocks, cycleStart, sessions)
        }
            .combine(blockRepository.observeBlockHits()) { snapshot, hits -> snapshot.copy(hits = hits) }
            .onEach(::onStateChanged)
            .launchIn(serviceScope)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    /** Everything one render needs, so the six flows above stay one value from here down. */
    private data class Snapshot(
        val state: BlockState,
        val sessionStart: Long?,
        val unlocks: Map<String, Long>,
        val cycleStart: Long?,
        val sessions: List<BlockSession>,
        val hits: List<BlockHit> = emptyList(),
    )

    /** One drawn notification, worked out from a [Snapshot] at one instant. */
    private data class Frame(
        val status: EnforcementStatus,
        val elapsedMillis: Long,
        val cycleStart: Long,
        val now: Long,
        val spans: List<PortraitSpan>,
        val hits: List<BlockHit>,
        val pausedMillis: Long,
        val todayMillis: Long,
    ) {
        val paused: Boolean get() = status !is EnforcementStatus.Enforcing
        val reaches: Int get() = NotificationHorizon.reachesInCycle(hits, cycleStart, now)
    }

    private fun onStateChanged(snapshot: Snapshot) {
        renderJob?.cancel()

        if (!snapshot.state.isActive) {
            stopSelf()
            return
        }

        render(snapshot)
        renderJob = serviceScope.launch { keepDrawn(snapshot) }
    }

    /**
     * Redraws for as long as Monolith is on: once per remaining minute while a breach counts
     * down, and at a slower step the rest of the time, since a horizon whose right edge is now
     * goes stale on its own. The step is deliberately coarse -- every re-post is a chance for the
     * shade to collapse a row the user had opened.
     *
     * The state is recomputed each pass rather than captured, because a bypass ending while an
     * app unlock is still live moves the display from one to the other at an instant no store is
     * written to, and nothing else would notice.
     */
    private suspend fun keepDrawn(snapshot: Snapshot) {
        while (true) {
            val now = System.currentTimeMillis()
            val expiresAt = EnforcementSegments
                .statusFor(snapshot.state, snapshot.unlocks, now)
                .expiresAtMillis
            val wait = if (expiresAt != null) {
                EnforcementSegments.millisToNextMinute(expiresAt, now)
            } else {
                EnforcementSegments.millisToNextPortraitStep(cycleStartOf(snapshot, now), now)
            }
            // A breach reported live but already expired: let the clock move on rather than
            // spinning, and re-read above.
            delay(if (wait <= 0L) SETTLE_MILLIS else wait)
            render(snapshot)
        }
    }

    /**
     * The horizon's left edge. A session already running when the cycle start was first recorded
     * has none, so it falls back to the streak's own start: that draws less than the whole cycle,
     * which is honest, where claiming an unbroken line would not be.
     */
    private fun cycleStartOf(snapshot: Snapshot, now: Long): Long =
        snapshot.cycleStart ?: snapshot.sessionStart?.coerceAtMost(now) ?: now

    /**
     * Time already accrued this session is [TimeSavedCalculator.ongoingSessions]' sum, which
     * already carves out any bypass window -- so pausing and resuming just means recomputing this
     * against the same sessionStart rather than restarting a fresh clock. A per-app unlock is
     * different in kind: granting it ends the streak outright and fast-forwards sessionStart
     * past the unlock window (see MonolithPreferences.grantAppUnlock), so this reads as zero for
     * the whole window and the timer starts counting up from zero when it expires.
     *
     * The cycle's held time comes from two places: the segments already committed -- an app
     * unlock commits the running one on its way past -- and the one still running. Everything
     * between them is a pause, which is what draws the gaps without this having to know what kind
     * of pause each one was.
     */
    private fun render(snapshot: Snapshot) {
        val now = System.currentTimeMillis()
        val ongoing = TimeSavedCalculator.ongoingSessions(snapshot.state, snapshot.sessionStart, now)
        val cycleStart = cycleStartOf(snapshot, now)
        val held = snapshot.sessions + ongoing
        val frame = Frame(
            status = EnforcementSegments.statusFor(snapshot.state, snapshot.unlocks, now),
            elapsedMillis = ongoing.sumOf { it.durationMillis },
            cycleStart = cycleStart,
            now = now,
            spans = SessionPortrait.spansFor(cycleStart, now, held),
            hits = snapshot.hits,
            pausedMillis = NotificationHorizon.pausedMillis(cycleStart, now, held),
            todayMillis = TimeSavedCalculator.totalFor(TimePeriodType.DAY, LocalDate.now(), snapshot.sessions, ongoing),
        )
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification(frame))
    }

    private fun buildNotification(frame: Frame): Notification {
        ensureChannel()
        val contentIntent = PendingIntent.getActivity(
            this,
            NOTIFICATION_ID,
            Intent(this, MainActivity::class.java).apply {
                action = MainActivity.ACTION_OPEN_HOME
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_OPEN_HOME, true)
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val iconPx = (LARGE_ICON_DP * resources.displayMetrics.density).toInt().coerceAtLeast(1)
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            // Monolith's own mark rather than Android's stock padlock, and Pearl
            // for the tint the system applies to it. Notifications are the app's only presence
            // in the shade; borrowing a system glyph there gives that presence to no one.
            .setSmallIcon(R.drawable.ic_monolith_mark)
            .setColor(ContextCompat.getColor(this, R.color.monolith_pearl))
            .setContentTitle(getString(if (frame.paused) R.string.enforcement_title_paused else R.string.enforcement_title_locked))
            .setContentText(contentText(frame))
            .setLargeIcon(HorizonRenderer.renderIcon(iconPx, frame.paused, palette))
            .setContentIntent(contentIntent)
            .setOngoing(true)
            // One quiet notification, re-posted often: never a sound, a buzz or a pop-up.
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomBigContentView(buildHorizonView(frame))
            .setShowWhen(true)
            .setUsesChronometer(true)

        // Only while something is paused: a fresh builder every render means the action is gone
        // again on the first render after the pause ends, whether it ran out or was ended here.
        if (frame.paused) {
            builder.addAction(0, getString(R.string.resume_blocking), resumePendingIntent())
        }

        val expiresAt = frame.status.expiresAtMillis
        if (expiresAt != null) {
            // Counting down to the moment the wall closes again. The chronometer counts toward
            // `when`, so the remaining time ticks itself between the once-a-minute redraws.
            builder.setChronometerCountDown(true).setWhen(expiresAt)
        } else {
            builder.setChronometerCountDown(false).setWhen(frame.now - frame.elapsedMillis)
        }

        return builder.build()
    }

    private fun resumePendingIntent(): PendingIntent = PendingIntent.getBroadcast(
        this,
        NOTIFICATION_ID,
        Intent(this, ResumeBlockingReceiver::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** The collapsed row's one line. */
    private fun contentText(frame: Frame): String = when (val status = frame.status) {
        EnforcementStatus.Enforcing -> resources.getQuantityString(
            R.plurals.enforcement_text_locked,
            frame.reaches,
            clockTime(frame.cycleStart),
            frame.reaches,
        )
        is EnforcementStatus.Bypass -> {
            val minutes = minutesLeft(status.expiresAtMillis, frame.now)
            resources.getQuantityString(R.plurals.enforcement_text_bypass, minutes, minutes)
        }
        is EnforcementStatus.AppUnlocked -> getString(R.string.enforcement_text_unlocked, appLabel(status.packageName))
    }

    /**
     * The expanded body. Every view is written on every render: the host reapplies onto the views
     * already on screen, so anything left unmentioned keeps whatever the last render put there.
     */
    private fun buildHorizonView(frame: Frame): RemoteViews {
        val views = RemoteViews(packageName, R.layout.notification_enforcement)

        // The big timer: the session counting up, or the pause counting down to the wall closing.
        val expiresAt = frame.status.expiresAtMillis
        val elapsedNow = SystemClock.elapsedRealtime()
        if (expiresAt != null) {
            views.setChronometer(R.id.notification_timer, elapsedNow + (expiresAt - frame.now), null, true)
            views.setChronometerCountDown(R.id.notification_timer, true)
        } else {
            views.setChronometer(R.id.notification_timer, elapsedNow - frame.elapsedMillis, null, true)
            views.setChronometerCountDown(R.id.notification_timer, false)
        }
        views.setTextViewText(
            R.id.notification_label,
            when (val status = frame.status) {
                EnforcementStatus.Enforcing -> getString(R.string.enforcement_label_locked)
                is EnforcementStatus.Bypass -> getString(R.string.enforcement_label_bypass)
                is EnforcementStatus.AppUnlocked -> getString(R.string.enforcement_label_unlocked, appLabel(status.packageName))
            },
        )

        val icon = (frame.status as? EnforcementStatus.AppUnlocked)?.let { appIcon(it.packageName) }
        views.setViewVisibility(R.id.notification_app_icon, if (icon != null) View.VISIBLE else View.GONE)
        if (icon != null) views.setImageViewBitmap(R.id.notification_app_icon, icon)

        // The horizon, rendered at the view's own aspect so fitXY never stretches the slab.
        val density = resources.displayMetrics.density
        val widthPx = (resources.displayMetrics.widthPixels - (SHADE_INSET_DP * density).toInt())
            .coerceIn(1, MAX_HORIZON_WIDTH_PX)
        val heightPx = (widthPx * HORIZON_HEIGHT_DP / HORIZON_WIDTH_DP).toInt().coerceAtLeast(1)
        val ticks = NotificationHorizon.tickFractions(frame.hits, frame.cycleStart, frame.now, minGap = TICK_GAP_PX / widthPx)
        views.setImageViewBitmap(
            R.id.notification_horizon,
            HorizonRenderer.renderScene(widthPx, heightPx, frame.spans, ticks, frame.paused, palette),
        )

        val since = clockTime(frame.cycleStart)
        val pausedText = if (frame.pausedMillis < MINUTE_MILLIS) getString(R.string.enforcement_stat_none) else formatDuration(frame.pausedMillis)
        views.setContentDescription(
            R.id.notification_horizon,
            getString(R.string.enforcement_horizon_description, since, pausedText, frame.reaches),
        )
        views.setTextViewText(R.id.notification_axis_start, since)
        views.setTextViewText(R.id.notification_axis_end, getString(R.string.enforcement_axis_now))

        views.setTextViewText(R.id.notification_reached_value, frame.reaches.toString())
        views.setTextViewText(R.id.notification_paused_value, pausedText)
        views.setTextViewText(R.id.notification_today_value, formatDuration(frame.todayMillis))
        // Labels from this locale-wrapped context: the shade inflates the layout in the system's
        // language, which is not the one the user picked inside the app.
        views.setTextViewText(R.id.notification_reached_label, getString(R.string.enforcement_stat_reached))
        views.setTextViewText(R.id.notification_paused_label, getString(R.string.enforcement_stat_paused))
        views.setTextViewText(R.id.notification_today_label, getString(R.string.enforcement_stat_today))

        return views
    }

    /** A wall-clock time on the phone's 12- or 24-hour clock. */
    private fun clockTime(millis: Long): String = DateFormat.getTimeFormat(this).format(Date(millis))

    /** Whole minutes left, rounded up: "in 1 min" until the very end, never "in 0 min". */
    private fun minutesLeft(expiresAtMillis: Long, now: Long): Int =
        ceil((expiresAtMillis - now).coerceAtLeast(0L).toDouble() / MINUTE_MILLIS).toInt().coerceAtLeast(1)

    // Read straight off PackageManager, the way NotificationBlockListenerService does for the
    // notifications it restores: both run off the main thread and both want the label the user
    // knows the app by. An uninstall between the unlock and this render falls back to the
    // package name, and to no icon at all.
    private fun appLabel(packageName: String): String = runCatching {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString()
    }.getOrDefault(packageName)

    /**
     * Sized explicitly: an adaptive icon's intrinsic size is 108dp at the display's density, which
     * is a few hundred kilobytes of ARGB_8888 posted into a notification once a minute. The icon
     * draws as the full square the app ships, unmasked, matching how the app selector shows it.
     */
    private fun appIcon(packageName: String): Bitmap? {
        val sizePx = (ICON_DP * resources.displayMetrics.density).toInt().coerceAtLeast(1)
        return runCatching {
            packageManager.getApplicationIcon(packageName).toBitmap(sizePx, sizePx)
        }.getOrNull()
    }

    private fun ensureChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.enforcement_notification_channel),
            NotificationManager.IMPORTANCE_MIN,
        ).apply {
            description = getString(R.string.enforcement_notification_channel_description)
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    companion object {
        private const val CHANNEL_ID = "monolith_enforcement"

        /** How long the breach loop waits before re-reading a state that has just run out. */
        private const val SETTLE_MILLIS = 1_000L
        private const val MINUTE_MILLIS = 60_000L

        private const val ICON_DP = 32f
        private const val LARGE_ICON_DP = 40f

        /** The horizon view's shape in the layout (match_parent x 104dp), as the mockup drew it. */
        private const val HORIZON_WIDTH_DP = 328f
        private const val HORIZON_HEIGHT_DP = 104f

        /** The shade's side margins and the card's padding, which the view never gets. */
        private const val SHADE_INSET_DP = 64f

        /**
         * The bitmap rides the binder on every re-post, so it is capped: 600 x 190 ARGB_8888 is
         * about 450 KB. Wider screens scale it up slightly, which the soft scene tolerates.
         */
        private const val MAX_HORIZON_WIDTH_PX = 600

        /** Reaches closer than this many pixels share one tick. */
        private const val TICK_GAP_PX = 6f

        private const val NOTIFICATION_ID = 1001
    }
}
