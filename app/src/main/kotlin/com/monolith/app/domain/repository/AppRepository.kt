package com.monolith.app.domain.repository

import android.graphics.Bitmap
import com.monolith.app.domain.model.AppInfo
import kotlinx.coroutines.flow.Flow

interface AppRepository {
    /** Snapshot of launchable, non-Monolith apps installed on the device. */
    suspend fun getInstalledApps(): List<AppInfo>

    /** The package names [getInstalledApps] would list, without loading a label or icon for each. */
    suspend fun installedPackages(): Set<String>

    fun observeBlockedPackages(): Flow<Set<String>>

    suspend fun setBlockedPackages(packages: Set<String>)

    /** The device's current default SMS, dialer, and clock/alarm app packages, where resolvable. */
    suspend fun getEssentialPackages(): Set<String>

    /** Map and navigation apps: hours of these are a drive, not a distraction. */
    suspend fun getNavigationPackages(): Set<String>

    /** The launcher-visible label for [packageName], or the package name itself if unresolvable. */
    suspend fun getAppLabel(packageName: String): String

    /**
     * The label for [packageName], or null when this phone has no name for it: not installed
     * here, or an app that declares no label.
     */
    suspend fun findAppLabel(packageName: String): String?

    /** The launcher icon for [packageName] at [sizeDp], or null if the app is no longer installed. */
    suspend fun getAppIcon(packageName: String, sizeDp: Int): Bitmap?
}
