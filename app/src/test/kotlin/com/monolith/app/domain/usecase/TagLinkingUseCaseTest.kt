package com.monolith.app.domain.usecase

import com.monolith.app.domain.model.NfcTagLink
import com.monolith.app.domain.model.TagLinkMode
import com.monolith.app.domain.model.TagLinkOutcome
import com.monolith.app.domain.model.nextTagNumber
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TagLinkingUseCaseTest {

    private val tag = allocateTag()
    private val mine = "m".repeat(43)
    private val theirs = "t".repeat(43)

    private class Harness(
        val provisioner: FakeTagProvisioner = FakeTagProvisioner(),
        active: Boolean = false,
        backupOn: Boolean = true,
        code: String? = "m".repeat(43),
        tags: List<NfcTagLink> = emptyList(),
    ) {
        val blocks = FakeBlockRepository(initiallyActive = active, linkedTags = tags)
        val backup = FakeBackupRepository(enabled = backupOn).apply { localCode = code }
        val linking = TagLinkingUseCase(provisioner, blocks, backup)
        suspend fun tags() = blocks.observeLinkedTags().first()
    }

    @Test
    fun `active monolith refuses every change`() = runBlocking {
        val linked = NfcTagLink(uid = "tag", mode = TagLinkMode.SMART_NDEF, name = "Home")
        val h = Harness(active = true, tags = listOf(linked))

        assertEquals(TagLinkOutcome.Locked, h.linking.add(tag))
        assertEquals(TagLinkOutcome.Locked, h.linking.makeYours(tag))
        assertEquals(TagLinkOutcome.Locked, h.linking.removeYourData(tag, "tag"))
        h.linking.rename("tag", "Desk")
        h.linking.unlink("tag")

        assertEquals(listOf(linked), h.tags())
        assertEquals(0, h.provisioner.provisionCount)
    }

    @Test
    fun `your own tag reads as yours with backup off`() = runBlocking {
        val h = Harness(FakeTagProvisioner(codeOnTag = mine, hasUri = true), backupOn = false)

        val outcome = h.linking.add(tag)

        assertTrue(outcome is TagLinkOutcome.Linked)
        assertTrue(h.tags().single().carriesYourData)
        assertEquals(0, h.provisioner.provisionCount)
    }

    @Test
    fun `unwritable tag links shared without asking`() = runBlocking {
        val h = Harness(FakeTagProvisioner(writable = false))

        val outcome = h.linking.add(tag) as TagLinkOutcome.Linked

        assertFalse(outcome.askYourData)
        assertEquals(TagLinkMode.FALLBACK_UID, h.tags().single().mode)
        assertFalse(h.tags().single().carriesYourData)
    }

    @Test
    fun `tag with this phone's code links as yours`() = runBlocking {
        val h = Harness(FakeTagProvisioner(codeOnTag = mine, hasUri = true))

        val outcome = h.linking.add(tag) as TagLinkOutcome.Linked

        assertFalse(outcome.askYourData)
        assertTrue(h.tags().single().carriesYourData)
        assertEquals(0, h.provisioner.provisionCount)
    }

    @Test
    fun `tag with someone's code saves nothing and asks`() = runBlocking {
        val h = Harness(FakeTagProvisioner(codeOnTag = theirs, hasUri = true))

        assertEquals(TagLinkOutcome.SomeonesData(canMakeYours = true), h.linking.add(tag))

        assertTrue(h.tags().isEmpty())
        assertEquals(0, h.provisioner.provisionCount)
    }

    @Test
    fun `use as shared keeps their code and writes nothing`() = runBlocking {
        val h = Harness(FakeTagProvisioner(codeOnTag = theirs, hasUri = true))
        h.linking.add(tag)

        val outcome = h.linking.useAsShared(tag) as TagLinkOutcome.Linked

        assertFalse(outcome.askYourData)
        assertEquals(theirs, h.tags().single().code)
        assertFalse(h.tags().single().carriesYourData)
        assertEquals(0, h.provisioner.provisionCount)
    }

    @Test
    fun `blank tag links shared and asks when backup is on`() = runBlocking {
        val h = Harness()

        val outcome = h.linking.add(tag) as TagLinkOutcome.Linked

        assertTrue(outcome.askYourData)
        assertEquals(listOf<String?>(null), h.provisioner.provisionedCodes)
        assertFalse(h.tags().single().carriesYourData)
    }

    @Test
    fun `blank tag does not ask with backup off`() = runBlocking {
        val h = Harness(backupOn = false)

        assertFalse((h.linking.add(tag) as TagLinkOutcome.Linked).askYourData)
    }

    @Test
    fun `setup asks even before backup is turned on`() = runBlocking {
        val h = Harness(backupOn = false)

        assertTrue((h.linking.add(tag, newInstall = true) as TagLinkOutcome.Linked).askYourData)
    }

    @Test
    fun `tag with the uri already is not rewritten`() = runBlocking {
        val h = Harness(FakeTagProvisioner(hasUri = true))

        h.linking.add(tag)

        assertEquals(0, h.provisioner.provisionCount)
        assertEquals(1, h.tags().size)
    }

    @Test
    fun `make yours writes over any code`() = runBlocking {
        val h = Harness(FakeTagProvisioner(codeOnTag = theirs, hasUri = true))

        val outcome = h.linking.makeYours(tag) as TagLinkOutcome.Linked

        assertFalse(outcome.askYourData)
        assertEquals(listOf<String?>(mine), h.provisioner.provisionedCodes)
        assertTrue(h.tags().single().carriesYourData)
        assertEquals(mine, h.tags().single().code)
    }

    @Test
    fun `make yours on a small tag says too small and stops asking`() = runBlocking {
        val h = Harness(FakeTagProvisioner(fitsCode = false))

        assertTrue(h.linking.makeYours(tag) is TagLinkOutcome.TooSmall)

        val saved = h.tags().single()
        assertFalse(saved.carriesYourData)
        assertFalse(saved.codeFits)
        assertFalse((h.linking.add(tag) as TagLinkOutcome.Linked).askYourData)
    }

    @Test
    fun `make yours checks it is the tag that was picked`() = runBlocking {
        val h = Harness(FakeTagProvisioner(id = "other"))

        assertEquals(TagLinkOutcome.WrongTag, h.linking.makeYours(tag, expectedUid = "tag"))
        assertEquals(0, h.provisioner.provisionCount)
    }

    @Test
    fun `remove your data writes the uri alone and marks it shared`() = runBlocking {
        val yours = NfcTagLink(uid = "tag", mode = TagLinkMode.SMART_NDEF, ndefUri = "monolith://tag/tag", code = mine, carriesYourData = true, name = "Home")
        val h = Harness(FakeTagProvisioner(codeOnTag = mine, hasUri = true), tags = listOf(yours))

        assertTrue(h.linking.removeYourData(tag, "tag") is TagLinkOutcome.Linked)

        assertEquals(listOf<String?>(null), h.provisioner.provisionedCodes)
        val saved = h.tags().single()
        assertFalse(saved.carriesYourData)
        assertEquals(null, saved.code)
        assertEquals("Home", saved.name)
    }

    @Test
    fun `remove your data refuses another tag`() = runBlocking {
        val h = Harness(FakeTagProvisioner(id = "other"))

        assertEquals(TagLinkOutcome.WrongTag, h.linking.removeYourData(tag, "tag"))
    }

    @Test
    fun `re-adding a linked tag updates it in place`() = runBlocking {
        val existing = NfcTagLink(uid = "tag", mode = TagLinkMode.SMART_NDEF, ndefUri = "monolith://tag/tag", number = 3, name = "Desk", linkedAtMillis = 7L)
        val h = Harness(FakeTagProvisioner(hasUri = true), tags = listOf(existing))

        h.linking.add(tag)

        val saved = h.tags().single()
        assertEquals(3, saved.number)
        assertEquals("Desk", saved.name)
        assertEquals(7L, saved.linkedAtMillis)
    }

    @Test
    fun `new tags take the lowest free number`() {
        val links = listOf(1, 3).map { NfcTagLink(uid = "t$it", mode = TagLinkMode.FALLBACK_UID, number = it) }
        assertEquals(2, nextTagNumber(links))
        assertEquals(1, nextTagNumber(emptyList()))
    }

    @Test
    fun `rename trims and a blank name goes back to the default`() = runBlocking {
        val linked = NfcTagLink(uid = "tag", mode = TagLinkMode.SMART_NDEF, name = "Home")
        val h = Harness(tags = listOf(linked))

        h.linking.rename("tag", "  Desk ")
        assertEquals("Desk", h.tags().single().name)
        h.linking.rename("tag", "   ")
        assertEquals(null, h.tags().single().name)
    }

    @Test
    fun `unlink removes only that tag`() = runBlocking {
        val a = NfcTagLink(uid = "a", mode = TagLinkMode.SMART_NDEF)
        val b = NfcTagLink(uid = "b", mode = TagLinkMode.SMART_NDEF, number = 2)
        val h = Harness(tags = listOf(a, b))

        h.linking.unlink("a")

        assertEquals(listOf(b), h.tags())
    }
}
