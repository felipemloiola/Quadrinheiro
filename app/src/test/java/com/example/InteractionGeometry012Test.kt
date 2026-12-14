package com.example

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import com.example.ui.components.coverPanLimit
import com.example.ui.components.formatPortugueseCompletionDate
import com.example.ui.screens.backLabelAlpha
import com.example.ui.screens.backLabelWidth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InteractionGeometry012Test {
    @Test fun imageOnlyPansOnAnAxisWhereItCoversTheViewport() {
        val screen = IntSize(1080, 2340)
        val fitted = IntSize(1080, 1620)
        assertEquals(Offset.Zero, coverPanLimit(fitted, screen, 1f))
        assertEquals(Offset(135f, 0f), coverPanLimit(fitted, screen, 1.25f))
        assertEquals(Offset(540f, 450f), coverPanLimit(fitted, screen, 2f))
        assertEquals(Offset(0f, 540f), coverPanLimit(IntSize(720, 1080), IntSize(2340, 1080), 2f))
        assertEquals(Offset.Zero, coverPanLimit(fitted, IntSize.Zero, 5f))
    }

    @Test fun backLabelNeverClipsVisibleLettersInEitherDirection() {
        val steps = (0..100).map { it / 100f }
        for (f in steps + steps.reversed()) {
            assertTrue(backLabelAlpha(f) in 0f..1f)
            assertTrue(backLabelWidth(f) in 0f..1f)
            if (backLabelAlpha(f) > 0f) assertEquals(1f, backLabelWidth(f), 0f)
        }
        assertEquals(1f, backLabelAlpha(0f), 0f)
        assertEquals(0f, backLabelWidth(1f), 0f)
        assertTrue(steps.zipWithNext().all { (a,b) -> backLabelWidth(a) >= backLabelWidth(b) })
    }

    @Test fun sharingNeverInventsACompletionDate() {
        listOf("", "x", "2026-02-29", "2025-02-31", "2024-13-10", "2026-00-10").forEach {
            assertEquals("", formatPortugueseCompletionDate(it))
        }
        assertEquals("Concluído em 29 de Fevereiro de 2024", formatPortugueseCompletionDate("2024-02-29"))
    }
}
