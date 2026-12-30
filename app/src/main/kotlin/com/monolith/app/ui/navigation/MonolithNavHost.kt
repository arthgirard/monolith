package com.monolith.app.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.monolith.app.R
import com.monolith.app.ui.alerts.AlertsScreen
import com.monolith.app.ui.appselector.AppSelectorScreen
import com.monolith.app.ui.computers.ComputerDetailScreen
import com.monolith.app.ui.computers.ComputersScreen
import com.monolith.app.ui.computers.InstallForGoodScreen
import com.monolith.app.ui.computers.LinkComputerScreen
import com.monolith.app.ui.importantpeople.ImportantPeopleScreen
import com.monolith.app.ui.losttag.LostTagScreen
import com.monolith.app.ui.losttag.SafeModeScreen
import com.monolith.app.ui.nfclink.NfcLinkPurpose
import com.monolith.app.ui.nfclink.NfcLinkScreen
import com.monolith.app.ui.tags.TagListScreen
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.monolith.app.ui.onboarding.NameScreen
import com.monolith.app.ui.onboarding.OnboardingCompleteScreen
import com.monolith.app.ui.onboarding.OnboardingScreen
import com.monolith.app.ui.schedule.ScheduleScreen
import com.monolith.app.ui.settings.SettingsScreen
import com.monolith.app.ui.strictness.StrictnessScreen
import com.monolith.app.ui.friends.BlockedAppsScreen

private const val TRANSITION_DURATION_MILLIS = 300

/** Tag, name, apps, strictness. The permission step before them is not counted. */
private const val ONBOARDING_STEPS = 4

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MonolithNavHost(
    navController: NavHostController,
    startDestination: String,
    pages: PagerState,
    requestedTab: MainTab?,
    onRequestedTabShown: () -> Unit,
    modifier: Modifier = Modifier,
    onOnboardingCompleted: () -> Unit = {},
) {
    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier,
        enterTransition = { fadeIn(tween(TRANSITION_DURATION_MILLIS)) },
        exitTransition = { fadeOut(tween(TRANSITION_DURATION_MILLIS)) },
        popEnterTransition = { fadeIn(tween(TRANSITION_DURATION_MILLIS)) },
        popExitTransition = { fadeOut(tween(TRANSITION_DURATION_MILLIS)) },
    ) {
        composable(MonolithDestination.Onboarding.route) {
            OnboardingScreen(
                onFinished = {
                    navController.navigate(MonolithDestination.OnboardingNfcLink.route)
                },
            )
        }
        composable(MonolithDestination.OnboardingName.route) {
            NameScreen(
                onBack = { navController.popBackStack() },
                onContinue = { navController.navigate(MonolithDestination.OnboardingAppSelector.route) },
                onboardingStep = 2 to ONBOARDING_STEPS,
            )
        }
        composable(MonolithDestination.OnboardingAppSelector.route) {
            AppSelectorScreen(
                onBack = { navController.popBackStack() },
                onContinue = { navController.navigate(MonolithDestination.OnboardingStrictness.route) },
                onboardingStep = 3 to ONBOARDING_STEPS,
                onboardingSubtitle = stringResource(R.string.onboarding_select_apps_subtitle),
            )
        }
        composable(MonolithDestination.OnboardingNfcLink.route) {
            NfcLinkScreen(
                onBack = { navController.popBackStack() },
                onboardingStep = 1 to ONBOARDING_STEPS,
                onboardingSubtitle = stringResource(R.string.onboarding_link_tag_subtitle),
                // First, so a tag from an earlier install can bring everything back before any of
                // it is set up by hand. Skipping still walks through the strictness step later,
                // which shows the levels and lets only Standard be picked until a tag exists.
                onSkip = { navController.navigate(MonolithDestination.OnboardingName.route) },
                onLinked = { navController.navigate(MonolithDestination.OnboardingName.route) },
                offersRestore = true,
                onRestored = { navController.navigate(MonolithDestination.OnboardingComplete.route) },
            )
        }
        composable(MonolithDestination.OnboardingStrictness.route) {
            StrictnessScreen(
                onBack = { navController.popBackStack() },
                onboardingStep = 4 to ONBOARDING_STEPS,
                onContinue = { navController.navigate(MonolithDestination.OnboardingComplete.route) },
            )
        }
        composable(MonolithDestination.Permissions.route) {
            OnboardingScreen(
                recovery = true,
                onFinished = {
                    navController.navigate(MonolithDestination.Home.route) {
                        popUpTo(MonolithDestination.Permissions.route) { inclusive = true }
                    }
                },
            )
        }
        composable(MonolithDestination.OnboardingComplete.route) {
            OnboardingCompleteScreen(
                onFinished = {
                    onOnboardingCompleted()
                    navController.navigate(MonolithDestination.Home.route) {
                        popUpTo(MonolithDestination.Onboarding.route) { inclusive = true }
                    }
                },
            )
        }
        composable(MonolithDestination.Home.route) {
            MainPager(
                state = pages,
                requested = requestedTab,
                onRequestShown = onRequestedTabShown,
                onLinkTag = { navController.navigate(MonolithDestination.NfcLink.to()) },
                onOpenSettings = { navController.navigate(MonolithDestination.Settings.route) },
                onOpenComputers = { navController.navigate(MonolithDestination.Computers.route) },
                onOpenFriendApps = { navController.navigate(MonolithDestination.FriendApps.route) },
            )
        }
        composable(MonolithDestination.AppSelector.route) {
            AppSelectorScreen(onBack = { navController.popBackStack() })
        }
        composable(MonolithDestination.ImportantPeople.route) {
            ImportantPeopleScreen(onBack = { navController.popBackStack() })
        }
        composable(
            MonolithDestination.NfcLink.route,
            arguments = listOf(
                navArgument("purpose") { type = NavType.StringType; defaultValue = NfcLinkPurpose.ADD.name },
                navArgument("uid") { type = NavType.StringType; nullable = true; defaultValue = null },
            ),
        ) { entry ->
            NfcLinkScreen(
                onBack = { navController.popBackStack() },
                purpose = entry.arguments?.getString("purpose")
                    ?.let { runCatching { NfcLinkPurpose.valueOf(it) }.getOrNull() } ?: NfcLinkPurpose.ADD,
                tagUid = entry.arguments?.getString("uid"),
            )
        }
        // Progress and Friends were screens of their own before they became pages of Home. Android
        // may still hand back a stack saved by that version, which would crash on a missing route.
        listOf(MonolithDestination.TimeSaved, MonolithDestination.Friends).forEach { old ->
            composable(old.route) {
                LaunchedEffect(Unit) { navController.popBackStack(MonolithDestination.Home.route, inclusive = false) }
            }
        }
        composable(MonolithDestination.FriendApps.route) { entry ->
            // The board's view model, so the page shows the row that was tapped.
            val tabsEntry = remember(entry) { navController.getBackStackEntry(MonolithDestination.Home.route) }
            BlockedAppsScreen(onBack = { navController.popBackStack() }, viewModel = hiltViewModel(tabsEntry))
        }
        composable(MonolithDestination.Schedules.route) {
            ScheduleScreen(onBack = { navController.popBackStack() })
        }
        composable(MonolithDestination.Alerts.route) {
            AlertsScreen(
                onBack = { navController.popBackStack() },
                onOpenApps = { navController.navigate(MonolithDestination.AppSelector.route) },
            )
        }
        composable(MonolithDestination.Settings.route) {
            SettingsScreen(
                onBack = { navController.popBackStack() },
                onEditStrictness = { navController.navigate(MonolithDestination.Strictness.route) },
                onOpenTags = { navController.navigate(MonolithDestination.Tags.route) },
                onOpenApps = { navController.navigate(MonolithDestination.AppSelector.route) },
                onOpenPeople = { navController.navigate(MonolithDestination.ImportantPeople.route) },
                onOpenSchedules = { navController.navigate(MonolithDestination.Schedules.route) },
                onOpenAlerts = { navController.navigate(MonolithDestination.Alerts.route) },
                onOpenComputers = { navController.navigate(MonolithDestination.Computers.route) },
                onOpenLostTag = { navController.navigate(MonolithDestination.LostTag.route) },
            )
        }
        composable(MonolithDestination.LostTag.route) {
            LostTagScreen(
                onBack = { navController.popBackStack() },
                onOpenSafeMode = { navController.navigate(MonolithDestination.SafeMode.route) },
            )
        }
        composable(MonolithDestination.SafeMode.route) {
            SafeModeScreen(onBack = { navController.popBackStack() })
        }
        composable(MonolithDestination.Computers.route) {
            ComputersScreen(
                onBack = { navController.popBackStack() },
                onOpenComputer = { navController.navigate(MonolithDestination.ComputerDetail.to(it)) },
                onLink = { navController.navigate(MonolithDestination.LinkComputer.route) },
                onInstallForGood = { navController.navigate(MonolithDestination.InstallForGood.route) },
            )
        }
        composable(
            MonolithDestination.ComputerDetail.route,
            arguments = listOf(navArgument("id") { type = NavType.StringType }),
        ) { entry ->
            ComputerDetailScreen(
                id = entry.arguments?.getString("id").orEmpty(),
                onBack = { navController.popBackStack() },
            )
        }
        composable(MonolithDestination.LinkComputer.route) {
            LinkComputerScreen(onBack = { navController.popBackStack() })
        }
        composable(MonolithDestination.InstallForGood.route) {
            InstallForGoodScreen(onBack = { navController.popBackStack() })
        }
        composable(MonolithDestination.Tags.route) {
            TagListScreen(
                onBack = { navController.popBackStack() },
                onLink = { purpose, uid -> navController.navigate(MonolithDestination.NfcLink.to(purpose, uid)) },
            )
        }
        composable(MonolithDestination.Strictness.route) {
            StrictnessScreen(onBack = { navController.popBackStack() })
        }
    }
}
