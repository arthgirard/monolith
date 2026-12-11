package com.monolith.app.service

import android.util.Log
import com.monolith.app.domain.model.LeaderboardError
import com.monolith.app.domain.model.LeaderboardResult
import com.monolith.app.domain.model.unreached
import com.monolith.app.domain.repository.AppRepository
import com.monolith.app.domain.repository.BlockRepository
import com.monolith.app.domain.repository.ComputersRepository
import com.monolith.app.domain.usecase.BuildDesktopRequestUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Tells linked computers about the phone's lock. Idle until a computer is linked; then locking
 * in, unlocking and a bypass go out at once (a computer polls every 30 s, so a late upload is
 * what the person would notice), and a change of blocked apps once things settle. A phone left
 * alone is covered by [LeaderboardHeartbeatWorker], since a computer stops trusting a phone it
 * hasn't heard from in 48 h.
 */
@Singleton
class DesktopSyncer internal constructor(
    private val blockRepository: BlockRepository,
    private val appRepository: AppRepository,
    private val computers: ComputersRepository,
    private val buildRequest: BuildDesktopRequestUseCase,
    private val retry: UploadRetry,
    private val clock: () -> Long,
) {
    @Inject constructor(
        blockRepository: BlockRepository,
        appRepository: AppRepository,
        computers: ComputersRepository,
        buildRequest: BuildDesktopRequestUseCase,
        retry: UploadRetry,
    ) : this(blockRepository, appRepository, computers, buildRequest, retry, System::currentTimeMillis)

    /** Whether anything needs telling, so the heartbeat knows to run. */
    fun observeLinked(): Flow<Boolean> = computers.anyLinked.distinctUntilChanged()

    /** One upload now, for the heartbeat. True when it landed or there was no one to tell. */
    suspend fun pushNow(): Boolean {
        if (!computers.anyLinked.first()) return true
        return when (val result = computers.pushDesktop(buildRequest(clock()))) {
            is LeaderboardResult.Ok -> true
            is LeaderboardResult.Err -> result.error == LeaderboardError.NO_COMPUTERS
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun start(scope: CoroutineScope) {
        val triggers = observeLinked()
            // Linking re-subscribes, and the block state's current value goes out straight away.
            .flatMapLatest { linked -> if (linked) merge(lockChanges(), settledChanges()) else emptyFlow() }
            // This process also hosts enforcement: a failing source must not crash it.
            .catch { Log.w(TAG, "Desktop triggers stopped", it) }
        scope.launch {
            triggers.collectLatest {
                try {
                    val result = computers.pushDesktop(buildRequest(clock()))
                    // Offline: a computer would stay locked until the phone next changes state,
                    // or for good while unlocked (no heartbeat runs then).
                    if (result is LeaderboardResult.Err && result.error.unreached) retry.schedule()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Desktop push failed", e)
                }
            }
        }
    }

    private fun lockChanges(): Flow<Unit> = blockRepository.observeBlockState()
        .map { it.isActive to it.bypassExpiresAtMillis }
        .distinctUntilChanged()
        .map { }

    // drop(1): the current values already went out with the lock state.
    @OptIn(FlowPreview::class)
    private fun settledChanges(): Flow<Unit> = merge(
        appRepository.observeBlockedPackages().distinctUntilChanged().drop(1).map { },
        blockRepository.observeActiveSessionStart().distinctUntilChanged().drop(1).map { },
    ).debounce(DEBOUNCE_MILLIS)

    private companion object {
        const val TAG = "DesktopSyncer"
        const val DEBOUNCE_MILLIS = 5_000L
    }
}
