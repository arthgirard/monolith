package com.monolith.app.service

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * Uploads every few hours while the member is in a group, so a phone left alone keeps its place
 * on the board. LeaderboardSyncer only uploads on a change, and a coroutine delay can't stand in:
 * its clock stops in deep sleep, where an idle phone spends most of its time, and Doze cuts the
 * network besides. WorkManager runs in Doze's maintenance windows and survives reboots, so even
 * a late run lands well inside the board's 48 h window. Linked computers ride along: while the
 * phone is locked in, they stop trusting it 48 h after its last upload too. The same work also
 * runs once as a catch-up (see [catchUp]) when an upload found the phone offline.
 */
class LeaderboardHeartbeatWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Dependencies {
        fun leaderboardSyncer(): LeaderboardSyncer
        fun desktopSyncer(): DesktopSyncer
    }

    override suspend fun doWork(): Result {
        val deps = EntryPointAccessors.fromApplication(applicationContext, Dependencies::class.java)
        val syncer = deps.leaderboardSyncer()
        return try {
            // Both, even when one fails: a board outage must not leave the computers in doubt.
            val board = !syncer.observeJoined().first() || syncer.syncNow()
            val desktop = deps.desktopSyncer().pushNow()
            if (board && desktop) Result.success() else retryOrGiveUp()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Leaderboard heartbeat failed", e)
            retryOrGiveUp()
        }
    }

    // A catch-up that keeps failing online is a refusal, not a lost network: the heartbeat and
    // the next change take over.
    private fun retryOrGiveUp(): Result =
        if (CATCH_UP_TAG in tags && runAttemptCount >= CATCH_UP_MAX_ATTEMPTS) Result.failure() else Result.retry()

    companion object {
        private const val TAG = "LeaderboardHeartbeat"
        private const val WORK_NAME = "leaderboard_heartbeat"
        private const val INTERVAL_HOURS = 6L
        private const val CATCH_UP_WORK_NAME = "leaderboard_catch_up"
        private const val CATCH_UP_TAG = "catch_up"
        private const val CATCH_UP_MAX_ATTEMPTS = 8
        private const val CATCH_UP_BACKOFF_SECONDS = 30L

        private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        /**
         * One upload of the current state as soon as the phone is online. REPLACE: it reads the
         * state when it runs, so only the latest one matters, and its attempts start over.
         */
        fun catchUp(context: Context) {
            val request = OneTimeWorkRequestBuilder<LeaderboardHeartbeatWorker>()
                .setConstraints(online)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, CATCH_UP_BACKOFF_SECONDS, TimeUnit.SECONDS)
                .addTag(CATCH_UP_TAG)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(CATCH_UP_WORK_NAME, ExistingWorkPolicy.REPLACE, request)
        }

        /** Runs the heartbeat while [needed], and stops it otherwise. Both are idempotent. */
        fun apply(context: Context, needed: Boolean) {
            val workManager = WorkManager.getInstance(context)
            if (!needed) {
                workManager.cancelUniqueWork(WORK_NAME)
                return
            }
            val request = PeriodicWorkRequestBuilder<LeaderboardHeartbeatWorker>(INTERVAL_HOURS, TimeUnit.HOURS)
                .setConstraints(online)
                .build()
            // KEEP: a process start must not push back a run that is already due.
            workManager.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
