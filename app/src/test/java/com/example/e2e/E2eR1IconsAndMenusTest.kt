package com.example.e2e

import androidx.compose.ui.platform.testTag
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.core.app.ApplicationProvider
import com.example.data.CatalogCredit
import com.example.data.CatalogDetails
import com.example.data.ListComic
import com.example.model.AppSettings
import com.example.model.ReadingStatus
import com.example.ui.components.AppleMenuPicker
import com.example.ui.components.CatalogSheetModal
import com.example.ui.components.CurationSheet
import com.example.ui.components.LiquidGlassMenuHostState
import com.example.ui.components.LiquidGlassMenuItemData
import com.example.ui.components.LiquidGlassMenuOverlayHost
import com.example.ui.components.LiquidGlassMenuRequest
import com.example.ui.components.ListDetailSheet
import com.example.ui.components.ListEditor
import com.example.ui.components.LocalLiquidGlassBackdrop
import com.example.ui.components.LocalLiquidGlassMenuHost
import com.example.ui.components.SegmentOption
import com.example.ui.screens.ComicDetailDialog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import androidx.compose.ui.test.SemanticsNodeInteraction
import kotlin.math.roundToInt
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class E2eR1IconsAndMenusTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    // Capture the drawn window at the requested test time. A software
    // Canvas cannot draw a backdrop RenderNode and forceRedraw waits for
    // an extra frame which never arrives while the test clock is paused.
    private fun SemanticsNodeInteraction.windowPixels(): Bitmap {
        val bounds = assertIsDisplayed().fetchSemanticsNode().boundsInWindow
        val region = Rect(bounds.left.roundToInt(), bounds.top.roundToInt(),
            bounds.right.roundToInt(), bounds.bottom.roundToInt())
        check(!region.isEmpty)
        val bitmap = Bitmap.createBitmap(region.width(), region.height(), Bitmap.Config.ARGB_8888)
        var result: Int? = null
        compose.runOnUiThread {
            // ListEditor lives in a Dialog, so its bounds are relative to the
            // dialog window. Capturing the activity here returns the layer behind it.
            val window = org.robolectric.shadows.ShadowDialog.getLatestDialog()
                ?.takeIf { it.isShowing }?.window ?: compose.activity.window
            PixelCopy.request(window, region, bitmap, { result = it }, Handler(Looper.getMainLooper()))
        }
        org.robolectric.Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertEquals("Window capture failed", PixelCopy.SUCCESS, result)
        return bitmap
    }

    @Before
    fun setUp() {
        E2eTestHarness.resetAllAppStorage(ApplicationProvider.getApplicationContext())
    }

    // =========================================================================
    // F1 — iOS 26 3-dot ("More") SF ellipsis icon & zero 90° rotation
    // =========================================================================

    @Test
    fun f1_t1_detailMoreOptionsButtonIsDisplayedWithAccessibleTouchTarget() {
        val comic = E2eTestHarness.fixtureComic()
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                ComicDetailDialog(
                    comic = comic,
                    profile = E2eTestHarness.fixtureProfile(),
                    library = listOf(comic),
                    onClose = {},
                    onRegister = {},
                    onCover = {},
                    onLogin = {},
                    onShare = {},
                    resolveDetails = { null }
                )
            }
        }
        val moreBtn = compose.onNodeWithContentDescription("Mais opções")
        moreBtn.assertIsDisplayed()
        moreBtn.assertHasClickAction()
        val bounds = moreBtn.getUnclippedBoundsInRoot()
        assertTrue("Mais opções width >= 42dp (was ${bounds.width})", bounds.width.value >= 41.5f)
        assertTrue("Mais opções height >= 42dp (was ${bounds.height})", bounds.height.value >= 41.5f)
    }

    @Test
    fun f1_t1_detailMoreOptionsOpensRetainedGlassMenuWithExpectedActions() {
        val comic = E2eTestHarness.fixtureComic()
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                ComicDetailDialog(
                    comic = comic,
                    profile = E2eTestHarness.fixtureProfile(),
                    library = listOf(comic),
                    onClose = {},
                    onRegister = {},
                    onCover = {},
                    onLogin = {},
                    onShare = {},
                    resolveDetails = { null }
                )
            }
        }
        compose.onNodeWithContentDescription("Mais opções").performClick()
        compose.onNodeWithTag("retained_glass_menu").assertIsDisplayed()
        compose.onNodeWithText("Escolher edição").assertIsDisplayed()
        compose.onNodeWithText("Adicionar a uma lista").assertIsDisplayed()
        compose.onNodeWithText("Compartilhar leitura").assertDoesNotExist()
    }

    @Test
    fun f1_t1_curationActionMenuButtonOpensRetainedGlassMenu() {
        val list = E2eTestHarness.fixtureComicList()
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                ListDetailSheet(
                    list = list,
                    onClose = {},
                    onComic = {},
                    onEdit = {},
                    onAdd = {},
                    onHighlight = {},
                    onDelete = {}
                )
            }
        }
        compose.onNodeWithContentDescription("Opções da lista").assertIsDisplayed().performClick()
        compose.onNodeWithTag("retained_glass_menu").assertIsDisplayed()
        compose.onNode(androidx.compose.ui.test.hasText("Adicionar HQs") and
            androidx.compose.ui.test.hasAnyAncestor(androidx.compose.ui.test.hasTestTag("retained_glass_menu"))).assertIsDisplayed()
        compose.onNodeWithText("Destacar na Biblioteca").assertIsDisplayed()
        compose.onNodeWithText("Excluir lista").assertIsDisplayed()
    }

    // PixelCopy needs native graphics to draw the Compose RenderNode. API 31
    // exercises that path without compiling API 33+ shaders in desktop Skia.
    @Config(sdk = [31])
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test
    fun f1_t1_detailMoreOptionsIconDoesNotRotateNinetyDegreesWhileOpening() {
        val comic = E2eTestHarness.fixtureComic()
        var density = Density(1f)
        compose.setContent {
            density = LocalDensity.current
            E2eThemeHost(
                settings = AppSettings(reduceMotion = false, reduceTransparency = true)
            ) {
                ComicDetailDialog(
                    comic = comic,
                    profile = E2eTestHarness.fixtureProfile(),
                    library = listOf(comic),
                    onClose = {},
                    onRegister = {},
                    onCover = {},
                    onLogin = {},
                    onShare = {},
                    resolveDetails = { null }
                )
            }
        }
        val moreBtn = compose.onNodeWithContentDescription("Mais opções")
        moreBtn.assertIsDisplayed()
        val restBmp = moreBtn.windowPixels()
        val restMetrics = E2eTestHarness.analyzeIconInk(restBmp, density)
        assertTrue("Rest icon should render ink pixels", restMetrics.inkPixelCount > 4)
        assertTrue(
            "Rest 3-dot icon must be horizontal (width=${restMetrics.inkWidthPx} > height=${restMetrics.inkHeightPx})",
            restMetrics.inkWidthPx > restMetrics.inkHeightPx
        )

        compose.mainClock.autoAdvance = false
        try {
            moreBtn.performClick()
            compose.mainClock.advanceTimeBy(48L)
            val midOpenBmp = moreBtn.windowPixels()
            val midMetrics = E2eTestHarness.analyzeIconInk(midOpenBmp, density)
            assertTrue("The opening frame must contain the three-dot icon", midMetrics.inkPixelCount > 4)
            assertTrue(
                "3-dot icon must stay horizontal during open (width=${midMetrics.inkWidthPx}, height=${midMetrics.inkHeightPx}, restHeight=${restMetrics.inkHeightPx})",
                midMetrics.inkWidthPx > midMetrics.inkHeightPx * 1.6f &&
                    midMetrics.inkHeightPx <= restMetrics.inkHeightPx * 1.25f
            )
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }

    @Config(sdk = [31])
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test
    fun f1_t1_curationListItemOptionsIconStaysHorizontalWhileOpening() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val comics = E2eTestHarness.fixtureComicsList(2)
        val list = E2eTestHarness.fixtureComicList(comics = comics)
        val entryKey = ListComic.from(comics.first()).key
        var density = Density(1f)
        compose.setContent {
            density = LocalDensity.current
            val scope = rememberCoroutineScope()
            val controller = remember { E2eTestHarness.createGuestCurationController(context, scope, listOf(list)) }
            E2eThemeHost(
                settings = AppSettings(reduceMotion = false, reduceTransparency = true)
            ) {
                ListEditor(
                    initial = list,
                    library = comics,
                    controller = controller,
                    searchCatalog = null,
                    onOpenComic = {},
                    onClose = {}
                )
            }
        }
        val itemOptions = compose.onNodeWithTag("list_item_options_$entryKey")
        compose.onNodeWithTag("list_editor_items").performScrollToKey(entryKey)
        itemOptions.assertIsDisplayed()
        val restMetrics = E2eTestHarness.analyzeIconInk(itemOptions.windowPixels(), density)
        assertTrue("Expected horizontal dots at rest: $restMetrics", restMetrics.inkWidthPx > restMetrics.inkHeightPx)

        compose.mainClock.autoAdvance = false
        try {
            itemOptions.performClick()
            compose.mainClock.advanceTimeBy(48L)
            val midMetrics = E2eTestHarness.analyzeIconInk(itemOptions.windowPixels(), density)
            assertTrue("The opening frame must contain the curation menu icon", midMetrics.inkPixelCount > 4)
            assertTrue(
                "Curation item 3-dot icon must stay horizontal (w=${midMetrics.inkWidthPx}, h=${midMetrics.inkHeightPx})",
                midMetrics.inkWidthPx > midMetrics.inkHeightPx * 1.6f &&
                    midMetrics.inkHeightPx <= restMetrics.inkHeightPx * 1.25f
            )
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }

    @Config(sdk = [31])
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test
    fun f1_t2_moreOptionsIconRendersThreeHorizontalCircularDotsCentered() {
        val comic = E2eTestHarness.fixtureComic()
        var density = Density(1f)
        compose.setContent {
            density = LocalDensity.current
            E2eThemeHost(
                settings = AppSettings(reduceMotion = true, reduceTransparency = true, colorScheme = "light")
            ) {
                ComicDetailDialog(
                    comic = comic,
                    profile = E2eTestHarness.fixtureProfile(),
                    library = listOf(comic),
                    onClose = {},
                    onRegister = {},
                    onCover = {},
                    onLogin = {},
                    onShare = {},
                    resolveDetails = { null }
                )
            }
        }
        val moreBtn = compose.onNodeWithContentDescription("Mais opções")
        moreBtn.assertIsDisplayed()
        val bmp = moreBtn.windowPixels()
        val metrics = E2eTestHarness.analyzeIconInk(bmp, density)
        assertEquals("3-dot ellipsis must render 3 distinct horizontal peaks", 3, metrics.horizontalPeakCount)
        val leftMargin = metrics.inkLeftPx
        val rightMargin = metrics.boxWidthPx - 1 - metrics.inkRightPx
        assertTrue("3-dot ellipsis must be horizontally symmetric ($leftMargin vs $rightMargin)", abs(leftMargin - rightMargin) <= 2)
        val cyDiffDp = with(density) { abs(metrics.inkBoxCenterYPx - metrics.buttonCenterYPx).toDp().value }
        assertTrue("3-dot ellipsis must be vertically centered (dy=${cyDiffDp}dp)", cyDiffDp <= 0.8f)
        // SF Symbol ellipsis uses a wider horizontal span (~75%+ of the 20dp icon) or crisper circular dots
        val spanRatio = metrics.inkWidthPx.toFloat() / metrics.inkHeightPx.coerceAtLeast(1)
        assertTrue("Horizontal 3-dot span ratio should stay >= 3.0 (was $spanRatio)", spanRatio >= 3.0f)
    }

    @Test
    fun f1_t2_detailMoreOptionsMenuIncludesRecommendationReasonWhenContextPresent() {
        val comic = E2eTestHarness.fixtureComic()
        val rec = E2eTestHarness.fixtureRecommendation(comic)
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                ComicDetailDialog(
                    comic = comic,
                    profile = E2eTestHarness.fixtureProfile(),
                    library = listOf(comic),
                    onClose = {},
                    onRegister = {},
                    onCover = {},
                    onLogin = {},
                    onShare = {},
                    recommendationContext = rec,
                    resolveDetails = { null }
                )
            }
        }
        compose.onNodeWithContentDescription("Mais opções").performClick()
        compose.onNodeWithTag("retained_glass_menu").assertIsDisplayed()
        compose.onNodeWithText("Por que esta HQ?").assertIsDisplayed()
    }

    @Test
    fun f1_t2_detailMoreOptionsHiddenForCharacterOrCreatorEntityPages() {
        val comic = E2eTestHarness.fixtureComic()
        val details = CatalogDetails(
            id = "det-1",
            type = "issue",
            title = comic.title,
            image = "",
            banner = "",
            description = "Sinopse",
            publisher = comic.publisher,
            date = "1987",
            url = "",
            covers = emptyList(),
            characters = listOf(CatalogCredit("char-batman", "Batman")),
            creators = emptyList(),
            issues = emptyList()
        )
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                ComicDetailDialog(
                    comic = comic,
                    profile = E2eTestHarness.fixtureProfile(),
                    library = listOf(comic),
                    onClose = {},
                    onRegister = {},
                    onCover = {},
                    onLogin = {},
                    onShare = {},
                    resolveDetails = { details }
                )
            }
        }
        compose.onNodeWithText("Personagens").performScrollTo().performClick()
        compose.onNodeWithText("Batman").assertIsDisplayed().performClick()
        compose.onNodeWithContentDescription("Mais opções").assertDoesNotExist()
    }

    @Test
    fun f1_t2_moreOptionsMenuWorksInDarkAndLightThemesWithHighFontScale() {
        val comic = E2eTestHarness.fixtureComic()
        var scheme by mutableStateOf("dark")
        compose.setContent {
            E2eThemeHost(
                settings = AppSettings(
                    colorScheme = scheme,
                    reduceTransparency = true,
                    reduceMotion = true,
                    dynamicTypeScale = 150
                )
            ) {
                ComicDetailDialog(
                    comic = comic,
                    profile = E2eTestHarness.fixtureProfile(),
                    library = listOf(comic),
                    onClose = {},
                    onRegister = {},
                    onCover = {},
                    onLogin = {},
                    onShare = {},
                    resolveDetails = { null }
                )
            }
        }
        compose.onNodeWithContentDescription("Mais opções").performClick()
        compose.onNodeWithTag("retained_glass_menu").assertIsDisplayed()
        compose.onNodeWithText("Escolher edição").assertIsDisplayed().assertHasClickAction()
        compose.onNodeWithText("Adicionar a uma lista").assertIsDisplayed().assertHasClickAction()
        compose.runOnIdle { scheme = "light" }
        compose.onNodeWithTag("retained_glass_menu").assertIsDisplayed()
        compose.onNodeWithText("Compartilhar leitura").assertDoesNotExist()
    }

    @Test
    fun f1_t2_disabledCurationActionMenuDoesNotOpenMenuOnClick() {
        val list = E2eTestHarness.fixtureComicList()
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                ListDetailSheet(
                    list = list,
                    onClose = {},
                    onComic = {},
                    onEdit = {},
                    onAdd = {},
                    busy = true
                )
            }
        }
        compose.onNodeWithContentDescription("Opções da lista").performClick()
        compose.onNodeWithTag("retained_glass_menu").assertDoesNotExist()
    }

    // =========================================================================
    // F2 — ShareIos geometric & optical centering inside circular glass button
    // =========================================================================

    @Test
    fun f2_t1_detailShareButtonHasCircular42DpBoundsAndOpensShareSheet() {
        val comic = E2eTestHarness.fixtureComic()
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                ComicDetailDialog(
                    comic = comic,
                    profile = E2eTestHarness.fixtureProfile(),
                    library = listOf(comic),
                    onClose = {},
                    onRegister = {},
                    onCover = {},
                    onLogin = {},
                    onShare = {},
                    resolveDetails = { null }
                )
            }
        }
        val shareBtn = compose.onNodeWithContentDescription("Compartilhar")
        shareBtn.assertIsDisplayed()
        val bounds = shareBtn.getUnclippedBoundsInRoot()
        assertTrue("Share button width >= 42dp (was ${bounds.width})", bounds.width.value >= 41.5f)
        assertTrue("Share button must be square/circular (${bounds.width}x${bounds.height})", abs(bounds.width.value - bounds.height.value) <= 1f)
        shareBtn.performClick()
        compose.onNodeWithTag("social_share_sheet").assertIsDisplayed()
        compose.onNodeWithTag("social_share_close_button").performClick()
        compose.onNodeWithTag("social_share_sheet").assertDoesNotExist()
    }

    @Config(sdk = [31])
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test
    fun f2_t1_detailShareIconInkIsVerticallyAndHorizontallyCenteredInCircle() {
        val comic = E2eTestHarness.fixtureComic()
        var density = Density(1f)
        compose.setContent {
            density = LocalDensity.current
            E2eThemeHost(
                settings = AppSettings(reduceMotion = true, reduceTransparency = true, colorScheme = "light")
            ) {
                ComicDetailDialog(
                    comic = comic,
                    profile = E2eTestHarness.fixtureProfile(),
                    library = listOf(comic),
                    onClose = {},
                    onRegister = {},
                    onCover = {},
                    onLogin = {},
                    onShare = {},
                    resolveDetails = { null }
                )
            }
        }
        val shareBtn = compose.onNodeWithContentDescription("Compartilhar")
        shareBtn.assertIsDisplayed()
        val bmp = shareBtn.windowPixels()
        val metrics = E2eTestHarness.analyzeIconInk(bmp, density, circular = true)
        assertTrue("ShareIos must render visible ink pixels", metrics.inkPixelCount > 10)
        val dxDp = with(density) { abs(metrics.inkBoxCenterXPx - metrics.buttonCenterXPx).toDp().value }
        val dyBoxDp = with(density) { abs(metrics.inkBoxCenterYPx - metrics.buttonCenterYPx).toDp().value }
        val dyMassDp = with(density) { abs(metrics.inkMassCenterYPx - metrics.buttonCenterYPx).toDp().value }
        assertTrue("ShareIos horizontal offset must be <= 0.5dp (was ${dxDp}dp)", dxDp <= 0.5f)
        assertTrue("ShareIos vertical box-center offset must be <= 0.6dp (was ${dyBoxDp}dp)", dyBoxDp <= 0.6f)
        assertTrue("ShareIos optical center-of-mass Y offset must be <= 0.8dp (was ${dyMassDp}dp)", dyMassDp <= 0.8f)
    }

    @Config(sdk = [31])
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test
    fun f2_t1_detailShareIconTopAndBottomPaddingAreBalanced() {
        val comic = E2eTestHarness.fixtureComic()
        var density = Density(1f)
        compose.setContent {
            density = LocalDensity.current
            E2eThemeHost(
                settings = AppSettings(reduceMotion = true, reduceTransparency = true, colorScheme = "dark")
            ) {
                ComicDetailDialog(
                    comic = comic,
                    profile = E2eTestHarness.fixtureProfile(),
                    library = listOf(comic),
                    onClose = {},
                    onRegister = {},
                    onCover = {},
                    onLogin = {},
                    onShare = {},
                    resolveDetails = { null }
                )
            }
        }
        val shareBtn = compose.onNodeWithContentDescription("Compartilhar")
        val bmp = shareBtn.windowPixels()
        val metrics = E2eTestHarness.analyzeIconInk(bmp, density, circular = true)
        assertTrue(metrics.inkPixelCount > 10)
        val topMarginDp = with(density) { metrics.inkTopPx.toDp().value }
        val bottomMarginDp = with(density) { (metrics.boxHeightPx - 1 - metrics.inkBottomPx).toDp().value }
        assertTrue(
            "Top ($topMarginDp dp) and bottom ($bottomMarginDp dp) margins of ShareIos must be balanced within 1.0dp",
            abs(topMarginDp - bottomMarginDp) <= 1.0f
        )
    }

    @Test
    fun f2_t1_sheetToolbarShareButtonIs48DpAndOpensShareFlow() {
        val comic = E2eTestHarness.fixtureComic()
        var shared = false
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                CatalogSheetModal(
                    selectedComic = comic,
                    isExistingInShelf = true,
                    isSheetExpanded = true,
                    appSettings = AppSettings(reduceMotion = true),
                    onUpdateComic = {},
                    onToggleExpand = {},
                    onSave = {},
                    onDelete = {},
                    onDismiss = {},
                    onShareComic = { _, _, _ -> shared = true }
                )
            }
        }
        val shareTag = compose.onNodeWithTag("modal_share_card_button")
        shareTag.assertIsDisplayed()
        val bounds = shareTag.getUnclippedBoundsInRoot()
        assertTrue(bounds.width.value >= 48f - 0.5f)
        assertTrue(bounds.height.value >= 48f - 0.5f)
        shareTag.performClick()
        compose.runOnIdle { assertTrue(shared) }
    }

    @Test
    fun f2_t1_detailShareActionOpensSingleShareSheet() {
        val comic = E2eTestHarness.fixtureComic()
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                ComicDetailDialog(
                    comic = comic,
                    profile = E2eTestHarness.fixtureProfile(),
                    library = listOf(comic),
                    onClose = {},
                    onRegister = {},
                    onCover = {},
                    onLogin = {},
                    onShare = {},
                    resolveDetails = { null }
                )
            }
        }
        compose.onNodeWithContentDescription("Compartilhar").performClick()
        compose.onNodeWithTag("social_share_sheet").assertIsDisplayed()
        compose.onNodeWithTag("social_share_close_button").performClick()
        compose.onNodeWithTag("social_share_sheet").assertDoesNotExist()
    }

    @Config(sdk = [31])
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test
    fun f2_t2_shareButtonRemainsCenteredUnderLargeDynamicFontScale() {
        val comic = E2eTestHarness.fixtureComic()
        var density = Density(1f)
        compose.setContent {
            density = LocalDensity.current
            E2eThemeHost(
                settings = AppSettings(reduceMotion = true, reduceTransparency = true, dynamicTypeScale = 160)
            ) {
                ComicDetailDialog(
                    comic = comic,
                    profile = E2eTestHarness.fixtureProfile(),
                    library = listOf(comic),
                    onClose = {},
                    onRegister = {},
                    onCover = {},
                    onLogin = {},
                    onShare = {},
                    resolveDetails = { null }
                )
            }
        }
        val shareBtn = compose.onNodeWithContentDescription("Compartilhar")
        val bounds = shareBtn.getUnclippedBoundsInRoot()
        assertTrue("Share button width >= 42dp (was ${bounds.width})", bounds.width.value >= 41.5f)
        assertTrue("Share button must be square/circular (${bounds.width}x${bounds.height})", abs(bounds.width.value - bounds.height.value) <= 1f)
        val metrics = E2eTestHarness.analyzeIconInk(shareBtn.windowPixels(), density, circular = true)
        val dyMassDp = with(density) { abs(metrics.inkMassCenterYPx - metrics.buttonCenterYPx).toDp().value }
        assertTrue("ShareIos ink mass center offset at 160% font scale must be <= 0.8dp (was ${dyMassDp}dp)", dyMassDp <= 0.8f)
    }

    @Test
    fun f2_t2_shareButtonIsAccessibleInLightTheme() {
        val comic = E2eTestHarness.fixtureComic()
        compose.setContent {
            E2eThemeHost(
                settings = AppSettings(colorScheme = "light", reduceMotion = true, reduceTransparency = true)
            ) {
                ComicDetailDialog(
                    comic = comic,
                    profile = E2eTestHarness.fixtureProfile(),
                    library = listOf(comic),
                    onClose = {},
                    onRegister = {},
                    onCover = {},
                    onLogin = {},
                    onShare = {},
                    resolveDetails = { null }
                )
            }
        }
        val shareBtn = compose.onNodeWithContentDescription("Compartilhar")
        shareBtn.assertIsDisplayed().assertHasClickAction()
    }

    @Test
    fun f2_t2_shareButtonWorksInReduceTransparencyAndReduceMotionModes() {
        val comic = E2eTestHarness.fixtureComic()
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceTransparency = true, reduceMotion = true)) {
                ComicDetailDialog(
                    comic = comic,
                    profile = E2eTestHarness.fixtureProfile(),
                    library = listOf(comic),
                    onClose = {},
                    onRegister = {},
                    onCover = {},
                    onLogin = {},
                    onShare = {},
                    resolveDetails = { null }
                )
            }
        }
        compose.onNodeWithContentDescription("Compartilhar").performClick()
        compose.onNodeWithTag("social_share_sheet").assertIsDisplayed()
        compose.onNodeWithTag("social_share_close_button").performClick()
        compose.onNodeWithTag("social_share_sheet").assertDoesNotExist()
        compose.onNodeWithTag("comic_detail_page").assertIsDisplayed()
    }

    @Test
    fun f2_t2_shareButtonNotShownOnEntityDetailPages() {
        val comic = E2eTestHarness.fixtureComic()
        val details = CatalogDetails(
            id = "det-2",
            type = "issue",
            title = comic.title,
            image = "",
            banner = "",
            description = "Sinopse",
            publisher = comic.publisher,
            date = "1987",
            url = "",
            covers = emptyList(),
            characters = listOf(CatalogCredit("char-gordon", "James Gordon")),
            creators = emptyList(),
            issues = emptyList()
        )
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                ComicDetailDialog(
                    comic = comic,
                    profile = E2eTestHarness.fixtureProfile(),
                    library = listOf(comic),
                    onClose = {},
                    onRegister = {},
                    onCover = {},
                    onLogin = {},
                    onShare = {},
                    resolveDetails = { details }
                )
            }
        }
        compose.onNodeWithText("Personagens").performScrollTo().performClick()
        compose.onNodeWithText("James Gordon").performClick()
        compose.onNodeWithContentDescription("Compartilhar").assertDoesNotExist()
    }

    @Test
    fun f2_t2_shareButtonDoesNotOverlapBackButtonOnNarrow320DpWidth() {
        val comic = E2eTestHarness.fixtureComic()
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                Box(Modifier.width(320.dp)) {
                    ComicDetailDialog(
                        comic = comic,
                        profile = E2eTestHarness.fixtureProfile(),
                        library = listOf(comic),
                        onClose = {},
                        onRegister = {},
                        onCover = {},
                        onLogin = {},
                        onShare = {},
                        resolveDetails = { null }
                    )
                }
            }
        }
        val backBounds = compose.onNodeWithTag("settings_back_button").getUnclippedBoundsInRoot()
        val shareBounds = compose.onNodeWithContentDescription("Compartilhar").getUnclippedBoundsInRoot()
        assertTrue(
            "Back button (${backBounds.right}) must not overlap Share button (${shareBounds.left})",
            backBounds.right <= shareBounds.left
        )
    }

    // =========================================================================
    // F3 — Liquid Morphing Options Menu & AppleMenuPicker non-Popup fix
    // =========================================================================

    @Test
    fun f3_t1_appleMenuPickerWithHostOpensRetainedGlassMenuAndSelectsOption() {
        compose.setContent {
            var selected by remember { mutableStateOf("RECENT") }
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                AppleMenuPicker(
                    options = listOf(
                        SegmentOption("RECENT", "Mais Recentes", Icons.Default.Schedule),
                        SegmentOption("RATING", "Melhor Avaliação", Icons.Default.Star),
                        SegmentOption("YEAR", "Ano de Lançamento", Icons.Default.CalendarMonth)
                    ),
                    value = selected,
                    onChange = { selected = it }
                )
            }
        }
        compose.onNodeWithText("Mais Recentes").performClick()
        compose.onNodeWithTag("retained_glass_menu").assertIsDisplayed()
        compose.onNodeWithText("Melhor Avaliação").performClick()
        compose.onNodeWithTag("retained_glass_menu").assertDoesNotExist()
        compose.onNodeWithText("Melhor Avaliação").assertIsDisplayed()
    }

    @Test
    fun f3_t1_appleMenuPickerWithoutExplicitHostUsesOneWindowForRetainedGlassMenu() {
        compose.setContent {
            var selected by remember { mutableStateOf("RECENT") }
            E2eThemeHost(
                settings = AppSettings(reduceMotion = true),
                includeMenuOverlay = false
            ) {
                AppleMenuPicker(
                    options = listOf(
                        SegmentOption("RECENT", "Mais Recentes", Icons.Default.Schedule),
                        SegmentOption("RATING", "Melhor Avaliação", Icons.Default.Star)
                    ),
                    value = selected,
                    onChange = { selected = it }
                )
            }
        }
        compose.onNodeWithText("Mais Recentes").performClick()
        compose.onNodeWithTag("retained_glass_menu").assertIsDisplayed()
        // Without an outer host the retained menu needs one focusable window to escape clipping.
        assertEquals(1, compose.onAllNodes(isPopup()).fetchSemanticsNodes().size)
        compose.onNodeWithText("Melhor Avaliação").performClick()
        compose.onNodeWithTag("retained_glass_menu").assertDoesNotExist()
        compose.onNodeWithText("Melhor Avaliação").assertIsDisplayed()
    }

    @Test // EXPECTED-RED (M2): CurationSheet default menus=false swallows AppleMenuPicker clicks
    fun f3_t1_curationSheetDefaultParametersEnableLiquidGlassMenus() {
        compose.setContent {
            var visibility by remember { mutableStateOf("PRIVATE") }
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                CurationSheet(
                    title = "Teste Menu",
                    onClose = {}
                ) {
                    AppleMenuPicker(
                        options = listOf(
                            SegmentOption("PRIVATE", "Privada"),
                            SegmentOption("PUBLIC", "Pública")
                        ),
                        value = visibility,
                        onChange = { visibility = it }
                    )
                }
            }
        }
        compose.onNodeWithText("Privada").performClick()
        compose.onNodeWithTag("retained_glass_menu").assertIsDisplayed()
        compose.onNodeWithText("Pública").performClick()
        compose.onNodeWithText("Pública").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [31])
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun f3_t1_retainedGlassMenuDoesNotRenderDarkScrimBehindMenu() {

        compose.setContent {
            E2eThemeHost(
                settings = AppSettings(reduceMotion = true, reduceTransparency = true, colorScheme = "light"),
                backdropBackground = Color.White,

            ) {
                Box(Modifier.fillMaxSize().testTag("scrim_probe").background(Color.White).padding(top = 140.dp, start = 40.dp)) {
                    AppleMenuPicker(
                        options = listOf(
                            SegmentOption("A", "Opção A"),
                            SegmentOption("B", "Opção B")
                        ),
                        value = "A",
                        onChange = {}
                    )
                }
            }
        }
        compose.onNodeWithText("Opção A").performClick()
        compose.onNodeWithTag("retained_glass_menu").assertIsDisplayed()
        val bmp = compose.onNodeWithTag("scrim_probe").windowPixels()
        // Sample top-left corner well outside the menu bounds: luminance must stay near 1.0 (no dark dim overlay)
        val lum = E2eTestHarness.relativeLuminance(bmp.getPixel(8, 8))
        assertTrue("Background outside RetainedGlassMenu must not be dimmed (lum=$lum)", lum > 0.90)
    }

    @Test
    fun f3_t1_retainedGlassMenuSelectionModeExposesRadioSemanticsAndSingleSelected() {
        compose.setContent {
            var selected by remember { mutableStateOf("A") }
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                AppleMenuPicker(
                    options = listOf(
                        SegmentOption("A", "Primeira"),
                        SegmentOption("B", "Segunda")
                    ),
                    value = selected,
                    onChange = { selected = it }
                )
            }
        }
        compose.onNodeWithText("Primeira").performClick()
        compose.onNodeWithTag("retained_glass_menu").assertIsDisplayed()
        val radioA = compose.onNode(
            SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton) and
                SemanticsMatcher.expectValue(SemanticsProperties.Selected, true)
        )
        val radioB = compose.onNode(
            SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton) and
                SemanticsMatcher.expectValue(SemanticsProperties.Selected, false)
        )
        radioA.assertIsSelected()
        radioB.assertIsNotSelected()
    }

    @Test
    fun f3_t2_retainedGlassMenuReleaseOutsideKeepsLastHoveredValue() {
        var chosen: String? = null
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                Box(Modifier.fillMaxSize().padding(top = 60.dp, start = 40.dp)) {
                    AppleMenuPicker(
                        options = listOf(
                            SegmentOption("A", "Item Alfa"),
                            SegmentOption("B", "Item Beta")
                        ),
                        value = "A",
                        onChange = { chosen = it }
                    )
                }
            }
        }
        compose.onNodeWithText("Item Alfa").performClick()
        val menu = compose.onNodeWithTag("retained_glass_menu")
        menu.assertIsDisplayed()
        menu.performTouchInput {
            down(Offset(width * 0.5f, height * 0.75f))
            moveTo(Offset(-80f, height * 0.75f))
            up()
        }
        assertEquals("B", chosen)
    }

    @Test
    fun f3_t2_retainedGlassMenuDragOutAndReenterCommitsTargetItem() {
        var chosen: String? = null
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                Box(Modifier.fillMaxSize().padding(top = 60.dp, start = 40.dp)) {
                    AppleMenuPicker(
                        options = listOf(
                            SegmentOption("A", "Item Alfa"),
                            SegmentOption("B", "Item Beta")
                        ),
                        value = "A",
                        onChange = { chosen = it }
                    )
                }
            }
        }
        compose.onNodeWithText("Item Alfa").performClick()
        val menu = compose.onNodeWithTag("retained_glass_menu")
        menu.assertIsDisplayed()
        menu.performTouchInput {
            down(Offset(width * 0.5f, height * 0.25f))
            moveTo(Offset(-60f, height * 0.25f))
            moveTo(Offset(width * 0.5f, height * 0.78f))
            up()
        }
        compose.runOnIdle { assertEquals("B", chosen) }
    }

    @Test
    fun f3_t2_retainedGlassMenuSupportsLongListScrollAndLargeFontScale() {
        val options = (1..12).map { SegmentOption("k$it", "Opção Longa $it") }
        var chosen = "k1"
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true, dynamicTypeScale = 150)) {
                Box(Modifier.width(340.dp).padding(top = 24.dp, start = 16.dp)) {
                    AppleMenuPicker(
                        options = options,
                        value = chosen,
                        onChange = { chosen = it }
                    )
                }
            }
        }
        compose.onNodeWithText("Opção Longa 1").performClick()
        compose.onNodeWithTag("retained_glass_menu").assertIsDisplayed()
        compose.onNodeWithText("Opção Longa 12").performScrollTo().performClick()
        compose.runOnIdle { assertEquals("k12", chosen) }
    }

    @Test
    fun f3_t2_retainedGlassMenuDisposesCleanlyWhenAnchorUnmounts() {
        var showAnchor by mutableStateOf(true)
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                if (showAnchor) {
                    AppleMenuPicker(
                        options = listOf(
                            SegmentOption("A", "Item 1"),
                            SegmentOption("B", "Item 2")
                        ),
                        value = "A",
                        onChange = {}
                    )
                }
            }
        }
        compose.onNodeWithText("Item 1").performClick()
        compose.onNodeWithTag("retained_glass_menu").assertIsDisplayed()
        compose.runOnIdle { showAnchor = false }
        compose.onAllNodesWithTag("retained_glass_menu").fetchSemanticsNodes().let { nodes ->
            assertTrue("Menu must dismiss when anchor unmounts", nodes.isEmpty())
        }
    }

    @Test
    fun f3_t2_appleMenuPickerUpdatesOptionsDynamicallyWhenSelectionChanges() {
        compose.setContent {
            var selected by remember { mutableStateOf("A") }
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                AppleMenuPicker(
                    options = listOf(
                        SegmentOption("A", "Primeira"),
                        SegmentOption("B", "Segunda")
                    ),
                    value = selected,
                    onChange = { selected = it }
                )
            }
        }
        compose.onNodeWithText("Primeira").performClick()
        compose.onNodeWithText("Segunda").performClick()
        compose.onNodeWithText("Segunda").performClick()
        compose.onNodeWithTag("retained_glass_menu").assertIsDisplayed()
        compose.onNode(
            SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton) and
                SemanticsMatcher.expectValue(SemanticsProperties.Selected, true)
        ).assertIsSelected()
    }
}
