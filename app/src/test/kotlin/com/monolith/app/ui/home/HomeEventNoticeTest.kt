package com.monolith.app.ui.home

import com.monolith.app.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeEventNoticeTest {
    @Test fun actions_that_worked_say_nothing() {
        assertNull(homeEventNotice(HomeEvent.Toggled(nowActive = true)))
        assertNull(homeEventNotice(HomeEvent.Toggled(nowActive = false)))
        assertNull(homeEventNotice(HomeEvent.BypassStarted))
        assertNull(homeEventNotice(HomeEvent.BypassEnded))
        assertNull(homeEventNotice(HomeEvent.Resumed))
    }

    @Test fun a_tap_that_did_nothing_says_why() {
        assertEquals(R.string.snack_tag_unknown, homeEventNotice(HomeEvent.UnknownTag))
        assertEquals(R.string.snack_tag_none_linked, homeEventNotice(HomeEvent.NoTagLinked))
    }
}
