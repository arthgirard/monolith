package com.monolith.app.ui.losttag

import android.content.Intent
import android.net.Uri
import com.monolith.app.domain.model.StrictnessLevel

/** Where a stuck person writes. */
const val SUPPORT_ADDRESS = "arthgira@gmail.com"

/** The email a stuck person sends: written for them, so all they do is press Send. */
data class RescueMail(val to: String, val subject: String, val body: String)

/** A code as it is read and typed: two halves of four. */
fun formatCode(raw: String): String = if (raw.length == 8) "${raw.take(4)}-${raw.drop(4)}" else raw

/** In English whatever the app's language: it is written to the developer, not to the person. */
fun rescueMail(code: String, strictness: StrictnessLevel, versionName: String): RescueMail {
    val shown = formatCode(code)
    val mode = strictness.name.lowercase().replaceFirstChar { it.uppercase() }
    return RescueMail(
        to = SUPPORT_ADDRESS,
        subject = "Lost my tag · $shown",
        body = "Hi, I lost my tag and can't turn Monolith off.\n\nCode: $shown\nMode: $mode · App $versionName",
    )
}

/** Opens a mail app on the written email; only mail apps answer a mailto. */
fun RescueMail.intent(): Intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))
    .putExtra(Intent.EXTRA_EMAIL, arrayOf(to))
    .putExtra(Intent.EXTRA_SUBJECT, subject)
    .putExtra(Intent.EXTRA_TEXT, body)
