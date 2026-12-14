package com.example.e2e

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.model.AppSettings
import com.example.model.ComicEntry
import com.example.model.ReaderProfile
import com.example.ui.components.SocialCardExporter
import com.example.ui.components.SocialShareAspectRatio
import com.example.ui.components.SocialShareCardSheetModal
import com.example.ui.components.SocialShareRequest
import com.example.ui.components.resolveShareCardFacts
import com.example.ui.theme.QuadrinheiroTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class E2EUnratedComicShareTest {
    @get:Rule val compose = createComposeRule()

    private val comic = ComicEntry("edition-b", "external-b", "A mesma HQ", authors = "Pessoa autora", publisher = "Editora")
    private val anotherEdition = comic.copy(id = "edition-a", externalId = "external-a", rating = 5f)
    private val ratedComic = comic.copy(rating = 3.5f, pageCount = 127, currentPage = 127)
    private val settings = AppSettings(reduceMotion = true)
    private val profile = ReaderProfile(name = "Leitora de teste")

    @Test fun previewFollowsTheSelectedEditionAndCancelPreservesReading() {
        var library by mutableStateOf(emptyList<ComicEntry>())
        var opened by mutableStateOf(true)
        compose.setContent {
            QuadrinheiroTheme(settings) {
                if (opened) SocialShareCardSheetModal(
                    SocialShareRequest(comic = comic), library, profile, settings,
                    onShowToast = {}, onDismiss = { opened = false }
                )
            }
        }
        awaitArtwork("HQ. A mesma HQ. Pessoa autora")
        compose.onNodeWithText("Concluída").assertDoesNotExist()
        compose.onNodeWithTag("social_share_close_button").performClick()
        compose.runOnIdle {
            assertEquals(emptyList<ComicEntry>(), library)
            library = listOf(anotherEdition, ratedComic)
            opened = true
        }
        awaitArtwork("Concluída. A mesma HQ. Nota 3,5 de 5")
        compose.onNodeWithText("Feed 1:1").performClick()
        awaitArtwork("Concluída. A mesma HQ. Nota 3,5 de 5")
        compose.onNodeWithTag("social_share_close_button").performClick()
        compose.runOnIdle { assertEquals(listOf(anotherEdition, ratedComic), library) }
    }

    @Test fun privatePngPreservesTheRenderedArtworkAndHalfStarInBothFormats() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val request = SocialShareRequest(comic = comic)
        val gold = Color.Magenta
        val cases = listOf(emptyList(), listOf(comic), listOf(ratedComic), listOf(comic.copy(rating = 5f)))
        for (aspect in SocialShareAspectRatio.entries) {
            val goldPixels = cases.map { readings ->
                val facts = checkNotNull(resolveShareCardFacts(request, "reader", readings, 24, 2026, 12))
                val artwork = SocialCardExporter.renderHighResolutionCardBitmap(facts, aspect, profile, Color.Blue, gold)
                try {
                    val png = SocialCardExporter.saveBitmapToSharedCacheFile(context, artwork)
                    try {
                        assertEquals(context.cacheDir.resolve("shared_cards"), png.parentFile)
                        val decoded = checkNotNull(BitmapFactory.decodeFile(png.path))
                        try {
                            assertEquals(aspect.widthPx, decoded.width)
                            assertEquals(aspect.heightPx, decoded.height)
                            assertTrue(artwork.sameAs(decoded))
                            decoded.countPixels(gold.toArgb())
                        } finally {
                            decoded.recycle()
                        }
                    } finally {
                        png.delete()
                    }
                } finally {
                    artwork.recycle()
                }
            }
            assertEquals(0, goldPixels[0])
            assertEquals(0, goldPixels[1])
            assertTrue("3,5 estrelas devem preencher aproximadamente 70% das estrelas de uma nota 5", goldPixels[2].toFloat() / goldPixels[3] in 0.65f..0.75f)
        }
    }

    private fun awaitArtwork(description: String) {
        compose.waitUntil(10_000) {
            compose.onAllNodesWithContentDescription(description, useUnmergedTree = true).fetchSemanticsNodes().size == 1
        }
        compose.onNodeWithContentDescription(description, useUnmergedTree = true).assertIsDisplayed()
    }

    private fun Bitmap.countPixels(color: Int): Int {
        val row = IntArray(width)
        var count = 0
        for (y in 0 until height) {
            getPixels(row, 0, width, 0, y, width, 1)
            count += row.count { it == color }
        }
        return count
    }
}
