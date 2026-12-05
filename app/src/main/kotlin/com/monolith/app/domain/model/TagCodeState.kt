package com.monolith.app.domain.model

/** Whether a tag this phone wrote its code on still carries the current one. */
enum class TagCodeState { CURRENT, STALE }

/**
 * Null when the question does not apply: a shared tag (its code, if any, is someone else's
 * business), backup off, or an identity without a code yet. Only a tag marked as carrying this
 * phone's data can carry an old code, which happens after a restore from another code, or when
 * another phone made the tag its own.
 */
fun tagCodeState(link: NfcTagLink, backupEnabled: Boolean, recoveryCode: String?): TagCodeState? {
    if (!link.carriesYourData || !backupEnabled || recoveryCode == null) return null
    return if (link.code == recoveryCode) TagCodeState.CURRENT else TagCodeState.STALE
}
