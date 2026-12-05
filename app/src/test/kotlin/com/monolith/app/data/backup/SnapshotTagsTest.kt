package com.monolith.app.data.backup

import com.monolith.app.domain.model.NfcTagLink
import com.monolith.app.domain.model.TagLinkMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SnapshotTagsTest {

    private fun link(uid: String, number: Int = 1, yours: Boolean = false, code: String? = null) = NfcTagLink(
        uid = uid,
        mode = TagLinkMode.SMART_NDEF,
        ndefUri = "monolith://tag/$uid",
        linkedAtMillis = 7L,
        code = code,
        number = number,
        carriesYourData = yours,
    )

    @Test
    fun `your own tag round trips with its code`() {
        val mine = link("a", yours = true, code = "mine").copy(name = "Desk", dispatchTech = null)
        assertEquals(mine, mine.toBackupEntry().toLink())
    }

    @Test
    fun `someone else's code on a shared tag stays out of the backup`() {
        assertNull(link("b", code = "theirs").toBackupEntry().code)
    }

    @Test
    fun `an unknown mode reads as a UID link`() {
        val entry = link("a").toBackupEntry().copy(mode = "FUTURE")
        assertEquals(TagLinkMode.FALLBACK_UID, entry.toLink().mode)
    }

    @Test
    fun `no tags in the backup restores none`() {
        assertTrue(restoredTags(listOf(link("a")), null).isEmpty())
    }

    @Test
    fun `tags already linked are skipped and taken numbers move`() {
        val local = listOf(link("a", number = 1), link("b", number = 2))
        val backup = listOf(link("a", number = 1), link("c", number = 2), link("d", number = 5), link("c", number = 2))
            .map { it.toBackupEntry() }

        val restored = restoredTags(local, backup)

        assertEquals(listOf("c", "d"), restored.map { it.uid })
        assertEquals(listOf(3, 5), restored.map { it.number })
    }
}
