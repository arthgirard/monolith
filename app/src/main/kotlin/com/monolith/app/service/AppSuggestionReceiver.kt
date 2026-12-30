package com.monolith.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.monolith.app.domain.repository.AppRepository
import com.monolith.app.domain.usecase.SaveBlockedAppsUseCase
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * The two answers to a suggested app. Unexported for the same reason as [ResumeBlockingReceiver]:
 * only Monolith's own PendingIntent should be able to change what is blocked.
 */
@AndroidEntryPoint
class AppSuggestionReceiver : BroadcastReceiver() {

    @Inject lateinit var apps: AppRepository
    @Inject lateinit var saveBlockedApps: SaveBlockedAppsUseCase
    @Inject lateinit var notifier: AppSuggestionNotifier

    override fun onReceive(context: Context, intent: Intent) {
        val packageName = intent.getStringExtra(EXTRA_PACKAGE)
        if (intent.action != ACTION_BLOCK || packageName == null) {
            // It was noted as asked about when the question went out, so there is nothing to store.
            notifier.cancel()
            return
        }
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                // Only ever adds, so it goes through with Monolith on too.
                saveBlockedApps(apps.observeBlockedPackages().first() + packageName)
                    .onSuccess { notifier.confirmBlocked(packageName) }
                    .onFailure { notifier.cancel() }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_BLOCK = "com.monolith.app.action.BLOCK_SUGGESTED_APP"
        const val ACTION_DISMISS = "com.monolith.app.action.DISMISS_SUGGESTED_APP"
        const val EXTRA_PACKAGE = "package"
    }
}
