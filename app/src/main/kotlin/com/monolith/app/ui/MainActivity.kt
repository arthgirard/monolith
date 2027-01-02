package com.monolith.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.monolith.app.nfc.NfcManager
import com.monolith.app.nfc.NfcTagBus
import com.monolith.app.service.BackupScheduler
import com.monolith.app.service.LeaderboardSyncer
import com.monolith.app.ui.navigation.MainTab
import com.monolith.app.ui.navigation.MonolithBottomBar
import com.monolith.app.ui.navigation.MonolithDestination
import com.monolith.app.ui.navigation.MonolithNavHost
import com.monolith.app.ui.navigation.rememberMainPagerState
import com.monolith.app.ui.navigation.showsTabBar
import com.monolith.app.ui.components.glass.LocalHoldNight
import com.monolith.app.ui.components.glass.inkNight
import com.monolith.app.ui.theme.HoldNightWindowBars
import com.monolith.app.ui.theme.MonolithTheme
import com.monolith.app.ui.update.UpdateDialogs
import com.monolith.app.util.AppLocale
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@OptIn(ExperimentalFoundationApi::class)
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var nfcManager: NfcManager
    @Inject lateinit var nfcTagBus: NfcTagBus
    @Inject lateinit var leaderboardSyncer: LeaderboardSyncer
    @Inject lateinit var backupScheduler: BackupScheduler

    private val viewModel: MainViewModel by viewModels()

    // The tab the widget or a notification asked for, consumed once the NavHost exists.
    private val requestedTab = mutableStateOf<MainTab?>(null)

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocale.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        handleIntent(intent)

        setContent {
            MonolithTheme(lockedIn = viewModel.lockedIn.collectAsState().value) {
                // Null while the stored onboarding flag is being read: the NavHost can't change
                // its start destination later, so it waits rather than guessing at onboarding.
                val startDestination by viewModel.startRoute.collectAsState()
                val route = startDestination ?: return@MonolithTheme

                val holdNight = LocalHoldNight.current
                HoldNightWindowBars(night = { holdNight.floatValue }, iconsTurned = { inkNight(it) >= 0.5f })

                val navController = rememberNavController()
                val backStack by navController.currentBackStackEntryAsState()
                val pages = rememberMainPagerState()
                // The tab bar floats over the screens; each tab screen leaves room for it.
                // The theme's own background under the screens, so no transition shows the window's.
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    MonolithNavHost(
                        navController = navController,
                        startDestination = route,
                        pages = pages,
                        requestedTab = requestedTab.value,
                        onRequestedTabShown = { requestedTab.value = null },
                        modifier = Modifier.fillMaxSize(),
                        onOnboardingCompleted = viewModel::markOnboardingCompleted,
                    )
                    if (showsTabBar(backStack?.destination?.route)) {
                        MonolithBottomBar(pages = pages, modifier = Modifier.align(Alignment.BottomCenter))
                    }
                }

                RecheckPermissionsOnResume(navController)

                val updateState by viewModel.updateState.collectAsState()
                UpdateDialogs(
                    state = updateState,
                    onDownload = viewModel::startUpdateDownload,
                    onLater = viewModel::postponeUpdate,
                    onDismiss = viewModel::dismissUpdate,
                    onResume = viewModel::onUpdateResume,
                )

                // Clears whatever sits over the tabs; the pager itself moves to the page. Onboarding
                // owns the back stack until permissions are granted, and neither is worth dropping
                // someone out of the middle of that.
                val request by requestedTab
                LaunchedEffect(request) {
                    if (request == null) return@LaunchedEffect
                    if (route != MonolithDestination.Home.route) {
                        requestedTab.value = null
                        return@LaunchedEffect
                    }
                    val popped = navController.popBackStack(MonolithDestination.Home.route, inclusive = false)
                    if (!popped && navController.currentDestination?.route != MonolithDestination.Home.route) {
                        navController.navigate(MonolithDestination.Home.route) {
                            popUpTo(MonolithDestination.Home.route) { inclusive = false }
                            launchSingleTop = true
                        }
                    }
                }
            }
        }
    }

    /**
     * Android can revoke a permission while Monolith sits in the background -- an accessibility
     * service switched off, notification access pulled. Someone who already finished setup gets
     * the permission step back on their next resume, not the whole tour.
     */
    @Composable
    private fun RecheckPermissionsOnResume(navController: NavHostController) {
        val lifecycleOwner = LocalLifecycleOwner.current
        DisposableEffect(lifecycleOwner, navController) {
            val observer = LifecycleEventObserver { _, event ->
                if (event != Lifecycle.Event.ON_RESUME) return@LifecycleEventObserver
                if (!viewModel.hasCompletedOnboarding()) return@LifecycleEventObserver
                if (viewModel.permissionsGranted()) return@LifecycleEventObserver
                val current = navController.currentDestination?.route
                if (current in SETUP_ROUTES) return@LifecycleEventObserver
                navController.navigate(MonolithDestination.Permissions.route) {
                    popUpTo(navController.graph.id) { inclusive = true }
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        nfcManager.enableForegroundDispatch(this)
        leaderboardSyncer.requestSync()
        backupScheduler.onAppOpen()
        viewModel.checkForUpdateOnOpen()
        viewModel.checkRescueOnOpen()
    }

    override fun onPause() {
        nfcManager.disableForegroundDispatch(this)
        super.onPause()
    }

    private fun handleIntent(intent: Intent) {
        nfcManager.extractTagFromIntent(intent)?.let { nfcTagBus.emit(it) }
        if (intent.action == ACTION_OPEN_TIME_SAVED || intent.getBooleanExtra(EXTRA_OPEN_TIME_SAVED, false)) {
            requestedTab.value = MainTab.PROGRESS
            intent.removeExtra(EXTRA_OPEN_TIME_SAVED)
        } else if (intent.action == ACTION_OPEN_HOME || intent.getBooleanExtra(EXTRA_OPEN_HOME, false)) {
            requestedTab.value = MainTab.HOME
            intent.removeExtra(EXTRA_OPEN_HOME)
        }
    }

    companion object {
        const val ACTION_OPEN_HOME = "com.monolith.app.action.OPEN_HOME"
        const val ACTION_OPEN_TIME_SAVED = "com.monolith.app.action.OPEN_TIME_SAVED"
        const val EXTRA_OPEN_TIME_SAVED = "com.monolith.app.extra.OPEN_TIME_SAVED"
        const val EXTRA_OPEN_HOME = "com.monolith.app.extra.OPEN_HOME"

        /** Screens that already handle missing permissions themselves. */
        private val SETUP_ROUTES = setOf(
            MonolithDestination.Onboarding.route,
            MonolithDestination.OnboardingName.route,
            MonolithDestination.OnboardingAppSelector.route,
            MonolithDestination.OnboardingNfcLink.route,
            MonolithDestination.OnboardingStrictness.route,
            MonolithDestination.OnboardingComplete.route,
            MonolithDestination.Permissions.route,
        )
    }
}
