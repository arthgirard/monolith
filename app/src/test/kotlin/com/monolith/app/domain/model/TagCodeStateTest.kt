package com.monolith.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TagCodeStateTest {

    private val code = "a".repeat(43)
    private val yours = NfcTagLink(
        uid = "u", mode = TagLinkMode.SMART_NDEF, ndefUri = "monolith://tag/u", linkedAtMillis = 0L,
        code = code, carriesYourData = true,
    )

    @Test
    fun `your tag with this code is current`() {
        assertEquals(TagCodeState.CURRENT, tagCodeState(yours, backupEnabled = true, recoveryCode = code))
    }

    @Test
    fun `your tag with another code is old`() {
        assertEquals(TagCodeState.STALE, tagCodeState(yours.copy(code = "b".repeat(43)), backupEnabled = true, recoveryCode = code))
    }

    @Test
    fun `your tag that lost its code is old`() {
        assertEquals(TagCodeState.STALE, tagCodeState(yours.copy(code = null), backupEnabled = true, recoveryCode = code))
    }

    @Test
    fun `shared tags never show a code state`() {
        val shared = yours.copy(carriesYourData = false, code = "b".repeat(43))
        assertNull(tagCodeState(shared, backupEnabled = true, recoveryCode = code))
    }

    @Test
    fun `no state with backup off`() {
        assertNull(tagCodeState(yours.copy(code = "b".repeat(43)), backupEnabled = false, recoveryCode = code))
    }

    @Test
    fun `no state before the identity has a code`() {
        assertNull(tagCodeState(yours, backupEnabled = true, recoveryCode = null))
    }
}
