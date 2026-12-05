package com.monolith.app.data.datastore

import com.monolith.app.domain.model.NfcTagLink
import com.monolith.app.domain.model.TagLinkMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TagListCodecTest {

    private val code = "c".repeat(43)

    @Test
    fun `round trip keeps every field`() {
        val tags = listOf(
            NfcTagLink(
                uid = "A1", mode = TagLinkMode.SMART_NDEF, ndefUri = "monolith://tag/A1", linkedAtMillis = 5L,
                dispatchTech = null, code = code, codeFits = true, number = 1, name = "Home", carriesYourData = true,
            ),
            NfcTagLink(
                uid = "B2", mode = TagLinkMode.FALLBACK_UID, ndefUri = null, linkedAtMillis = 9L,
                dispatchTech = "MifareClassic", code = null, codeFits = false, number = 2, name = null, carriesYourData = false,
            ),
        )

        assertEquals(tags, TagListCodec.decode(TagListCodec.encode(tags)))
    }

    @Test
    fun `bad json decodes to no tags`() {
        assertEquals(emptyList<NfcTagLink>(), TagListCodec.decode("{not json"))
        assertEquals(emptyList<NfcTagLink>(), TagListCodec.decode(null))
    }

    @Test
    fun `legacy tag carrying a code migrates as yours`() {
        val tag = TagListCodec.fromLegacy("A1", TagLinkMode.SMART_NDEF, "monolith://tag/A1", 5L, null, code, true)

        assertTrue(tag.carriesYourData)
        assertEquals(1, tag.number)
        assertEquals(null, tag.name)
        assertEquals(code, tag.code)
    }

    @Test
    fun `legacy tag without a code migrates as shared`() {
        val tag = TagListCodec.fromLegacy("A1", TagLinkMode.SMART_NDEF, "monolith://tag/A1", 5L, null, null, true)

        assertFalse(tag.carriesYourData)
    }

    @Test
    fun `legacy uid tag migrates as shared`() {
        val tag = TagListCodec.fromLegacy("A1", TagLinkMode.FALLBACK_UID, null, 5L, "NfcA", null, true)

        assertFalse(tag.carriesYourData)
        assertEquals("NfcA", tag.dispatchTech)
    }
}
