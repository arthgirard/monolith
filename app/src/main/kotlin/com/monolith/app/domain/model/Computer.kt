package com.monolith.app.domain.model

/**
 * A computer linked to this phone through the browser extension. [quiet] is the server's call:
 * it stopped checking in while locked in, without saying it was going to sleep. [removedAt] is
 * set once the extension was uninstalled there; the row stays until the phone unlinks it.
 */
data class Computer(
    val id: String,
    val name: String,
    val lastSeenAt: Long,
    val asleepAt: Long?,
    val removedAt: Long?,
    val forced: Boolean,
    val quiet: Boolean,
)
