package com.monolith.app.data.backup

import com.monolith.app.domain.model.NfcTagLink
import com.monolith.app.domain.model.TagLinkMode
import com.monolith.app.domain.model.nextTagNumber

/** [link] as the backup keeps it: someone else's code on a shared tag stays out. */
fun NfcTagLink.toBackupEntry() = BackupSnapshot.TagEntry(
    uid = uid,
    mode = mode.name,
    ndefUri = ndefUri,
    linkedAt = linkedAtMillis,
    dispatchTech = dispatchTech,
    code = code.takeIf { carriesYourData },
    codeFits = codeFits,
    number = number,
    name = name,
    yours = carriesYourData,
)

fun BackupSnapshot.TagEntry.toLink() = NfcTagLink(
    uid = uid,
    mode = runCatching { TagLinkMode.valueOf(mode) }.getOrDefault(TagLinkMode.FALLBACK_UID),
    ndefUri = ndefUri,
    linkedAtMillis = linkedAt,
    dispatchTech = dispatchTech,
    code = code.takeIf { yours },
    codeFits = codeFits,
    number = number,
    name = name,
    carriesYourData = yours,
)

/**
 * The tags a restore adds to [local]: the backup's ones this phone doesn't answer to yet. A tag
 * already here stays as it is, since this phone saw it last. Each keeps its default-name number
 * unless a tag here holds it already, so "Tag 2" doesn't turn up twice.
 */
fun restoredTags(local: List<NfcTagLink>, backup: List<BackupSnapshot.TagEntry>?): List<NfcTagLink> {
    if (backup == null) return emptyList()
    val added = mutableListOf<NfcTagLink>()
    for (entry in backup) {
        if (local.any { it.uid == entry.uid } || added.any { it.uid == entry.uid }) continue
        val taken = local + added
        val link = entry.toLink()
        added += if (taken.any { it.number == link.number }) link.copy(number = nextTagNumber(taken)) else link
    }
    return added
}
