package com.example.e2e

import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.test.platform.app.InstrumentationRegistry
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.MainActivity
import com.example.viewmodel.QuadrinheiroViewModel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class E2EProtectedNavigationCaptureTest {
    @get:Rule(order = 0)
    val seed = TestRule { base, description ->
        // The reference APK has an older ComicEntry constructor. Let its own
        // runner prepare the database before reusing this capture sequence.
        // The assertions below still verify theme and the seeded reading item.
        val args = InstrumentationRegistry.getArguments()
        if (args.getString("usePreparedNavigationFixture") == "true") base
        else E2ESeedRule(darkTheme = description.methodName != "captureLightTheme").apply(base, description)
    }
    @get:Rule(order = 1) val compose = createAndroidComposeRule<MainActivity>()

    @Test fun captureDarkTheme() = captureTabBar("dark")
    @Test fun captureLightTheme() = captureTabBar("light")

    private fun captureTabBar(theme: String) {
        val viewModel = ViewModelProvider(compose.activity)[QuadrinheiroViewModel::class.java]
        val homeMatcher = hasContentDescription("Início") and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
        compose.runOnIdle { viewModel.switchMainTab("home") }
        compose.waitUntil(5_000) { compose.onAllNodes(homeMatcher).fetchSemanticsNodes().isNotEmpty() }
        val home = compose.onNode(homeMatcher).assertIsDisplayed()
        val restingFrame = ScreenshotCapture.capture(compose, "protected-tab-$theme-rest", settleMs = 650)
        val pixels = BitmapFactory.decodeFile(restingFrame.absolutePath)
        try {
            val backdropInk = pixels.getPixel(8, pixels.height - 64)
            assertEquals("The captured frame must show the requested theme", theme == "light", Color.red(backdropInk) > 128)
        } finally {
            pixels.recycle()
        }
        compose.mainClock.autoAdvance = false
        home.performTouchInput {
            down(center)
            advanceEventTime(32)
            moveBy(Offset(7f, 0f))
        }
        try {
            compose.mainClock.advanceTimeBy(800)
            ScreenshotCapture.capture(compose, "protected-tab-$theme-pressed", settleMs = 550)
        } finally {
            home.performTouchInput { cancel() }
            compose.mainClock.autoAdvance = true
        }
        val accessory = compose.onNode(hasText("pág. 210/416") and hasClickAction()).assertIsDisplayed()
        compose.mainClock.autoAdvance = false
        accessory.performTouchInput { down(center) }
        try {
            compose.mainClock.advanceTimeBy(800)
            ScreenshotCapture.capture(compose, "protected-accessory-$theme-pressed", settleMs = 550)
        } finally {
            accessory.performTouchInput { cancel() }
            compose.mainClock.autoAdvance = true
        }
        // Opt in on a dedicated emulator. Keep the standard two-device test light.
        if (InstrumentationRegistry.getArguments().getString("navigationTimeline") == "true") {
            compose.waitForIdle()
            captureTimeline(home, "tab-$theme")
            captureTimeline(accessory, "accessory-$theme")
        }
    }

    private fun captureTimeline(node: SemanticsNodeInteraction, name: String) {
        for (edge in listOf(false, true)) {
            val location = if (edge) "edge" else "center"
            fun frame(instant: String) {
                ScreenshotCapture.capture(compose, "timeline-$name-$location-$instant", settleMs = 80)
            }
            compose.mainClock.autoAdvance = false
            var touching = false
            try {
                node.performTouchInput {
                    down(if (edge) center.copy(x = width * 0.88f) else center)
                }
                touching = true
                var elapsed = 0L
                for (time in listOf(0L, 32L, 80L, 160L, 800L)) {
                    if (time > elapsed) compose.mainClock.advanceTimeBy(time - elapsed)
                    frame(time.toString())
                    elapsed = time
                }
                node.performTouchInput {
                    advanceEventTime(800)
                    moveBy(Offset(if (edge) -width * 0.18f else width * 0.18f, 0f))
                }
                compose.mainClock.advanceTimeBy(80)
                frame("drag")
                // Release the already selected tab. An accessory click opens the
                // reader, so release outside its bounds to keep the fixture stable.
                node.performTouchInput {
                    if (edge) cancel() else {
                        if (name.startsWith("accessory")) moveTo(Offset(center.x, -height.toFloat()))
                        up()
                    }
                }
                touching = false
                compose.mainClock.advanceTimeBy(32)
                frame(if (edge) "cancel" else "release")
                compose.mainClock.advanceTimeBy(800)
                frame("end")
            } finally {
                if (touching) runCatching { node.performTouchInput { cancel() } }
                compose.mainClock.autoAdvance = true
            }
            compose.waitForIdle()
        }
    }
}
