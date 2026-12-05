package com.monolith.app.domain.model

sealed interface NfcLinkResult {
    data class Success(val link: NfcTagLink) : NfcLinkResult
    data class Failure(val reason: String) : NfcLinkResult

    /** Monolith is active, so the key it is holding cannot be swapped for another one. */
    data object Locked : NfcLinkResult
}

/** What linking a tapped tag came to, and what the screen asks next. */
sealed interface TagLinkOutcome {
    /** Saved. [askYourData]: the tag could carry this phone's code and doesn't yet. */
    data class Linked(val link: NfcTagLink, val askYourData: Boolean) : TagLinkOutcome

    /** It carries another account's code. Nothing saved until the user picks. */
    data class SomeonesData(val canMakeYours: Boolean) : TagLinkOutcome

    /** Asked to carry this phone's code, it had no room: saved as shared, never asked again. */
    data class TooSmall(val link: NfcTagLink) : TagLinkOutcome

    /** Not the tag the action was started for. */
    data object WrongTag : TagLinkOutcome

    /** Monolith is on: tags only change while it's off. */
    data object Locked : TagLinkOutcome

    data object Failed : TagLinkOutcome
}

sealed interface NfcTapResult {
    data class Toggled(val nowActive: Boolean) : NfcTapResult
    data object UnknownTag : NfcTapResult
    data object NoTagLinked : NfcTapResult
}
