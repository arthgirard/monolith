package com.monolith.app.domain.usecase

import android.nfc.Tag
import com.monolith.app.domain.model.NfcLinkResult
import com.monolith.app.domain.model.NfcTagLink
import com.monolith.app.domain.model.TagLinkMode
import com.monolith.app.domain.repository.TagFacts
import com.monolith.app.domain.repository.TagProvisioner

/**
 * A tag that behaves like a real one: [writable] says whether anything can be written, [hasUri]
 * whether it already carries Monolith's link, [codeOnTag] the code it carries, [fitsCode] whether
 * a code fits beside the link. Writes update [codeOnTag] and [hasUri] the way a real write would.
 */
class FakeTagProvisioner(
    var codeOnTag: String? = null,
    var id: String = "tag",
    var writable: Boolean = true,
    var hasUri: Boolean = false,
    var fitsCode: Boolean = true,
) : TagProvisioner {
    val provisionedCodes = mutableListOf<String?>()
    val provisionCount get() = provisionedCodes.size
    var readCount = 0
        private set

    override suspend fun provisionTag(tag: Tag, code: String?): NfcLinkResult {
        provisionedCodes += code
        if (!writable) return NfcLinkResult.Success(NfcTagLink(uid = id, mode = TagLinkMode.FALLBACK_UID, linkedAtMillis = 0L, dispatchTech = "NfcA"))
        val written = code?.takeIf { fitsCode }
        codeOnTag = written
        hasUri = true
        return NfcLinkResult.Success(
            NfcTagLink(
                uid = id,
                mode = TagLinkMode.SMART_NDEF,
                ndefUri = "monolith://tag/$id",
                linkedAtMillis = 0L,
                code = written,
                codeFits = code == null || fitsCode,
            ),
        )
    }

    override fun identifyTag(tag: Tag): String = id

    override fun dispatchTechFor(tag: Tag): String? = null

    override fun readCode(tag: Tag): String? {
        readCount++
        return codeOnTag
    }

    override fun inspect(tag: Tag) = TagFacts(uid = id, writable = writable, hasMonolithUri = hasUri, code = codeOnTag)

    override fun existingLink(tag: Tag, code: String?) = NfcTagLink(
        uid = id,
        mode = TagLinkMode.SMART_NDEF,
        ndefUri = "monolith://tag/$id",
        linkedAtMillis = 0L,
        code = code,
    )
}

fun allocateTag(): Tag {
    val unsafeField = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe")
    unsafeField.isAccessible = true
    val unsafe = unsafeField.get(null)
    val allocate = unsafe.javaClass.getMethod("allocateInstance", Class::class.java)
    return allocate.invoke(unsafe, Tag::class.java) as Tag
}
