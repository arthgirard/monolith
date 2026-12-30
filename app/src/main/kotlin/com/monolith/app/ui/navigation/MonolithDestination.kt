package com.monolith.app.ui.navigation

import com.monolith.app.ui.nfclink.NfcLinkPurpose

sealed class MonolithDestination(val route: String) {
    data object Onboarding : MonolithDestination("onboarding")
    data object OnboardingName : MonolithDestination("onboarding_name")
    data object OnboardingAppSelector : MonolithDestination("onboarding_app_selector")
    data object OnboardingNfcLink : MonolithDestination("onboarding_nfc_link")
    data object OnboardingStrictness : MonolithDestination("onboarding_strictness")
    data object OnboardingComplete : MonolithDestination("onboarding_complete")

    /** Permission step on its own, for installs that finished setup and later lost a permission. */
    data object Permissions : MonolithDestination("permissions")
    data object Home : MonolithDestination("home")
    data object AppSelector : MonolithDestination("app_selector")
    data object ImportantPeople : MonolithDestination("important_people")
    data object NfcLink : MonolithDestination("nfc_link?purpose={purpose}&uid={uid}") {
        /** Adding a tag, or acting on the linked tag [uid]. */
        fun to(purpose: NfcLinkPurpose = NfcLinkPurpose.ADD, uid: String? = null): String =
            "nfc_link?purpose=${purpose.name}" + (uid?.let { "&uid=$it" } ?: "")
    }
    data object Tags : MonolithDestination("tags")
    /** Pages of [Home] now; the routes stay for stacks saved before that. */
    data object TimeSaved : MonolithDestination("time_saved")
    data object Friends : MonolithDestination("friends")
    data object FriendApps : MonolithDestination("friend_apps")
    data object Schedules : MonolithDestination("schedules")
    data object ScreenTime : MonolithDestination("screen_time")
    data object Settings : MonolithDestination("settings")
    data object Strictness : MonolithDestination("strictness")
    data object Computers : MonolithDestination("computers")
    data object ComputerDetail : MonolithDestination("computer/{id}") {
        fun to(id: String): String = "computer/$id"
    }
    data object LinkComputer : MonolithDestination("link_computer")
    data object InstallForGood : MonolithDestination("install_for_good")
    data object LostTag : MonolithDestination("lost_tag")
    data object SafeMode : MonolithDestination("safe_mode")
}
