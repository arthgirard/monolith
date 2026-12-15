package com.monolith.app

import android.app.Application
import android.content.Context
import android.content.Intent
import android.util.Log
import com.monolith.app.domain.repository.BlockRepository
import com.monolith.app.domain.repository.RescueRepository
import com.monolith.app.nfc.NfcDispatchGate
import com.monolith.app.service.BackupScheduler
import com.monolith.app.service.DesktopSyncer
import com.monolith.app.service.EnforcementForegroundService
import com.monolith.app.service.LeaderboardHeartbeatWorker
import com.monolith.app.service.LeaderboardSyncer
import com.monolith.app.service.RescueCheckWorker
import com.monolith.app.service.ScheduleTrigger
import com.monolith.app.service.WallClockShift
import com.monolith.app.util.AppLocale
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class MonolithApplication : Application() {

    @Inject lateinit var blockRepository: BlockRepository
    @Inject lateinit var scheduleTrigger: ScheduleTrigger
    @Inject lateinit var nfcDispatchGate: NfcDispatchGate
    @Inject lateinit var leaderboardSyncer: LeaderboardSyncer
    @Inject lateinit var desktopSyncer: DesktopSyncer
    @Inject lateinit var backupScheduler: BackupScheduler
    @Inject lateinit var rescueRepository: RescueRepository

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    // Below API 33 the chosen language has to be applied to each context Monolith owns; here it
    // covers everything holding the application context, which is every injected notifier.
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(AppLocale.wrap(base))
    }

    override fun onCreate() {
        super.onCreate()
        // The baseline a clock set by hand is measured against (see ScheduleRearmReceiver).
        WallClockShift.mark()
        // Reconciled here, not just at the toggle call sites, so a process that gets killed and
        // later revived (by the OS, or by the accessibility service needing to deliver an event)
        // while Monolith was still active starts the foreground service right back up instead of
        // running unprotected until the next explicit toggle.
        blockRepository.observeBlockState()
            .map { it.isActive }
            .distinctUntilChanged()
            .onEach { isActive ->
                if (!isActive) return@onEach
                val intent = Intent(this, EnforcementForegroundService::class.java)
                // Android 12+ refuses a foreground-service start from the background unless the
                // app has an exemption. The paths that matter here do have one -- an exact alarm
                // firing, a BOOT_COMPLETED receiver -- but a timezone change or a plain
                // background process revival doesn't, and an uncaught
                // ForegroundServiceStartNotAllowedException there would take the process down
                // during the very activation it was meant to protect. Enforcement itself doesn't
                // depend on this service; it only keeps the process warm, and the next reconcile
                // from the foreground picks it back up.
                runCatching { startForegroundService(intent) }
            }
            .launchIn(appScope)

        // Narrow Monolith's share of the phone's NFC traffic to whatever the linked tag
        // actually needs. Component state is persistent, so this is only a self-heal: it matters
        // after a restore onto a fresh install, where the tag is in DataStore but the manifest
        // aliases are back at their defaults.
        blockRepository.observeLinkedTags()
            .distinctUntilChanged()
            .onEach { nfcDispatchGate.apply(it) }
            .launchIn(appScope)

        // Belt and braces for the schedule alarm. ScheduleRearmReceiver handles the normal cases,
        // but OEM battery managers are known to swallow boot broadcasts, and a fresh install has
        // never received one at all. Both calls are idempotent -- the last-handled watermark stops
        // a fire being replayed, and re-arming replaces the pending alarm rather than stacking.
        appScope.launch { scheduleTrigger.reconcile() }

        // Idle until a group is joined; opt-in means no network calls before that.
        leaderboardSyncer.start(appScope)
        // Idle until a computer is linked.
        desktopSyncer.start(appScope)
        // The heartbeat keeps the board and, while locked in, linked computers sure of the phone.
        combine(
            leaderboardSyncer.observeJoined(),
            desktopSyncer.observeLinked(),
            blockRepository.observeBlockState().map { it.isActive }.distinctUntilChanged(),
        ) { joined, linked, active -> joined || (linked && active) }
            .distinctUntilChanged()
            .onEach { LeaderboardHeartbeatWorker.apply(this, it) }
            // This process also hosts enforcement: an unreadable identity must not crash it.
            .catch { Log.w("MonolithApplication", "Heartbeat scheduling stopped", it) }
            .launchIn(appScope)

        // Idle until backup is turned on.
        backupScheduler.start(appScope)

        // Idle until a lost tag sends a code to the developer; checks until it is released.
        rescueRepository.code.map { it != null }
            .distinctUntilChanged()
            .onEach { RescueCheckWorker.apply(this, it) }
            .catch { Log.w("MonolithApplication", "Rescue check scheduling stopped", it) }
            .launchIn(appScope)
        // Locking in again ends what Home says about a release.
        blockRepository.observeBlockState().map { it.isActive }
            .distinctUntilChanged()
            .filter { it }
            .onEach { rescueRepository.clearReleased() }
            .catch { Log.w("MonolithApplication", "Release notice stopped", it) }
            .launchIn(appScope)
    }
}
