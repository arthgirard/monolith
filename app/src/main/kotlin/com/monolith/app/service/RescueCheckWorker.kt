package com.monolith.app.service

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.monolith.app.domain.repository.RescueCheck
import com.monolith.app.domain.usecase.CheckRescueUseCase
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit

/**
 * Asks every 15 minutes, while a rescue code waits on the developer, whether it was released.
 * WorkManager rather than a coroutine for the same reason as [LeaderboardHeartbeatWorker]: a stuck
 * phone sits idle in Doze, and the release has to land without the app being opened.
 */
class RescueCheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Dependencies {
        fun checkRescue(): CheckRescueUseCase
    }

    override suspend fun doWork(): Result {
        val check = EntryPointAccessors.fromApplication(applicationContext, Dependencies::class.java).checkRescue()
        return try {
            if (check(System.currentTimeMillis()) is RescueCheck.Failed) Result.retry() else Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Rescue check failed", e)
            Result.retry()
        }
    }

    companion object {
        private const val TAG = "RescueCheck"
        private const val WORK_NAME = "rescue_check"
        private const val INTERVAL_MINUTES = 15L

        /** Checks while a code is [open], and stops otherwise. Both are idempotent. */
        fun apply(context: Context, open: Boolean) {
            val workManager = WorkManager.getInstance(context)
            if (!open) {
                workManager.cancelUniqueWork(WORK_NAME)
                return
            }
            val request = PeriodicWorkRequestBuilder<RescueCheckWorker>(INTERVAL_MINUTES, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            // KEEP: a process start must not push back a check that is already due.
            workManager.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
