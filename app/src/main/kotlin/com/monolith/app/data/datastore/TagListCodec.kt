package com.monolith.app.data.datastore

import com.monolith.app.domain.model.NfcTagLink
import com.monolith.app.domain.model.TagLinkMode
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** The linked tags as one JSON preference, and the move from the single tag stored before. */
internal object TagListCodec {

    private val json = Json { ignoreUnknownKeys = true }

    fun encode(tags: List<NfcTagLink>): String = json.encodeToString(tags.map(::toDto))

    fun decode(raw: String?): List<NfcTagLink> {
        if (raw == null) return emptyList()
        return runCatching { json.decodeFromString<List<LinkedTagDto>>(raw) }
            .getOrDefault(emptyList())
            .map(::fromDto)
    }

    /**
     * The single tag stored before tags were a list. Linking wrote the phone's own code on every
     * writable tag then, so a code on it is taken as this phone's; if it has changed since, the
     * list shows the tag's code as old and offers to write the current one.
     */
    fun fromLegacy(
        uid: String,
        mode: TagLinkMode,
        ndefUri: String?,
        linkedAtMillis: Long,
        dispatchTech: String?,
        code: String?,
        codeFits: Boolean,
    ) = NfcTagLink(
        uid = uid,
        mode = mode,
        ndefUri = ndefUri,
        linkedAtMillis = linkedAtMillis,
        dispatchTech = dispatchTech,
        code = code,
        codeFits = codeFits,
        number = 1,
        name = null,
        carriesYourData = mode == TagLinkMode.SMART_NDEF && code != null,
    )

    private fun toDto(link: NfcTagLink) = LinkedTagDto(
        uid = link.uid,
        mode = link.mode.name,
        ndefUri = link.ndefUri,
        linkedAt = link.linkedAtMillis,
        dispatchTech = link.dispatchTech,
        code = link.code,
        codeFits = link.codeFits,
        number = link.number,
        name = link.name,
        yours = link.carriesYourData,
    )

    private fun fromDto(dto: LinkedTagDto) = NfcTagLink(
        uid = dto.uid,
        mode = runCatching { TagLinkMode.valueOf(dto.mode) }.getOrDefault(TagLinkMode.FALLBACK_UID),
        ndefUri = dto.ndefUri,
        linkedAtMillis = dto.linkedAt,
        dispatchTech = dto.dispatchTech,
        code = dto.code,
        codeFits = dto.codeFits,
        number = dto.number,
        name = dto.name,
        carriesYourData = dto.yours,
    )
}

@Serializable
private data class LinkedTagDto(
    val uid: String,
    val mode: String,
    val ndefUri: String? = null,
    val linkedAt: Long,
    val dispatchTech: String? = null,
    val code: String? = null,
    val codeFits: Boolean = true,
    val number: Int = 1,
    val name: String? = null,
    val yours: Boolean = false,
)
