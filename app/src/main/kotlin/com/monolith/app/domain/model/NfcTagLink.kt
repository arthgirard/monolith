package com.monolith.app.domain.model

enum class TagLinkMode {
    /** Tag accepted an NDEF URI write; taps on an uninstalled phone open the download page. */
    SMART_NDEF,

    /** Tag was read-only or unformattable; Monolith fell back to matching its hardware UID. */
    FALLBACK_UID,
}

data class NfcTagLink(
    val uid: String,
    val mode: TagLinkMode,
    val ndefUri: String? = null,
    val linkedAtMillis: Long = System.currentTimeMillis(),
    /**
     * The single NFC technology Monolith listens for in the background so this tag can be
     * recognised by UID, as a simple class name like "MifareClassic". Null for [SMART_NDEF]
     * tags, which carry a monolith:// URI and are matched by that instead.
     *
     * Null means Monolith registers no technology filter at all, so no other app's tag can ever
     * reach it. When a technology is registered it is the narrowest one the tag supports, so an
     * Amiibo listens on MifareUltralight rather than on NfcA, which every sticker in the world
     * also answers to.
     */
    val dispatchTech: String? = null,
    /**
     * The recovery code this tag was last seen carrying, written at link time or read on a tap.
     * Null when it carries none. Only ever set on [TagLinkMode.SMART_NDEF] links.
     */
    val code: String? = null,
    /** False once a write found this tag too small to hold the code alongside its URI. */
    val codeFits: Boolean = true,
    /** Its place among the default names ("Tag", "Tag 2", ...), fixed when it was linked. */
    val number: Int = 1,
    /** What the user called it, or null for its default name. */
    val name: String? = null,
    /**
     * This phone wrote its own recovery code on the tag. Kept apart from [code], which is only
     * what the tag was last seen carrying: a shared tag can carry someone else's code, and only
     * this flag tells that apart from this phone's own tag with an old code.
     */
    val carriesYourData: Boolean = false,
)

/** The lowest default-name number no linked tag holds yet, so "Tag 2" comes back once freed. */
fun nextTagNumber(links: List<NfcTagLink>): Int {
    val taken = links.map { it.number }.toSet()
    return generateSequence(1) { it + 1 }.first { it !in taken }
}

/** [link] as it goes into [links]: an entry already there for its UID keeps its number and name. */
fun placeAmong(link: NfcTagLink, links: List<NfcTagLink>): NfcTagLink {
    val existing = links.firstOrNull { it.uid == link.uid }
        ?: return link.copy(number = nextTagNumber(links), name = null)
    return link.copy(number = existing.number, name = existing.name, linkedAtMillis = existing.linkedAtMillis)
}
