package com.monolith.app.ui.components

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/** The launcher's layers draw the same mark as the app, clear of every launcher mask. */
class LauncherIconTest {
    private fun parse(name: String): Element =
        DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File("src/main/res/drawable/$name.xml")).documentElement

    private fun Element.first(tag: String) = getElementsByTagName(tag).item(0) as Element
    private fun Element.number(name: String) = getAttribute("android:$name").toFloat()

    @Test fun both_layers_draw_cut() {
        for (name in listOf("ic_launcher_foreground", "ic_launcher_monochrome", "ic_monolith_mark")) {
            val paths = parse(name).getElementsByTagName("path")
            assertEquals(name, 1, paths.length)
            assertEquals(name, "M0,0 H34 V46 H26 V16 H21 V46 H13 V16 H8 V46 H0 Z", (paths.item(0) as Element).getAttribute("android:pathData"))
        }
    }

    @Test fun the_slab_is_centred_inside_the_safe_circle() {
        for (name in listOf("ic_launcher_foreground", "ic_launcher_monochrome")) {
            val group = parse(name).first("group")
            val left = group.number("translateX")
            val top = group.number("translateY")
            val right = left + 34f * group.number("scaleX")
            val bottom = top + 46f * group.number("scaleY")
            assertEquals(name, 54f, (left + right) / 2f, 0.05f)
            assertEquals(name, 54f, (top + bottom) / 2f, 0.05f)
            assertTrue(name, hypot(right - 54f, bottom - 54f) < 30f)
        }
    }
}
