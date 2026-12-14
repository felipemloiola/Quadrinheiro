package com.example.e2e

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Bitmap
import android.os.Build
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.lifecycle.ViewModelProvider
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.example.MainActivity
import com.example.viewmodel.QuadrinheiroViewModel
import java.io.File
import kotlin.math.abs
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** A/B captures of controls in the actual activity, with identical content and only the lens toggled. */
@SdkSuppress(minSdkVersion = Build.VERSION_CODES.TIRAMISU)
class E2ERealRouteRefractionTest {
    @get:Rule(order = 0) val seed = E2ESeedRule(reduceMotion = true, prepareSuggestions = { context, items ->
        // The original catalog capped identical reasons at two, leaving only the
        // flat background under the rightmost action. Keep real filtering enabled.
        val art = File(context.cacheDir, "explore-lens-grid.png")
        val bitmap = Bitmap.createBitmap(360, 540, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(android.graphics.Color.rgb(18, 29, 54))
        val paint = Paint().apply { strokeWidth = 19f; color = android.graphics.Color.WHITE }
        for (x in -540 until 360 step 53) canvas.drawLine(x.toFloat(), 0f, x + 540f, 540f, paint)
        paint.color = android.graphics.Color.rgb(230, 90, 40)
        for (y in 0 until 540 step 94) canvas.drawLine(0f, y.toFloat(), 360f, y.toFloat(), paint)
        art.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        val names = listOf("Aurora", "Norte", "Coral", "Oeste", "Lua", "Azul", "Jardim", "Vento")
        items.take(names.size).mapIndexed { index, rec ->
            val name = names[index]
            rec.copy(comic = rec.comic.copy(title = name, titlePtBr = name, authors = "Autor $name",
                coverUrl = art.toURI().toString()), reasonLabel = "Seleção $name")
        }
    })
    @get:Rule(order = 1) val compose = createAndroidComposeRule<MainActivity>()
    private fun vm() = ViewModelProvider(compose.activity)[QuadrinheiroViewModel::class.java]

    @Test fun exploreSearchRefracts() = verifyExploreLens("dark")
    @Test fun exploreSearchRefractsInLightTheme() = verifyExploreLens("light")

    private fun verifyExploreLens(theme: String) {
        val prefix = if (theme == "light") "explore-search-light" else "explore-search"
        compose.runOnIdle {
            vm().updateSettings { it.copy(colorScheme = theme) }
            vm().switchMainTab("explore")
        }
        val button = compose.onNodeWithContentDescription("Buscar quadrinhos")
        compose.waitUntil(8_000) { button.isDisplayed() }
        val list = compose.onNodeWithTag("explore_page")
        val posters = compose.onAllNodesWithTag("explore_poster", useUnmergedTree = true)
        compose.waitUntil(12_000) { posters.fetchSemanticsNodes().size >= 3 }
        list.performScrollToIndex(0)
        compose.waitForIdle()
        val bounds = button.fetchSemanticsNode().boundsInRoot
        val third = posters[2].fetchSemanticsNode().boundsInRoot
        val density = compose.density.density
        val distance = (third.top - bounds.center.y) / density + 64f
        positionList("explore_page", distance)
        val lensCenter = button.fetchSemanticsNode().boundsInRoot.center
        val scene = posters.fetchSemanticsNodes().map { it.boundsInRoot }
        Log.i("RealRouteRefraction", "search center=$lensCenter posters=$scene")
        assertTrue("The fixture must place artwork under the search lens", scene.any { it.contains(lensCenter) })
        compareLens(prefix, button)
        positionList("explore_page", 32f)
        compareLens("$prefix-next", button)
        list.performTouchInput { swipeUp() }
        button.assertIsDisplayed()
        ScreenshotCapture.capture(compose, "$prefix-free-swipe", settleMs = 300)
    }

    @Test fun profileSettingsGearRefractsBanner() {
        val dir = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
        val image = File(dir, "explore-lens-grid.png").readBytes()
        val banner = "data:image/png;base64," +
            android.util.Base64.encodeToString(image, android.util.Base64.NO_WRAP)
        compose.runOnIdle {
            vm().updateSettings { it.copy(profileBannerUrl = banner) }
            vm().switchMainTab("profile")
        }
        val gear = compose.onNodeWithTag("profile_settings")
        compose.waitUntil(10_000) { gear.isDisplayed() && compose.onNodeWithTag("profile_banner").isDisplayed() }
        compareLens("profile-gear", gear)
    }

    @Test fun detailShareRefracts() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val art = File(context.cacheDir, "route-optical-contrast.png")
        val bitmap = Bitmap.createBitmap(360, 540, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint()
        for (x in -540 until 360 step 24) {
            paint.color = android.graphics.Color.WHITE
            paint.strokeWidth = 11f
            canvas.drawLine(x.toFloat(), 0f, x + 540f, 540f, paint)
        }
        art.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        val edition = seed.seededComics.first().copy(coverUrl = art.toURI().toString())
        compose.runOnIdle { vm().openInfoSynopsisModal(edition) }
        compose.waitUntil(8_000) { compose.onNodeWithTag("open_comic_page").isDisplayed() }
        compose.onNodeWithTag("open_comic_page").performScrollTo().performClick()
        compose.waitUntil(8_000) { compose.onNodeWithTag("comic_detail_page").isDisplayed() }
        compareLens("detail-share", compose.onNode(
            hasContentDescription("Compartilhar") and hasAnyAncestor(hasTestTag("comic_detail_page"))
        ))
    }

    @Test fun settingsBackRefracts() {
        compose.runOnIdle { vm().switchMainTab("settings"); vm().openSettingsCategory("liquidGlass") }
        val button = compose.onNodeWithTag("settings_back_button")
        compose.waitUntil(8_000) { button.isDisplayed() }
        positionList("settings_list", 117f)
        compareLens("settings-back", button)
    }

    @Test fun goalsBackRefracts() {
        compose.runOnIdle { vm().switchMainTab("profile"); vm().openReadingStatistics() }
        compose.waitUntil(8_000) { compose.onNodeWithTag("stats_adjust_goals_button").isDisplayed() }
        compose.onNodeWithTag("stats_adjust_goals_button").performClick()
        positionList("reading_statistics_screen", 137f)
        compareLens("goals-back", compose.onNodeWithTag("stats_back_button"))
    }

    private fun positionList(tag: String, distanceDp: Float) {
        compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.ScrollBy) {
            it(0f, distanceDp * compose.density.density)
        }
        compose.waitForIdle()
    }

    private fun compareLens(name: String, node: SemanticsNodeInteraction) {
        fun lens(enabled: Boolean) {
            compose.runOnIdle {
                vm().updateSettings { it.copy(reduceMotion = true, reduceTransparency = false,
                    edgeRefraction = true, enableLensRefraction = enabled, enableChromaticAberration = false) }
            }
            compose.waitForIdle()
            android.os.SystemClock.sleep(350)
            compose.waitForIdle()
        }
        lens(true)
        node.assertIsDisplayed()
        val on = node.captureToImage()
        val repeat = node.captureToImage()
        lens(false)
        val off = node.captureToImage()
        lens(true)
        val restored = node.captureToImage()
        val output = ScreenshotCapture.outputDir(InstrumentationRegistry.getInstrumentation().targetContext)
        listOf("on" to on, "repeat" to repeat, "off" to off, "restored" to restored).forEach { (suffix, image) ->
            File(output, "$name-$suffix.png").outputStream().use {
                image.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
            }
        }
        val noise = maxOf(difference(on, repeat), difference(on, restored))
        val change = difference(on, off)
        val shifted = displacedFeatures(on, off)
        val repeatShifted = maxOf(displacedFeatures(on, repeat), displacedFeatures(on, restored))
        Log.i("RealRouteRefraction", "$name: change=$change noise=$noise displaced=$shifted repeatDisplaced=$repeatShifted")
        assertTrue("$name: lens A/B change=$change, repeat/restore noise=$noise; see saved frames",
            change > noise + 0.0005)
        assertTrue("$name: insufficient evidence of displaced local features: $shifted vs repeat $repeatShifted; see saved frames",
            shifted > repeatShifted + 3)
    }

    private fun difference(a: ImageBitmap, b: ImageBitmap): Double {
        assertTrue("Frame dimensions changed", a.width == b.width && a.height == b.height)
        val first = a.toPixelMap()
        val second = b.toPixelMap()
        var total = 0.0
        for (y in 0 until a.height) for (x in 0 until a.width) {
            val p = first[x, y]; val q = second[x, y]
            total += abs(p.red - q.red) + abs(p.green - q.green) + abs(p.blue - q.blue)
        }
        return total / (a.width * a.height * 3)
    }

    // Count pixels whose lens-on color matches a nearby lens-off feature better than
    // the same coordinate. Require local contrast so a flat tint alone cannot pass.
    private fun displacedFeatures(on: ImageBitmap, off: ImageBitmap): Int {
        val a = on.toPixelMap(); val b = off.toPixelMap()
        fun distance(p: androidx.compose.ui.graphics.Color, q: androidx.compose.ui.graphics.Color): Float =
            (abs(p.red - q.red) + abs(p.green - q.green) + abs(p.blue - q.blue)) / 3f
        var count = 0
        for (y in 2 until on.height - 2) for (x in 2 until on.width - 2) {
            val same = distance(a[x, y], b[x, y])
            if (same < .01f) continue
            var best = same
            var contrast = 0f
            for (dy in -2..2) for (dx in -2..2) {
                val neighbor = b[x + dx, y + dy]
                best = minOf(best, distance(a[x, y], neighbor))
                contrast = maxOf(contrast, distance(b[x, y], neighbor))
            }
            if (contrast > .04f && same - best > .005f) count++
        }
        return count
    }
}
