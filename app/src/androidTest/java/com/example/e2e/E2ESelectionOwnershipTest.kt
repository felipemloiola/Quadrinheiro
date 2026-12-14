package com.example.e2e

import android.os.SystemClock
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntRect
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.model.AppSettings
import com.example.ui.components.AppleSegmentedPicker
import com.example.ui.components.LiquidGlassMenuHostState
import com.example.ui.components.LiquidGlassMenuItemData
import com.example.ui.components.LiquidGlassMenuOverlayHost
import com.example.ui.components.LiquidGlassMenuRequest
import com.example.ui.theme.QuadrinheiroTheme
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class E2ESelectionOwnershipTest {
    @get:Rule val compose = createComposeRule()

    @Test fun lightSelectorTransfersVerticalSwipeBeforeCaptureButKeepsParentStillAfterwards() = checkSelector("light")

    @Test fun darkSelectorTransfersVerticalSwipeBeforeCaptureButKeepsParentStillAfterwards() = checkSelector("dark")

    @Test fun replacingMenuItemsWhilePressedCancelsTheOldCommand() {
        val host = LiquidGlassMenuHostState()
        var oldCommands = 0
        var newCommands = 0
        compose.setContent {
            QuadrinheiroTheme(AppSettings(reduceMotion = true, reduceTransparency = true)) {
                val backdrop = rememberLayerBackdrop()
                Box(Modifier.fillMaxSize().testTag("menu_viewport")) {
                    LiquidGlassMenuOverlayHost(host, backdrop)
                }
            }
        }
        val label = "Remover favorito"
        fun request(onCommand: () -> Unit) = LiquidGlassMenuRequest(
            id = "favorite-actions", anchorBounds = IntRect(100, 200, 250, 300),
            items = listOf(LiquidGlassMenuItemData(label, destructive = true, onClick = onCommand)),
            selectionMenu = false, onDismiss = {}
        )
        compose.runOnIdle { host.showMenu(request { oldCommands++ }) }
        val row = compose.onNodeWithText(label)
        val viewport = compose.onNodeWithTag("menu_viewport")
        val point = row.fetchSemanticsNode().boundsInRoot.center
        viewport.performTouchInput { down(point) }
        compose.runOnIdle { host.showMenu(request { newCommands++ }) }
        viewport.performTouchInput { up() }
        compose.runOnIdle {
            assertEquals(0, oldCommands)
            assertEquals(0, newCommands)
        }
        row.performClick()
        compose.runOnIdle { assertEquals(1, newCommands) }
    }

    private fun checkSelector(theme: String) {
        val options = listOf("Estante", "Diário", "Listas")
        val selected = mutableIntStateOf(0)
        var changes = 0
        lateinit var scroll: androidx.compose.foundation.ScrollState
        compose.setContent {
            QuadrinheiroTheme(AppSettings(colorScheme = theme, reduceMotion = true, reduceTransparency = true)) {
                scroll = rememberScrollState()
                Column(Modifier.fillMaxSize().testTag("selection_parent").verticalScroll(scroll)) {
                    Spacer(Modifier.height(260.dp))
                    AppleSegmentedPicker(options, selected.intValue, {
                        selected.intValue = it
                        changes++
                    }, Modifier.widthIn(max = 330.dp))
                    Spacer(Modifier.height(820.dp))
                }
            }
        }
        val viewport = compose.onNodeWithTag("selection_parent")
        fun point(index: Int, fraction: Float = .5f): Offset {
            val bounds = compose.onNodeWithText(options[index]).fetchSemanticsNode().boundsInRoot
            return Offset(bounds.left + bounds.width * fraction, bounds.center.y)
        }
        val distance = with(compose.density) { 44.dp.toPx() }
        val start = point(0)
        viewport.performTouchInput { swipe(start, start - Offset(0f, distance), durationMillis = 140) }
        val parentAfterSwipe = compose.runOnIdle {
            assertEquals(0, changes)
            assertTrue(scroll.value > 0)
            scroll.value
        }

        val fractions = listOf(.01f, .50f, .99f)
        repeat(10) { iteration ->
            val previous = compose.runOnIdle { selected.intValue }
            val next = (previous + 1) % options.size
            val tap = point(next, fractions[iteration % fractions.size])
            viewport.performTouchInput { down(tap); up() }
            compose.onNodeWithText(options[next]).assertIsSelected()
        }
        assertEquals(parentAfterSwipe, compose.runOnIdle { scroll.value })

        repeat(10) { iteration ->
            val previous = compose.runOnIdle { selected.intValue }
            val next = (previous + 1) % options.size
            val from = point(previous, .5f)
            val to = point(next, fractions[iteration % fractions.size]) - Offset(0f, distance)
            viewport.performTouchInput { down(from) }
            try {
                SystemClock.sleep(230)
                viewport.performTouchInput { moveTo(to, 120) }
                compose.onNodeWithText(options[previous]).assertIsSelected()
                assertEquals(1, compose.onAllNodesWithText(options[next], useUnmergedTree = true).fetchSemanticsNodes().size)
                compose.runOnIdle {
                    assertEquals(parentAfterSwipe, scroll.value)
                    assertEquals(10 + iteration, changes)
                }
                viewport.performTouchInput { up() }
                compose.onNodeWithText(options[next]).assertIsSelected()
            } finally {
                runCatching { viewport.performTouchInput { cancel() } }
            }
        }
        compose.runOnIdle {
            assertEquals(20, changes)
            assertEquals(parentAfterSwipe, scroll.value)
        }
    }
}
