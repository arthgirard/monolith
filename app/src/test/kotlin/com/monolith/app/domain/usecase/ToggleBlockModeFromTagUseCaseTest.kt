package com.monolith.app.domain.usecase

import com.monolith.app.domain.model.NfcTagLink
import com.monolith.app.domain.model.TagLinkMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import com.monolith.app.domain.model.NfcTapResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ToggleBlockModeFromTagUseCaseTest {

    private val tag = allocateTag()
    private val code = "a".repeat(43)
    private val smart = NfcTagLink(uid = "tag", mode = TagLinkMode.SMART_NDEF, ndefUri = "monolith://tag/tag", linkedAtMillis = 0L)

    private fun toggle(
        provisioner: FakeTagProvisioner,
        blocks: FakeBlockRepository,
        rescues: FakeRescueRepository = FakeRescueRepository(code = null),
    ): ToggleBlockModeFromTagUseCase {
        val unlocks = FakeAppUnlockRepository()
        return ToggleBlockModeFromTagUseCase(provisioner, blocks, unlocks, EndLockUseCase(blocks, unlocks, rescues))
    }

    @Test
    fun `unlocking with a found tag closes the open rescue`() = runBlocking {
        // Otherwise the phone keeps asking, and a release mailed for this lock ends a later one.
        val blocks = FakeBlockRepository(initiallyActive = true, linkedTag = smart)
        val rescues = FakeRescueRepository(code = "K7QX29MD")

        toggle(FakeTagProvisioner(codeOnTag = null), blocks, rescues)(tag)

        assertEquals(null, rescues.code.value)
    }

    @Test
    fun `a tap records the code the tag carries`() = runBlocking {
        val blocks = FakeBlockRepository(initiallyActive = false, linkedTag = smart)

        toggle(FakeTagProvisioner(codeOnTag = code), blocks)(tag)

        assertEquals(code, blocks.observeLinkedTags().first().singleOrNull()!!.code)
    }

    @Test
    fun `a tap that reads no code keeps the one on record`() = runBlocking {
        // A missed read is not proof the code is gone; it must not raise the Settings row.
        val blocks = FakeBlockRepository(initiallyActive = false, linkedTag = smart.copy(code = code))

        toggle(FakeTagProvisioner(codeOnTag = null), blocks)(tag)

        assertEquals(code, blocks.observeLinkedTags().first().singleOrNull()!!.code)
    }

    @Test
    fun `a UID-only tag is never read for a code`() = runBlocking {
        val uidOnly = NfcTagLink(uid = "tag", mode = TagLinkMode.FALLBACK_UID, linkedAtMillis = 0L, dispatchTech = "NfcA")
        val provisioner = FakeTagProvisioner(codeOnTag = code)

        toggle(provisioner, FakeBlockRepository(initiallyActive = false, linkedTag = uidOnly))(tag)

        assertEquals(0, provisioner.readCount)
    }

    @Test
    fun `any linked tag toggles`() = runBlocking {
        val home = NfcTagLink(uid = "home", mode = TagLinkMode.FALLBACK_UID, linkedAtMillis = 0L, dispatchTech = "NfcA")
        val blocks = FakeBlockRepository(initiallyActive = false, linkedTags = listOf(home, smart))

        val result = toggle(FakeTagProvisioner(id = "tag"), blocks)(tag)

        assertEquals(NfcTapResult.Toggled(nowActive = true), result)
    }

    @Test
    fun `upkeep updates only the tapped tag`() = runBlocking {
        val other = smart.copy(uid = "other", ndefUri = "monolith://tag/other", number = 2)
        val blocks = FakeBlockRepository(initiallyActive = false, linkedTags = listOf(other, smart))

        toggle(FakeTagProvisioner(codeOnTag = code, id = "tag"), blocks)(tag)

        val tags = blocks.observeLinkedTags().first()
        assertEquals(listOf("other", "tag"), tags.map { it.uid })
        assertEquals(null, tags[0].code)
        assertEquals(code, tags[1].code)
    }

    @Test
    fun `a shared tag's code is recorded but it stays shared`() = runBlocking {
        val blocks = FakeBlockRepository(initiallyActive = false, linkedTag = smart)

        toggle(FakeTagProvisioner(codeOnTag = code), blocks)(tag)

        assertFalse(blocks.observeLinkedTags().first().single().carriesYourData)
    }
}
