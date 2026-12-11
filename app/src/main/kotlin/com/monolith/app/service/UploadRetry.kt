package com.monolith.app.service

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent

/**
 * Sends the board and linked computers the phone's state again once it is back online, for an
 * upload that could not reach the server. Without it an unlock made offline would wait for the
 * next heartbeat, hours away, or never come while only a computer is linked.
 */
fun interface UploadRetry {
    fun schedule()
}

@Module
@InstallIn(SingletonComponent::class)
object UploadRetryModule {
    @Provides
    fun provideUploadRetry(@ApplicationContext context: Context): UploadRetry =
        UploadRetry { LeaderboardHeartbeatWorker.catchUp(context) }
}
