package com.monolith.app.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Monolith's own icons, "Groove": drawn by the mark's rules, so they read as grooves cut into the
 * stone rather than as stock glyphs. A 24 grid, one 2-unit line with square ends and mitred
 * corners, only straight and 45° lines, no curves and no fills.
 *
 * Each icon is one stroked path, so `Icon(tint = ...)` colours it like any Material icon, alpha
 * included. Directional ones mirror in right-to-left layouts, as the AutoMirrored icons did.
 */
object MonolithIcons {
    /**
     * A cog: eight flat teeth, their sides on the grid's own eight directions, round a square hub.
     * Flat, because teeth that come to a point read as a sun.
     */
    val Settings by groove(
        "Settings",
        P(
            "M10 5.4L10 2L14 2L14 5.4L15.25 5.92L17.66 3.51L20.49 6.34L18.08 8.75" +
                "L18.6 10L22 10L22 14L18.6 14L18.08 15.25L20.49 17.66L17.66 20.49L15.25 18.08" +
                "L14 18.6L14 22L10 22L10 18.6L8.75 18.08L6.34 20.49L3.51 17.66L5.92 15.25" +
                "L5.4 14L2 14L2 10L5.4 10L5.92 8.75L3.51 6.34L6.34 3.51L8.75 5.92Z",
        ),
        R(10, 10, 4, 4),
    )
    val Tune by groove("Tune", P("M3 8H12M20 8H21M3 16H5M13 16H21"), R(13, 5, 6, 6), R(6, 13, 6, 6))
    val Apps by groove("Apps", R(4, 4, 6, 6), R(14, 4, 6, 6), R(4, 14, 6, 6), R(14, 14, 6, 6))

    /** More of the same, in one: three squares in a row. */
    val More by groove("More", R(3, 10, 4, 4), R(10, 10, 4, 4), R(17, 10, 4, 4))
    val People by groove("People", R(4, 5, 5, 5), R(15, 5, 5, 5), P("M3 20V14H10V20M14 20V14H21V20"))
    val Person by groove("Person", R(9, 4, 6, 6), P("M5 20V14H19V20"))
    val Schedule by groove("Schedule", R(3, 3, 18, 18), P("M12 7V12H16"))
    val Lock by groove("Lock", P("M8 10V5H16V10"), R(5, 10, 14, 11), P("M12 14V17"))
    val Unlock by groove("Unlock", P("M8 10V5H16V7"), R(5, 10, 14, 11), P("M12 14V17"))

    /** The tag: square waves spreading from a small square, read as contactless. */
    val Tag by groove("Tag", R(4, 16, 4, 4), P("M4 11H13V20M4 6H18V20"))
    val Computer by groove("Computer", R(3, 4, 18, 12), P("M12 16V20M8 20H16"))
    val Backup by groove("Backup", P("M12 15V4M7 9L12 4L17 9M3 15V21H21V15"))
    val Key by groove("Key", R(3, 8, 8, 8), P("M12 12H21M17 12V16M21 12V15"))
    val Restore by groove("Restore", P("M9 4L4 9L9 14M5 9H18V20H8"))
    val Language by groove("Language", R(3, 3, 18, 18), R(8, 3, 8, 18), P("M3 12H21"))
    val Update by groove("Update", P("M12 3V12M7 8L12 13L17 8M3 15V21H21V15"))
    val Shield by groove("Shield", P("M4 4H20V13L12 21L4 13ZM12 4V21"))

    /** Screen time: a phone with the day's bars standing in it. */
    val ScreenTime by groove("ScreenTime", R(6, 2, 12, 20), P("M10 17V14M14 17V8"))
    val SafeMode by groove("SafeMode", R(6, 2, 12, 20), P("M9 8H15V12L12 15L9 12Z"))
    val Mail by groove("Mail", R(3, 5, 18, 14), P("M3 5L12 14L21 5"))
    /** A life ring, by the grooves' rules: an octagon round a square, held by four bands. */
    val LifeRing by groove("LifeRing", P("M8 3H16L21 8V16L16 21H8L3 16V8Z"), R(9, 9, 6, 6), P("M9 9L5.5 5.5M15 9L18.5 5.5M9 15L5.5 18.5M15 15L18.5 18.5"))

    /** A stone on the ground, for its colour. */
    val Stone by groove("Stone", P("M8 20V3H16V20M12 8V20M3 20H21"))

    /** No tag linked: two halves of a link, apart, struck through. */
    val Unlink by groove("Unlink", P("M9 7H3V17H9M15 7H21V17H15M4 4L20 20"))

    val Add by groove("Add", P("M12 4V20M4 12H20"))
    val Share by groove("Share", R(15, 3, 6, 6), R(3, 9, 6, 6), R(15, 15, 6, 6), P("M9 11L15 7M9 13L15 17"))
    val Copy by groove("Copy", R(8, 8, 13, 13), P("M16 8V3H3V16H8"))
    val Edit by groove("Edit", P("M4 20V16L15 5L19 9L8 20ZM12 8L16 12"))
    val Delete by groove("Delete", P("M3 6H21M9 6V3H15V6M6 6V21H18V6M10 10V17M14 10V17"))
    val Check by groove("Check", P("M4 12L9 17L20 6"))

    /** A choice in a list of one: the square alone, or the square with a check in it. */
    val Selected by groove("Selected", R(3, 3, 18, 18), P("M7 12L10 15L17 8"))
    val Unselected by groove("Unselected", R(3, 3, 18, 18))

    val ChevronRight by groove("ChevronRight", P("M9 6L15 12L9 18"), autoMirror = true)
    val ChevronLeft by groove("ChevronLeft", P("M15 6L9 12L15 18"), autoMirror = true)
    val ChevronDown by groove("ChevronDown", P("M6 9L12 15L18 9"))
    val ChevronUp by groove("ChevronUp", P("M6 15L12 9L18 15"))
    val Back by groove("Back", P("M20 12H5M11 5L4 12L11 19"), autoMirror = true)
    val Forward by groove("Forward", P("M4 12H19M13 5L20 12L13 19"), autoMirror = true)

    val all: List<ImageVector>
        get() = listOf(
            Settings, Tune, Apps, More, People, Person, Schedule, ScreenTime, Lock, Unlock, Tag, Computer, Backup, Key,
            Restore, Language, Update, Shield, Stone, Unlink, Add, Share, Copy, Edit, Delete, Check,
            Selected, Unselected, ChevronRight, ChevronLeft, ChevronDown, ChevronUp, Back, Forward,
        )
}

/** A piece of path data, on the 24 grid. */
private class P(val d: String)

/** An outlined square or rectangle, as path data. */
@Suppress("FunctionName")
private fun R(x: Int, y: Int, w: Int, h: Int) = P("M$x ${y}H${x + w}V${y + h}H${x}Z")

private fun groove(name: String, vararg pieces: P, autoMirror: Boolean = false): Lazy<ImageVector> = lazy {
    ImageVector.Builder(
        name = "Monolith.$name",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
        autoMirror = autoMirror,
    ).addPath(
        pathData = addPathNodes(pieces.joinToString(" ") { it.d }),
        fill = null,
        // Any opaque colour: Icon's tint replaces it.
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Square,
        strokeLineJoin = StrokeJoin.Miter,
        strokeLineMiter = 4f,
    ).build()
}
