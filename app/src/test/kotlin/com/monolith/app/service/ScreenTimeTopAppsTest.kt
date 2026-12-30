package com.monolith.app.service

import com.monolith.app.domain.screentime.AppTime
import com.monolith.app.domain.screentime.ScreenTimeDay
import org.junit.Assert.assertEquals
import org.junit.Test

class ScreenTimeTopAppsTest {
    private fun day(vararg minutes: Int) =
        ScreenTimeDay(apps = minutes.mapIndexed { i, m -> AppTime("app$i", m * 60_000L) })

    @Test fun `three at most`() = assertEquals(listOf("app0", "app1", "app2"), topApps(day(50, 40, 30, 20)).map { it.packageName })

    @Test fun `apps under five minutes are left out`() = assertEquals(listOf("app0", "app1"), topApps(day(50, 5, 4)).map { it.packageName })

    @Test fun `none is fine`() = assertEquals(emptyList<AppTime>(), topApps(day(4, 1)))
}
