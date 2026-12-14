package com.monolith.app.ui.components

import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorNode
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MonolithIconsTest {

    private fun paths(node: VectorNode): List<VectorPath> = when (node) {
        is VectorPath -> listOf(node)
        is VectorGroup -> node.flatMap { paths(it) }
    }

    @Test
    fun everyIconIsGroove() {
        assertEquals(31, MonolithIcons.all.size)
        for (icon in MonolithIcons.all) {
            assertEquals(icon.name, 24f, icon.viewportWidth)
            assertEquals(icon.name, 24f, icon.viewportHeight)
            assertEquals(icon.name, 24.dp, icon.defaultWidth)
            assertEquals(icon.name, 24.dp, icon.defaultHeight)
            val paths = paths(icon.root)
            assertTrue(icon.name, paths.isNotEmpty())
            for (path in paths) {
                assertTrue(icon.name, path.pathData.isNotEmpty())
                assertEquals(icon.name, 2f, path.strokeLineWidth)
                assertEquals(icon.name, StrokeCap.Square, path.strokeLineCap)
                assertEquals(icon.name, StrokeJoin.Miter, path.strokeLineJoin)
                assertNull(icon.name, path.fill)
            }
        }
    }

    @Test
    fun directionalIconsMirror() {
        val mirrored = listOf(MonolithIcons.Back, MonolithIcons.Forward, MonolithIcons.ChevronRight, MonolithIcons.ChevronLeft)
        mirrored.forEach { assertTrue(it.name, it.autoMirror) }
        (MonolithIcons.all - mirrored.toSet()).forEach { assertFalse(it.name, it.autoMirror) }
    }

    @Test
    fun namesAreUnique() {
        assertEquals(MonolithIcons.all.size, MonolithIcons.all.map(ImageVector::name).toSet().size)
    }
}
