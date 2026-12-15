package com.monolith.app.ui.losttag

import com.monolith.app.domain.model.StrictnessLevel
import org.junit.Assert.assertEquals
import org.junit.Test

class RescueMailTest {

    @Test
    fun `codes read in two halves`() {
        assertEquals("K7QX-29MD", formatCode("K7QX29MD"))
    }

    @Test
    fun `the mail is written for them, to the developer, with the code`() {
        val mail = rescueMail("K7QX29MD", StrictnessLevel.ABSOLUTE, "1.17.0")

        assertEquals("arthgira@gmail.com", mail.to)
        assertEquals("Lost my tag · K7QX-29MD", mail.subject)
        assertEquals(
            "Hi, I lost my tag and can't turn Monolith off.\n\nCode: K7QX-29MD\nMode: Absolute · App 1.17.0",
            mail.body,
        )
    }

    @Test
    fun `the mode is named as the app names it`() {
        assertEquals(true, rescueMail("K7QX29MD", StrictnessLevel.STANDARD, "1").body.endsWith("Mode: Standard · App 1"))
    }
}
