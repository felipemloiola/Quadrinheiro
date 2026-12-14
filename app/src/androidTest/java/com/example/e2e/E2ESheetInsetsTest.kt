package com.example.e2e

import android.view.KeyEvent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.model.AppSettings
import com.example.model.ComicEntry
import com.example.model.ComicMoment
import com.example.model.ReaderProfile
import com.example.ui.components.SocialShareCardSheetModal
import com.example.ui.components.SocialShareCardType
import com.example.ui.components.SocialShareRequest
import com.example.ui.theme.QuadrinheiroTheme
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class E2ESheetInsetsTest {
    @get:Rule val compose = createComposeRule()

    private val comic = ComicEntry(
        "insets-edition", "insets-edition", "HQ para medir a janela", authors = "Pessoa autora", publisher = "Editora",
        moments = listOf(ComicMoment("m1", 43, note = "Um trecho anotado durante a leitura"))
    )

    @Test fun shareSheetHasASingleSurfaceAndReachableActionsAtDoubleFontScale() {
        val settings = AppSettings(colorScheme = "light", reduceMotion = true)
        var opened by mutableStateOf(false)
        var backgroundActions = 0
        var closes = 0
        compose.setContent {
            QuadrinheiroTheme(settings) {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Button(onClick = { if (opened) backgroundActions++ else opened = true }) { Text("Abrir cartão") }
                        if (opened) {
                            SocialShareCardSheetModal(SocialShareRequest(comic = comic), listOf(comic), ReaderProfile(), settings, {}, {
                                closes++
                                opened = false
                            })
                        }
                    }
                }
            }
        }
        compose.onNodeWithText("Abrir cartão").performClick()
        val dialog = compose.onNode(isDialog())
        val panel = compose.onNodeWithTag("social_share_sheet").assertIsDisplayed().assertHasNoClickAction()
        val grabber = compose.onNodeWithTag("social_share_grabber").assertHeightIsAtLeast(48.dp).assertHasNoClickAction()
        val close = compose.onNodeWithTag("social_share_close_button").assertHeightIsAtLeast(48.dp)
        val save = compose.onNodeWithTag("social_share_save_gallery_button").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        val share = compose.onNodeWithTag("social_share_dispatch_button").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        val viewport = dialog.getUnclippedBoundsInRoot()
        val bounds = panel.getUnclippedBoundsInRoot()
        val expectedWidth = minOf(viewport.right - viewport.left - 12.dp, 560.dp)
        assertTrue(abs(((bounds.right - bounds.left) - expectedWidth).value) < 1f)
        assertTrue(bounds.left - viewport.left >= 5.5.dp)
        assertTrue(viewport.right - bounds.right >= 5.5.dp)
        assertTrue(abs((bounds.left + (bounds.right - bounds.left) / 2 - viewport.left - (viewport.right - viewport.left) / 2).value) < 2f)
        assertTrue(save.getUnclippedBoundsInRoot().bottom <= bounds.bottom)
        assertTrue(share.getUnclippedBoundsInRoot().bottom <= bounds.bottom)

        val dialogRaster = dialog.captureToImage().toPixelMap()
        val x = with(compose.density) { (bounds.left - viewport.left + 4.dp).roundToPx() }
        val edge = dialogRaster[x, dialogRaster.height * 3 / 4]
        val bottom = dialogRaster[x, dialogRaster.height - 3]
        assertTrue(abs(edge.red - bottom.red) + abs(edge.green - bottom.green) + abs(edge.blue - bottom.blue) < .05f)

        grabber.performTouchInput { down(center); up() }
        panel.assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, backgroundActions); assertEquals(0, closes) }
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_TAB)
        close.assertIsFocused()
        instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_ENTER)
        panel.assertDoesNotExist()
        compose.runOnIdle { assertEquals(0, backgroundActions); assertEquals(1, closes) }
    }

    @Test fun shareSheetScrollsTheBodyBeforeAllowingTheHandleToDismiss() {
        val settings = AppSettings(colorScheme = "dark", reduceMotion = true)
        var opened by mutableStateOf(true)
        compose.setContent {
            QuadrinheiroTheme(settings) {
                if (opened) SocialShareCardSheetModal(
                    SocialShareRequest(SocialShareCardType.EPIC_MOMENT, comic, "m1"), listOf(comic), ReaderProfile(), settings,
                    onShowToast = {}, onDismiss = { opened = false }
                )
            }
        }
        val panel = compose.onNodeWithTag("social_share_sheet").assertIsDisplayed()
        val body = compose.onNodeWithTag("social_share_scroll_content")
        val story = compose.onNodeWithText("Stories 9:16")
        val initialPanelY = panel.getUnclippedBoundsInRoot().top
        val initialStoryY = story.getUnclippedBoundsInRoot().top
        val bodyBounds = body.fetchSemanticsNode().boundsInRoot
        val scrollBy = with(compose.density) { 130.dp.toPx() }
        body.performTouchInput { swipe(center, center - Offset(0f, scrollBy), durationMillis = 350) }
        assertTrue(story.getUnclippedBoundsInRoot().top < initialStoryY)
        assertEquals(initialPanelY, panel.getUnclippedBoundsInRoot().top)

        val dialog = compose.onNode(isDialog())
        val handle = compose.onNodeWithTag("social_share_grabber")
        val handleCenter = handle.fetchSemanticsNode().boundsInRoot.center
        val dragBy = with(compose.density) { 150.dp.toPx() }
        assertTrue(handleCenter.y + dragBy < bodyBounds.bottom)
        dialog.performTouchInput { swipe(handleCenter, handleCenter + Offset(0f, dragBy), durationMillis = 270) }
        panel.assertDoesNotExist()
    }
}
