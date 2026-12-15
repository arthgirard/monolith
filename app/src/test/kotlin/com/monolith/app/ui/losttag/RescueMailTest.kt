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

    @Test
    fun `the mailto carries everything, for mail apps that ignore the extras`() {
        val uri = rescueMail("K7QX29MD", StrictnessLevel.STANDARD, "1.17.0").mailto()

        assertEquals(
            "mailto:arthgira@gmail.com?subject=Lost%20my%20tag%20%C2%B7%20K7QX-29MD" +
                "&body=Hi%2C%20I%20lost%20my%20tag%20and%20can%27t%20turn%20Monolith%20off.%0A%0ACode%3A%20K7QX-29MD%0AMode%3A%20Standard%20%C2%B7%20App%201.17.0",
            uri,
        )
    }
}
