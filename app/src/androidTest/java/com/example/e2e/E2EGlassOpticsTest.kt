package com.example.e2e

import android.graphics.Bitmap
import android.os.Build
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.example.model.AppSettings
import com.example.ui.components.AppleSegmentedPicker
import com.example.ui.components.AppleMenuPicker
import com.example.ui.components.SegmentOption
import com.example.ui.components.LiquidGlassMenuHostState
import com.example.ui.components.LiquidGlassMenuItemData
import com.example.ui.components.LiquidGlassMenuOverlayHost
import com.example.ui.components.LiquidGlassMenuRequest
import com.example.ui.components.LiquidGlassSegmentedControl
import com.example.ui.components.LocalLiquidGlassBackdrop
import com.example.ui.components.SheetToolbar
import com.example.ui.screens.SettingsBackButton
import com.example.ui.screens.rememberNavigationGlass
import com.example.ui.theme.QuadrinheiroTheme
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@SdkSuppress(minSdkVersion = Build.VERSION_CODES.TIRAMISU)
class E2EGlassOpticsTest {
    @get:Rule val compose = createComposeRule()
    @get:Rule val frameGate = IsolatedBackdropFrameRule()

    @Test fun backRefractsStripesAndOpaqueBackHidesThem() = compare("back", isBack = true)
    @Test fun anchoredMenuUsesBothOpticalPreferences() = compare("menu")
    @Test fun detailMenuRetainsLensAtItsContrastFloor() = compare("detail", minimumAlpha = 0.92f)

    @Test fun sortMenuExpandsFromTheTriggerAcrossFrames() {
        compose.setContent {
            LiquidGlassTestShell(
                appSettings = AppSettings(colorScheme = "dark", reduceMotion = false),
                backdropColor = Color.White, captureContent = false
            ) {
                AppleMenuPicker(listOf(SegmentOption(0, "Mais Recentes"), SegmentOption(1, "Título"),
                    SegmentOption(2, "Melhor Avaliação")), 0, {}, Modifier.offset(24.dp, 80.dp))
            }
        }
        val trigger = compose.onNodeWithText("Mais Recentes").assertIsDisplayed()
        compose.mainClock.autoAdvance = false
        try {
            trigger.performClick()
            val output = ScreenshotCapture.outputDir(InstrumentationRegistry.getInstrumentation().targetContext)
            val panel = compose.onNodeWithTag("retained_glass_menu")
            val samples = mutableListOf<Float>()
            for ((label, step) in listOf("032" to 32L, "096" to 64L, "160" to 64L, "640" to 480L)) {
                compose.mainClock.advanceTimeBy(step)
                val image = panel.captureToImage()
                File(output, "menu-morph-$label.png").outputStream().use {
                    image.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
                }
                val pixels = image.toPixelMap()
                var covered = 0
                var total = 0
                for (y in pixels.height / 2 until pixels.height * 9 / 10 step 2) {
                    for (x in pixels.width / 5 until pixels.width * 4 / 5 step 2) {
                        if (pixels[x, y].green < .5f) covered++
                        total++
                    }
                }
                samples += covered.toFloat() / total
            }
            assertTrue("The lower half of the dark menu must expand over the light page: $samples",
                samples.first() + .30f < samples.last() && samples.last() > .70f)
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }

    @Test fun holdingSegmentKeepsOneStationaryGlyphMask() {
        compose.setContent {
            LiquidGlassTestShell(backdropColor = Color.Black, captureContent = false) {
                AppleSegmentedPicker(listOf("Estante", "Diário"), 0, {}, Modifier.width(270.dp))
            }
        }
        val segment = compose.onNodeWithText("Estante")
        val before = segment.assertIsDisplayed().captureToImage()
        segment.performTouchInput { down(center) }
        try {
            compose.mainClock.advanceTimeBy(640)
            val held = segment.captureToImage()
            val output = ScreenshotCapture.outputDir(InstrumentationRegistry.getInstrumentation().targetContext)
            for ((name, image) in listOf("rest" to before, "held" to held)) {
                File(output, "segment-$name.png").outputStream().use {
                    image.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
                }
            }
            val normal = before.toPixelMap()
            val pressed = held.toPixelMap()
            var ink = 0
            var changed = 0
            for (y in normal.height / 4 until normal.height * 3 / 4) {
                for (x in normal.width / 5 until normal.width * 4 / 5) {
                    val original = normal[x, y].green > .68f
                    val duringHold = pressed[x, y].green > .68f
                    if (original) ink++
                    if (original != duringHold) changed++
                }
            }
            assertTrue("A readable label must be present", ink > 20)
            assertTrue("Held text gained or lost $changed pixels out of $ink", changed <= maxOf(5, ink / 12))
        } finally {
            segment.performTouchInput { up() }
        }
    }

    @Test fun segmentLensExtendsPastTrackAndMovesTheSceneFromThePressedCell() {
        val baselineOnly = InstrumentationRegistry.getArguments().getString("baselineEvidence") == "true"
        val selected = mutableStateOf(0)
        val lens = mutableStateOf(true)
        var commits = 0
        compose.setContent {
            val scene = rememberLayerBackdrop()
            QuadrinheiroTheme(AppSettings(colorScheme = "dark", enableLensRefraction = lens.value,
                edgeRefraction = true, enableChromaticAberration = false)) {
                Box(Modifier.size(304.dp, 100.dp).testTag("segment_optical_fixture")) {
                    Canvas(Modifier.fillMaxSize().layerBackdrop(scene, reuseRecordedContent = true)) {
                        drawRect(Color(0xFF232323))
                        val step = 26.dp.toPx()
                        for (index in 0..12) {
                            val x = index * step
                            drawLine(Color(0xFF969696), Offset(x, 0f), Offset(x + 13.dp.toPx(), size.height),
                                if (index % 3 == 0) 5.dp.toPx() else 2.dp.toPx())
                        }
                    }
                    AppleSegmentedPicker(listOf(SegmentOption(0, "Sobre"), SegmentOption(1, "Equipe"),
                        SegmentOption(2, "Comunidade")), selected.value,
                        { selected.value = it; commits++ }, Modifier.offset(y = 18.dp), backdrop = scene)
                }
            }
        }
        val fixture = compose.onNodeWithTag("segment_optical_fixture")
        val frame = fixture.fetchSemanticsNode().boundsInRoot
        val middle = compose.onNodeWithText("Equipe").fetchSemanticsNode().boundsInRoot
        val last = compose.onNodeWithText("Comunidade").fetchSemanticsNode().boundsInRoot
        val rest = fixture.captureToImage()
        fixture.performTouchInput { down(middle.center - frame.topLeft) }
        try {
            SystemClock.sleep(230)
            compose.mainClock.advanceTimeBy(480)
            compose.onNodeWithText("Sobre").assertIsSelected()
            val held = fixture.captureToImage()
            val heldRepeat = fixture.captureToImage()
            compose.runOnIdle { lens.value = false }
            compose.mainClock.advanceTimeBy(48L)
            val heldWithoutLens = fixture.captureToImage()
            saveFrames("selector-optics", "rest" to rest, "held" to held,
                "held-repeat" to heldRepeat, "held-no-lens" to heldWithoutLens)
            val density = frame.width / 304f
            val trackTop = (middle.top - frame.top + 4f * density).toInt()
            val x0 = (middle.left - frame.left + 6 * density).toInt()
            val x1 = (middle.right - frame.left - 6 * density).toInt()
            val resting = rest.toPixelMap()
            val pressed = held.toPixelMap()
            val repeated = heldRepeat.toPixelMap()
            val withoutLens = heldWithoutLens.toPixelMap()
            fun row(pixels: androidx.compose.ui.graphics.PixelMap, y: Int) =
                (x0 until x1).map { pixels[it, y].green }
            fun difference(a: androidx.compose.ui.graphics.PixelMap, b: androidx.compose.ui.graphics.PixelMap, y: Int) =
                row(a, y).zip(row(b, y)).sumOf { (left, right) -> kotlin.math.abs(left - right).toDouble() } / (x1 - x0)
            val aboveTrack = (trackTop - (10f * density).toInt()) until trackTop
            val edgeBand = aboveTrack.first until (trackTop + (9f * density).toInt())
            val noise = edgeBand.maxOf { difference(pressed, repeated, it) }
            val lensChange = edgeBand.maxOf { difference(pressed, withoutLens, it) }
            val top = aboveTrack.firstOrNull { difference(resting, pressed, it) > noise + .02 }
            // Track the center of the single wide oblique stripe in the upper arc.
            val stripeY = trackTop - (4f * density).toInt()
            val expected = (6 * 26f + 13f * stripeY / held.height) * density
            val stripeX = (expected - 6f * density).toInt() until (expected + 20f * density).toInt()
            fun stripeCenter(pixels: androidx.compose.ui.graphics.PixelMap): Double? {
                val values = stripeX.map { pixels[it, stripeY].green }
                val low = values.min()
                val high = values.max()
                if (high - low < .03f) return null
                val threshold = (low + high) / 2f
                var moment = 0.0
                var weight = 0.0
                for ((index, value) in values.withIndex()) {
                    val sample = (value - threshold).coerceAtLeast(0f)
                    moment += (stripeX.first + index) * sample
                    weight += sample
                }
                return moment / weight
            }
            val without = stripeCenter(withoutLens)
            val with = stripeCenter(pressed)
            val again = stripeCenter(repeated)
            val shift = if (without != null && with != null) kotlin.math.abs(with - without) else 0.0
            val shiftNoise = if (with != null && again != null) kotlin.math.abs(with - again) else Double.POSITIVE_INFINITY
            android.util.Log.i("Review011Optics",
                "segment overhangPx=${top?.let { trackTop - it }} lensDelta=$lensChange noise=$noise shiftPx=$shift shiftNoise=$shiftNoise row=$stripeY")
            if (!baselineOnly) {
                assertTrue("Press outline must reach above the track: top=$top track=$trackTop",
                    top != null && trackTop - top > 3f * density)
                assertTrue("Lens must change the scene at the edge: delta=$lensChange noise=$noise", lensChange > noise + .015)
                assertTrue("The oblique stripe must move above the track: shift=$shift noise=$shiftNoise",
                    shift > shiftNoise + density)
            }
            compose.runOnIdle { lens.value = true }
            fixture.performTouchInput { moveTo(last.center - frame.topLeft, 96) }
            val crossed = fixture.captureToImage()
            compose.onNodeWithText("Sobre").assertIsSelected()
            fixture.performTouchInput { up() }
            if (!baselineOnly) {
                compose.onNodeWithText("Comunidade").assertIsSelected()
                compose.runOnIdle { assertEquals(1, commits) }
            }
            saveFrames("selector-optics", "crossed" to crossed, "released" to fixture.captureToImage())
        } finally {
            runCatching { fixture.performTouchInput { cancel() } }
        }
    }

    @Test fun horizontalViewportScrollsBeforeHoldAndStaysStillDuringSelection() {
        val selected = mutableStateOf(0)
        var commits = 0
        lateinit var scroll: androidx.compose.foundation.ScrollState
        compose.setContent {
            LiquidGlassTestShell(AppSettings(reduceMotion = true, reduceTransparency = true)) {
                val scene = rememberLayerBackdrop()
                scroll = rememberScrollState()
                Box(Modifier.width(270.dp).testTag("narrow_picker").horizontalScroll(scroll)) {
                    LiquidGlassSegmentedControl(listOf("Primeira opção", "Segunda opção", "Terceira opção", "Última opção"),
                        selected.value, { selected.value = it; commits++ }, scene, Modifier.width(500.dp),
                        scrollableLabels = true)
                }
            }
        }
        val viewport = compose.onNodeWithTag("narrow_picker")
        viewport.performTouchInput { swipeLeft(durationMillis = 110) }
        compose.waitForIdle()
        val scrollAfterSwipe = compose.runOnIdle { scroll.value }
        assertTrue(scrollAfterSwipe > 0)
        val last = compose.onNodeWithText("Última opção").assertIsDisplayed()
        val origin = last.fetchSemanticsNode().boundsInRoot.center
        val root = compose.onRoot()
        root.performTouchInput { down(origin) }
        try {
            SystemClock.sleep(230)
            root.performTouchInput { moveTo(origin + Offset(-8f, 42f)) }
            compose.runOnIdle { assertEquals(scrollAfterSwipe, scroll.value); assertEquals(0, commits) }
            root.performTouchInput { up() }
            last.assertIsSelected()
            compose.runOnIdle { assertEquals(1, commits) }
        } finally {
            runCatching { root.performTouchInput { cancel() } }
        }
    }

    @Test fun segmentHoldInRtlCancelsOnExternalSelectionAndKeepsOpaqueFeedback() {
        val value = mutableStateOf(0)
        var commits = 0
        compose.setContent {
            LiquidGlassTestShell(AppSettings(reduceMotion = true, reduceTransparency = true)) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    AppleSegmentedPicker(listOf("Primeira", "Segunda", "Terceira", "Última"), value.value,
                        { value.value = it; commits++ }, Modifier.width(294.dp))
                }
            }
        }
        val first = compose.onNodeWithText("Primeira")
        val last = compose.onNodeWithText("Última")
        assertTrue(first.fetchSemanticsNode().boundsInRoot.center.x > last.fetchSemanticsNode().boundsInRoot.center.x)
        last.performTouchInput { down(center) }
        SystemClock.sleep(230)
        compose.mainClock.advanceTimeBy(400)
        compose.runOnIdle { value.value = 1 }
        compose.onNodeWithText("Segunda").assertIsSelected()
        last.performTouchInput { up() }
        compose.onNodeWithText("Segunda").assertIsSelected()
        compose.runOnIdle { assertEquals(0, commits) }
        last.performTouchInput { down(center) }
        SystemClock.sleep(230)
        compose.mainClock.advanceTimeBy(400)
        last.performTouchInput { up() }
        last.assertIsSelected()
        compose.runOnIdle { assertEquals(1, commits) }
    }

    @Test fun sheetShareRefractsTheRecordedSceneAndCommitsOnce() {
        val lens = mutableStateOf(false)
        var shares = 0
        compose.setContent {
            val scene = rememberLayerBackdrop()
            QuadrinheiroTheme(AppSettings(colorScheme = "dark", enableLensRefraction = lens.value,
                edgeRefraction = true, enableChromaticAberration = false)) {
                Box(Modifier.size(300.dp, 72.dp)) {
                    Canvas(Modifier.fillMaxSize().layerBackdrop(scene, reuseRecordedContent = true)) {
                        drawRect(Color(0xFF1B1B1B))
                        for (stripe in 0..15) {
                            val x = stripe * 20.dp.toPx()
                            drawLine(Color(0xFFACACAC), Offset(x, 0f), Offset(x + 14.dp.toPx(), size.height),
                                (if (stripe % 3 == 0) 6.dp else 3.dp).toPx())
                        }
                    }
                    CompositionLocalProvider(LocalLiquidGlassBackdrop provides scene) {
                        SheetToolbar("Editar HQ", "fixture_close", "fixture_share", {}, { shares++ },
                            expandLabel = "Expandir painel", onToggleExpand = {})
                    }
                }
            }
        }
        val share = compose.onNodeWithTag("fixture_share").assertIsDisplayed()
        val off = share.captureToImage()
        compose.runOnIdle { lens.value = true }
        val on = share.captureToImage()
        val repeated = share.captureToImage()
        assertTrue("Share lens must change the raster more than capture noise",
            rgbDifference(off, on) > rgbDifference(on, repeated) + .25)
        share.performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(320)
        val held = share.captureToImage()
        share.performTouchInput { up() }
        compose.runOnIdle { assertEquals(1, shares) }
        saveFrames("sheet-share", "off" to off, "on" to on, "pressed" to held)
    }

    @Test fun commandMenuCancelsWhenPointerLeavesAndRejectsEmptyRequests() {
        val host = LiquidGlassMenuHostState()
        var runs = 0
        var dismissals = 0
        compose.setContent {
            val scene = rememberLayerBackdrop()
            QuadrinheiroTheme(AppSettings(reduceMotion = true, reduceTransparency = true)) {
                Box(Modifier.fillMaxSize()) {
                    LiquidGlassMenuOverlayHost(host, scene, Modifier.fillMaxSize())
                }
            }
        }
        fun request(items: List<LiquidGlassMenuItemData>) = LiquidGlassMenuRequest(
            id = "commands", anchorBounds = IntRect(110, 250, 245, 385), items = items,
            selectionMenu = false, onDismiss = { dismissals++ }
        )
        compose.runOnIdle {
            host.showMenu(request(emptyList()))
            assertEquals(null, host.currentRequest)
        }
        val item = LiquidGlassMenuItemData("Remover dos favoritos", destructive = true) { runs++ }
        compose.runOnIdle { host.showMenu(request(listOf(item))) }
        val root = compose.onRoot()
        val row = compose.onNodeWithText(item.label).assertIsDisplayed().fetchSemanticsNode().boundsInRoot.center
        root.performTouchInput { down(row); moveTo(Offset(row.x, row.y + 420f)); up() }
        compose.runOnIdle { assertEquals(0, runs); assertEquals(null, host.currentRequest) }
        compose.runOnIdle { host.showMenu(request(listOf(item))) }
        compose.onNodeWithText(item.label).performClick()
        compose.runOnIdle { assertEquals(1, runs); assertEquals(3, dismissals) }
    }

    private fun saveFrames(prefix: String, vararg frames: Pair<String, ImageBitmap>) {
        val folder = ScreenshotCapture.outputDir(InstrumentationRegistry.getInstrumentation().targetContext)
        for ((name, image) in frames) {
            File(folder, "$prefix-$name.png").outputStream().use {
                image.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
            }
        }
    }

    private fun compare(name: String, isBack: Boolean = false, minimumAlpha: Float = 0f) {
        val lens = mutableStateOf(false)
        val edge = mutableStateOf(true)
        val opaque = mutableStateOf(false)
        val inverted = mutableStateOf(false)
        val menu = LiquidGlassMenuHostState()
        compose.setContent {
            val layer = rememberLayerBackdrop()
            QuadrinheiroTheme(AppSettings(
                colorScheme = "dark", enableLensRefraction = lens.value,
                edgeRefraction = edge.value, enableChromaticAberration = false,
                reduceTransparency = opaque.value, reduceMotion = false
            )) {
                val navigation = if (isBack) rememberNavigationGlass() else null
                val scene = navigation?.content ?: Modifier.layerBackdrop(layer, reuseRecordedContent = true)
                Box(Modifier.fillMaxSize()) {
                    Canvas(Modifier.fillMaxSize().then(scene)) {
                        val stripeWidth = 20.dp.toPx()
                        val base = if (inverted.value) Color.Black else Color.White
                        val stripe = if (inverted.value) Color.White else Color.Black
                        drawRect(base)
                        var x = 0f
                        while (x < size.width) {
                            drawRect(stripe, Offset(x, 0f), Size(stripeWidth, size.height))
                            x += stripeWidth * 2
                        }
                    }
                    if (navigation != null) {
                        SettingsBackButton({}, Modifier.offset(x = 40.dp, y = 80.dp), backdrop = navigation.backdrop)
                    } else {
                        LiquidGlassMenuOverlayHost(menu, layer, Modifier.fillMaxSize())
                    }
                }
            }
        }
        if (!isBack) compose.runOnIdle {
            menu.showMenu(LiquidGlassMenuRequest(
                id = "optics", anchorBounds = IntRect(132, 259, 242, 369),
                items = listOf(
                    LiquidGlassMenuItemData("Ordenar por título") {},
                    LiquidGlassMenuItemData("Ordenar por data") {},
                    LiquidGlassMenuItemData("Filtrar") {}
                ),
                onDismiss = {}, minimumSurfaceAlpha = minimumAlpha, readingColumnSupport = minimumAlpha > 0f
            ))
        }
        val node = compose.onNodeWithTag(if (isBack) "settings_back_button" else "retained_glass_menu")
        val output = ScreenshotCapture.outputDir(InstrumentationRegistry.getInstrumentation().targetContext)
        fun capture(state: String): ImageBitmap {
            compose.waitForIdle()
            SystemClock.sleep(450)
            val image = node.assertIsDisplayed().captureToImage()
            File(output, "optics-$name-$state.png").outputStream().use {
                image.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            return image
        }
        val off = capture("off")
        compose.runOnIdle { lens.value = true }
        val on = capture("on")
        val onRepeat = capture("on-repeat")
        compose.runOnIdle { lens.value = false }
        val offRepeat = capture("off-repeat")
        val repeatNoise = maxOf(rgbDifference(on, onRepeat), rgbDifference(off, offRepeat))
        val lensDifference = rgbDifference(off, on)
        assertTrue("Lens difference $lensDifference must exceed repeat noise $repeatNoise", lensDifference > repeatNoise + 0.25)

        compose.runOnIdle { lens.value = true; edge.value = false }
        val edgeOff = capture("edge-off")
        assertTrue("Disabling edge refraction must remove the lens effect", rgbDifference(off, edgeOff) <= repeatNoise + 0.25)

        compose.runOnIdle { opaque.value = true; edge.value = true }
        val opaqueNormal = capture("opaque")
        compose.runOnIdle { inverted.value = true }
        val opaqueInverted = capture("opaque-inverted")
        assertTrue("The patterned background leaked into the text area", rgbDifference(opaqueNormal, opaqueInverted, centerOnly = true) <= 0.1)
    }

    private fun rgbDifference(first: ImageBitmap, second: ImageBitmap, centerOnly: Boolean = false): Double {
        assertEquals(first.width, second.width)
        assertEquals(first.height, second.height)
        val left = if (centerOnly) first.width / 4 else 0
        val top = if (centerOnly) first.height / 4 else 0
        val right = first.width - left
        val bottom = first.height - top
        val a = first.toPixelMap()
        val b = second.toPixelMap()
        var channelDifference = 0.0
        for (y in top until bottom) for (x in left until right) {
            channelDifference += kotlin.math.abs(a[x, y].red - b[x, y].red)
            channelDifference += kotlin.math.abs(a[x, y].green - b[x, y].green)
            channelDifference += kotlin.math.abs(a[x, y].blue - b[x, y].blue)
        }
        return channelDifference * 255 / ((right - left) * (bottom - top) * 3)
    }
}
