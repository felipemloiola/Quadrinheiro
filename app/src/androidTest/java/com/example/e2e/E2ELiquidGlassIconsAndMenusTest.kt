package com.example.e2e

import androidx.compose.ui.test.onRoot
import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.printToString
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.MainActivity
import com.example.data.ComicList
import com.example.data.ListComic
import com.example.model.AppSettings
import com.example.model.ComicEntry
import com.example.model.ReaderProfile
import com.example.ui.components.AppleMenuPicker
import com.example.ui.components.CurationSheet
import com.example.ui.components.LiquidGlassMenuHostState
import com.example.ui.components.LiquidGlassMenuItemData
import com.example.ui.components.LiquidGlassMenuOverlayHost
import com.example.ui.components.LiquidGlassMenuRequest
import com.example.ui.components.LiquidMorphingIconButton
import com.example.ui.components.LocalLiquidGlassMenuHost
import com.example.ui.components.LucideIcons
import com.example.ui.components.SegmentOption
import com.example.ui.components.SheetToolbar
import com.example.ui.screens.ComicDetailDialog
import com.example.ui.theme.QuadrinheiroTheme
import com.example.viewmodel.QuadrinheiroViewModel
import com.kyant.backdrop.backdrops.emptyBackdrop
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

/**
 * R1 Instrumented E2E & Visual Screenshot Suite (F1, F2, F3, F5, F9).
 * Captures real SurfaceFlinger PNGs on emulator-5556 and verifies pixel geometry,
 * contrast/scrim neutrality, and opaque-box menu behavior.
 */
@RunWith(AndroidJUnit4::class)
class E2ELiquidGlassIconsAndMenusTest {

    @get:Rule(order = 0)
    val seedRule = E2ESeedRule(
        darkTheme = true,
        completedWelcomeIntro = true,
        guestMode = true,
        reduceMotion = false,
        reduceTransparency = false
    )

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    private fun viewModel(): QuadrinheiroViewModel =
        ViewModelProvider(compose.activity)[QuadrinheiroViewModel::class.java]

    private fun openSeededComicDetail(darkTheme: Boolean) {
        val vm = viewModel()
        val comic = seedRule.seededComics.first()
        val rec = seedRule.seededRecommendations.first().copy(comic = comic)
        compose.runOnIdle {
            vm.updateSettings {
                it.copy(
                    colorScheme = if (darkTheme) "dark" else "light",
                    reduceMotion = false,
                    reduceTransparency = false
                )
            }
            vm.openInfoSynopsisModal(comic, rec)
        }
        compose.waitUntil(5000) {
            compose.onAllNodes(hasTestTag("open_comic_page")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("open_comic_page").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onNodeWithTag("comic_detail_page").isDisplayed() }
        compose.waitForIdle()
    }

    @Test
    fun r9_detailTabsAndActionsFitAndReachCommunity() {
        openSeededComicDetail(darkTheme = true)
        val root = compose.onNodeWithTag("comic_detail_page")
        val action = compose.onNodeWithText("Editar registro", useUnmergedTree = true)
        ScreenshotCapture.captureVerified(compose, "r9_detail_actions", root, action, "dark")
        action.assertCompleteLabel()
        val sections = compose.onNodeWithTag("detail_sections")
        fun revealSections() {
            if (!sections.isDisplayed()) sections.performScrollTo()
            sections.assertIsDisplayed()
        }
        for (label in listOf("Sobre", "Personagens", "Equipe", "Comunidade")) {
            revealSections()
            val inSections = hasAnyAncestor(hasTestTag("detail_sections"))
            val picker = compose.onNode(hasTestTag("adaptive_section_button") and inSections)
            if (picker.isDisplayed()) {
                picker.performClick()
                val menu = hasAnyAncestor(hasTestTag("retained_glass_menu"))
                compose.onNode(hasText(label) and menu, useUnmergedTree = true)
                    .assertIsDisplayed().assertCompleteLabel()
                compose.onNode(hasText(label) and hasClickAction() and menu).performClick()
                revealSections()
                compose.onNode(hasTestTag("adaptive_section_button") and inSections and
                    SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, label)).assertIsDisplayed()
            } else {
                compose.onNode(hasText(label) and inSections, useUnmergedTree = true)
                    .assertIsDisplayed().assertCompleteLabel(singleLine = true)
                compose.onNode(hasText(label) and inSections and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
                    .performClick()
                revealSections()
                compose.onNode(hasText(label) and inSections and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
                    .assertIsSelected()
            }
        }
        ScreenshotCapture.captureVerified(compose, "r9_detail_community_selected", root,
            compose.onNode(hasText("Comunidade") and hasAnyAncestor(hasTestTag("detail_sections")), useUnmergedTree = true), "dark")
    }

    @Test
    fun r1_detailHeaderClosedAndShareIconCentering_darkAndLight() {
        // Dark capture
        openSeededComicDetail(darkTheme = true)
        ScreenshotCapture.capture(compose, "r1_detail_header_closed_dark", settleMs = 550L)

        val shareNode = compose.onNode(
            hasContentDescription("Compartilhar") and hasAnyAncestor(hasTestTag("comic_detail_page"))
        ).assertIsDisplayed()
        val shareBounds = shareNode.getUnclippedBoundsInRoot()
        val shareW = (shareBounds.right - shareBounds.left).value
        val shareH = (shareBounds.bottom - shareBounds.top).value
        assertTrue("Expected square share button >=42dp, got ${shareW}x$shareH", shareW in 42f..48f && abs(shareW - shareH) <= 1.5f)

        // Pixel-level centering check (use opaque mode briefly so glass highlights don't skew edge contrast)
        compose.runOnIdle { viewModel().updateSettings { it.copy(reduceTransparency = true) } }
        compose.waitForIdle()
        val density = compose.density.density
        val shareInk = PixelInspector.analyzeCircularIconInk(shareNode)
        assertTrue("Expected ShareIos glyph ink pixels > 15, got ${shareInk.inkCount}", shareInk.inkCount > 15)
        val dxDp = (shareInk.centerX - shareInk.containerCenterX) / density
        val dyDp = (shareInk.centerY - shareInk.containerCenterY) / density

        val moreNode = compose.onNode(
            hasContentDescription("Mais opções") and hasAnyAncestor(hasTestTag("comic_detail_page"))
        ).assertIsDisplayed()
        val morePeaks = PixelInspector.horizontalDotPeaksCount(moreNode)
        val moreInk = PixelInspector.analyzeCircularIconInk(moreNode)

        // Hardware-rendered light glyph, sampled separately from the dark glyph and bezel.
        compose.runOnIdle { viewModel().updateSettings { it.copy(colorScheme = "light") } }
        compose.waitForIdle()
        val lightInk = PixelInspector.analyzeCircularIconInk(shareNode)
        assertTrue("Light ShareIos glyph has insufficient contrast", lightInk.inkCount > 10)
        val lightMassOffset = abs(lightInk.inkMassCenterY - lightInk.containerCenterY) / density
        assertTrue("Light ShareIos mass center offset is ${lightMassOffset}dp", lightMassOffset <= .8f)

        // Light capture (restore real Liquid Glass)
        compose.runOnIdle {
            viewModel().updateSettings { it.copy(colorScheme = "light", reduceTransparency = false) }
        }
        ScreenshotCapture.capture(compose, "r1_detail_header_closed_light", settleMs = 550L)

        assertTrue(
            "ShareIos horizontal offset ${dxDp}dp exceeds 0.6dp (inkCenter=${shareInk.centerX}, boxCenter=${shareInk.containerCenterX})",
            abs(dxDp) <= 0.6f
        )
        assertTrue(
            "ShareIos vertical offset ${dyDp}dp exceeds 0.9dp (inkCenter=${shareInk.centerY}, boxCenter=${shareInk.containerCenterY})",
            abs(dyDp) <= 0.9f
        )
        assertEquals("Expected 3 horizontal dot peaks in More icon", 3, morePeaks)
        assertTrue(
            "Expected horizontal 3-dot ellipsis wider than tall, got ${moreInk.width}x${moreInk.height}",
            moreInk.width > moreInk.height
        )
    }

    @Test
    fun r1_detailMoreMenuOpen_darkAndLight_anchorsOverTrigger() {
        openSeededComicDetail(darkTheme = true)
        val trigger = compose.onNode(
            hasContentDescription("Mais opções") and hasAnyAncestor(hasTestTag("comic_detail_page"))
        )
        val triggerBounds = trigger.getUnclippedBoundsInRoot()
        val triggerX = (triggerBounds.left + triggerBounds.right) / 2
        val triggerY = (triggerBounds.top + triggerBounds.bottom) / 2
        trigger.performClick()
        compose.onNodeWithTag("retained_glass_menu").assertIsDisplayed()
        compose.onNode(hasText("Por que esta HQ?") and hasAnyAncestor(hasTestTag("retained_glass_menu"))).assertIsDisplayed()
        compose.onNode(hasText("Escolher edição") and hasAnyAncestor(hasTestTag("retained_glass_menu"))).assertIsDisplayed()
        compose.onNode(hasText("Adicionar a uma lista") and hasAnyAncestor(hasTestTag("retained_glass_menu"))).assertIsDisplayed()
        compose.onNode(hasText("Compartilhar leitura") and hasAnyAncestor(hasTestTag("retained_glass_menu"))).assertDoesNotExist()
        ScreenshotCapture.capture(compose, "r1_detail_more_menu_open_dark", settleMs = 550L)

        val menuBounds = compose.onNodeWithTag("retained_glass_menu").getUnclippedBoundsInRoot()
        // The settled panel covers the faded trigger, so its pixels belong to the menu.
        assertTrue(
            "Menu should cover the trigger center",
            triggerX in menuBounds.left..menuBounds.right && triggerY in menuBounds.top..menuBounds.bottom
        )

        // Light capture
        compose.runOnIdle { viewModel().updateSettings { it.copy(colorScheme = "light") } }
        compose.waitForIdle()
        // Re-open if theme update dismissed menu
        if (compose.onAllNodes(hasTestTag("retained_glass_menu")).fetchSemanticsNodes().isEmpty()) {
            compose.onNode(
                hasContentDescription("Mais opções") and hasAnyAncestor(hasTestTag("comic_detail_page"))
            ).performClick()
            compose.onNodeWithTag("retained_glass_menu").assertIsDisplayed()
        }
        ScreenshotCapture.capture(compose, "r1_detail_more_menu_open_light", settleMs = 550L)

        assertEquals(1, compose.onAllNodes(hasTestTag("retained_glass_menu")).fetchSemanticsNodes().size)
    }

    @Test
    fun r1_shelfSortMenuOpen_capturesAndSelectsSort() {
        val vm = viewModel()
        compose.runOnIdle {
            vm.switchMainTab("shelf")
            vm.setShelfSection("shelf")
        }
        compose.onNodeWithText("Mais Recentes").assertIsDisplayed().performClick()
        compose.onNodeWithTag("retained_glass_menu").assertIsDisplayed()
        compose.onNodeWithText("Melhor Avaliação").assertIsDisplayed()
        compose.onNodeWithText("Título (A–Z)").assertIsDisplayed()
        ScreenshotCapture.capture(compose, "r1_shelf_sort_menu_open", settleMs = 550L)

        compose.onNode(
            hasText("Melhor Avaliação") and hasAnyAncestor(hasTestTag("retained_glass_menu"))
        ).performClick()
        compose.runOnIdle { assertEquals("RATING", vm.shelfSort.value) }
    }

    @Test
    fun shelfSummaryAndFiltersReflectTheDisplayedBooks() {
        val vm = viewModel()
        compose.runOnIdle {
            vm.switchMainTab("shelf")
            vm.setShelfSection("shelf")
            vm.setShelfStatus("ALL")
            vm.setShelfGenre("Todos")
        }
        compose.onNodeWithTag("shelf_summary").assertIsDisplayed()
        compose.onNodeWithContentDescription("Filtros e visualização").performClick()
        compose.onNodeWithTag("shelf_filters_sheet").assertIsDisplayed()
        compose.onNodeWithText("Todas as editoras e formatos").assertIsSelected()
        compose.onNodeWithText("Mangás").performScrollTo().performClick().assertIsSelected()
        compose.runOnIdle { assertEquals("Mangás", vm.shelfGenre.value) }
        compose.onNode(hasText("Limpar filtros") and hasAnyAncestor(hasTestTag("shelf_filters_sheet")))
            .performScrollTo().performClick()
        compose.runOnIdle { assertEquals("Todos", vm.shelfGenre.value) }
        compose.onNode(hasContentDescription("Fechar") and hasAnyAncestor(isDialog())).performClick()
        compose.onNodeWithTag("shelf_summary").assertIsDisplayed()
    }

    @Test
    fun heldShelfSortShowsOneSelectedLabelAndTracksTheFinger() {
        val vm = viewModel()
        compose.runOnIdle {
            vm.switchMainTab("shelf")
            vm.setShelfSection("shelf")
            vm.setShelfSort("RECENT")
        }
        val trigger = compose.onNodeWithText("Mais Recentes")
        val origin = trigger.fetchSemanticsNode().boundsInRoot.center
        val root = compose.onRoot()
        root.performTouchInput { down(origin) }
        compose.mainClock.advanceTimeBy(800L)
        try {
            val panel = compose.onNodeWithTag("retained_glass_menu").assertIsDisplayed()
            compose.onNodeWithText("Mais Recentes").assertIsSelected()
            ScreenshotCapture.captureVerified(compose, "held-shelf-sort", panel, compose.onNodeWithText("Melhor Avaliação"))
            val next = compose.onNodeWithText("Melhor Avaliação").fetchSemanticsNode().boundsInRoot.center
            root.performTouchInput { moveTo(next); up() }
            compose.runOnIdle { assertEquals("RATING", vm.shelfSort.value) }
        } finally {
            // A failed intermediate assertion must not leave a pointer pressed in later tests.
            runCatching { root.performTouchInput { cancel() } }
        }
    }

    @Test
    fun shelfSortCommitsLastValidRowWhenTheFingerLeaves() {
        val vm = viewModel()
        compose.runOnIdle {
            vm.switchMainTab("shelf")
            vm.setShelfSection("shelf")
            vm.setShelfSort("RECENT")
        }
        val root = compose.onRoot()
        fun holdAndLeave(trigger: String, first: String, final: String? = null) {
            val origin = compose.onNodeWithText(trigger).fetchSemanticsNode().boundsInRoot.center
            root.performTouchInput { down(origin) }
            compose.mainClock.advanceTimeBy(800L)
            try {
                val panel = compose.onNodeWithTag("retained_glass_menu").assertIsDisplayed()
                val bounds = panel.fetchSemanticsNode().boundsInRoot
                val row = compose.onNodeWithText(first).fetchSemanticsNode().boundsInRoot.center
                val outside = row.copy(x = if (bounds.left > 30f) bounds.left - 20f else bounds.right + 20f)
                root.performTouchInput { moveTo(row); moveTo(outside) }
                if (final != null) {
                    val destination = compose.onNodeWithText(final).fetchSemanticsNode().boundsInRoot.center
                    root.performTouchInput { moveTo(destination) }
                }
                ScreenshotCapture.capture(compose, "editorial-menu-${if (final == null) "outside" else "returned"}")
                root.performTouchInput { up() }
            } finally { runCatching { root.performTouchInput { cancel() } } }
        }
        holdAndLeave("Mais Recentes", "Melhor Avaliação")
        compose.runOnIdle { assertEquals("RATING", vm.shelfSort.value) }
        holdAndLeave("Melhor Avaliação", "Mais Recentes", "Título (A–Z)")
        compose.onNodeWithText("Título (A–Z)").assertIsDisplayed()
    }

    @Test
    fun exploreSegmentTracksBeforePublishingTheDestination() {
        val vm = viewModel()
        compose.runOnIdle { vm.switchMainTab("explore") }
        val discover = compose.onNodeWithText("Descobrir")
        val community = compose.onNodeWithText("Comunidade")
        discover.assertIsSelected()
        val start = community.fetchSemanticsNode().boundsInRoot.center
        val across = discover.fetchSemanticsNode().boundsInRoot.center
        val root = compose.onRoot()
        root.performTouchInput { down(start) }
        try {
            android.os.SystemClock.sleep(250)
            ScreenshotCapture.capture(compose, "explore-segmento-pressionado", settleMs = 480L)
            root.performTouchInput {
                for (step in 1..8) moveTo(start + (across - start) * (step / 8f), 32L)
            }
            ScreenshotCapture.capture(compose, "explore-segmento-em-arrasto", settleMs = 320L)
            discover.assertIsSelected()
            root.performTouchInput {
                for (step in 1..8) moveTo(across + (start - across) * (step / 8f), 32L)
                up()
            }
            community.assertIsSelected()
            ScreenshotCapture.capture(compose, "explore-comunidade-selecionada", settleMs = 360L)
        } finally { runCatching { root.performTouchInput { cancel() } } }
    }

    @Test
    fun favoritePublisherCommitsOutsideAndKeepsItsCheckedValue() {
        val vm = viewModel()
        compose.runOnIdle {
            vm.updateProfile { it.copy(favoriteUniverse = "DC / Vertigo") }
            vm.switchMainTab("profile")
        }
        compose.onNodeWithText("Editar perfil").performClick()
        val editor = compose.onNodeWithTag("profile_editor")
        editor.performScrollToNode(hasTestTag("favorite_universe_picker"))
        val picker = hasAnyAncestor(hasTestTag("favorite_universe_picker"))
        val menu = hasAnyAncestor(hasTestTag("retained_glass_menu"))
        val trigger = compose.onNode(hasText("DC / Vertigo") and picker).assertIsDisplayed()
        val root = compose.onRoot()
        val origin = trigger.fetchSemanticsNode().boundsInRoot.center
        root.performTouchInput { down(origin) }
        compose.mainClock.advanceTimeBy(800L)
        try {
            val panel = compose.onNodeWithTag("retained_glass_menu").assertIsDisplayed()
            val bounds = panel.fetchSemanticsNode().boundsInRoot
            val marvel = compose.onNode(hasText("Marvel") and menu).fetchSemanticsNode().boundsInRoot.center
            val outside = marvel.copy(x = if (bounds.left > 30f) bounds.left - 20f else bounds.right + 20f)
            root.performTouchInput { moveTo(marvel, 260L); moveTo(outside, 320L) }
            ScreenshotCapture.capture(compose, "editora-pressao-fora", settleMs = 480L)
            root.performTouchInput { up() }
            compose.onNode(hasText("Marvel") and picker).assertIsDisplayed().performClick()
            val checked = compose.onNode(hasText("Marvel") and menu)
            checked.assertIsSelected()
            ScreenshotCapture.capture(compose, "editora-valor-reaberto", settleMs = 360L)
            checked.performClick()
            editor.performScrollToNode(hasTestTag("save_profile"))
            compose.onNodeWithTag("save_profile").assertIsEnabled().performClick()
            // Saving now awaits the session-scoped commit. Compose idleness does not
            // include the view model's storage or reservation jobs.
            compose.waitUntil(5_000) { vm.profile.value.favoriteUniverse == "Marvel" }
            compose.runOnIdle { assertEquals("Marvel", vm.profile.value.favoriteUniverse) }
        } finally { runCatching { root.performTouchInput { cancel() } } }
    }

    @Test
    fun r1_curationApplePickerOpen_usesRetainedGlassMenu() {
        val vm = viewModel()
        compose.runOnIdle {
            vm.switchMainTab("shelf")
            vm.setShelfSection("lists")
        }
        compose.waitUntil(5000) {
            compose.onAllNodes(hasTestTag("lists_page")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Criar lista").assertIsDisplayed().performClick()
        compose.waitUntil(5000) {
            compose.onAllNodes(hasTestTag("list_editor_items")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("list_editor_items").performScrollToNode(hasText("Visibilidade da lista"))
        compose.onNodeWithText("Visibilidade da lista").assertIsDisplayed().performClick()
        compose.onNodeWithTag("retained_glass_menu").assertIsDisplayed()
        ScreenshotCapture.capture(compose, "r1_curation_apple_picker_open", settleMs = 550L)

        compose.onNode(
            hasText("Privada") and hasAnyAncestor(hasTestTag("retained_glass_menu"))
        ).assertIsSelected()
    }

    @Test
    fun r1_favoriteComicAndCharacterPickers_andPopulatedSlotMenu() {
        val vm = viewModel()
        compose.runOnIdle { vm.switchMainTab("profile") }
        val profileList = compose.onNodeWithTag("reader_profile")

        // 1. Empty favorite comic picker
        profileList.performScrollToNode(hasTestTag("favorite-comic-0"))
        compose.onNodeWithContentDescription("Escolher HQ favorita 1").performClick()
        val comicTitle = compose.onNodeWithText("HQ favorita", useUnmergedTree = true)
        compose.waitUntil(5_000) { comicTitle.isDisplayed() }
        ScreenshotCapture.captureVerified(compose, "r1_favorite_comic_picker", compose.onNode(isDialog()), comicTitle)

        val comicPickerUsesPopup = compose.onAllNodes(isPopup()).fetchSemanticsNodes().isNotEmpty()
        compose.onNode(
            hasText("Batman: Ano Um") and hasText("Frank Miller, David Mazzucchelli", substring = true)
        ).performClick()
        compose.runOnIdle {
            assertTrue(vm.appSettings.value.profileFavoriteComicIds.contains("e2e-batman-ano-um"))
        }

        // 2. Populated favorite slot menu
        compose.onNode(
            hasAnyAncestor(hasTestTag("favorite-comic-0")) and hasClickAction()
        ).performClick()
        val replaceArtwork = compose.onNodeWithText("Trocar HQ")
        compose.waitUntil(5_000) { replaceArtwork.isDisplayed() }
        compose.onNodeWithText("Remover dos favoritos").assertIsDisplayed()
        ScreenshotCapture.captureVerified(
            compose, "r1_favorite_slot_menu", compose.onNodeWithTag("retained_glass_menu"),
            compose.onNodeWithText("Trocar HQ", useUnmergedTree = true)
        )

        // Close artwork/slot sheet cleanly via Trocar HQ -> Fechar
        replaceArtwork.performClick()
        compose.waitUntil(5_000) { comicTitle.isDisplayed() }
        compose.onNodeWithContentDescription("Fechar").assertIsDisplayed().performClick()
        compose.waitUntil(5_000) { compose.onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }

        // 3. Favorite character picker
        // Place the characters section above the floating reading accessory before tapping.
        profileList.performScrollToIndex(2)
        compose.onNodeWithTag("favorite-character-0").performClick()
        val characterTitle = compose.onNodeWithText("Personagem favorito", useUnmergedTree = true)
        compose.waitUntil(5_000) { characterTitle.isDisplayed() }
        compose.onNode(hasSetTextAction()).performTextInput("Batman")
        val bruce = hasText("Batman (Bruce Wayne)") and hasClickAction()
        val terry = hasText("Batman (Terry McGinnis)") and hasClickAction()
        try {
            compose.waitUntil(8_000) { compose.onNode(bruce).isDisplayed() }
        } catch (failure: androidx.compose.ui.test.ComposeTimeoutException) {
            runCatching {
                ScreenshotCapture.capture(compose, "r1_favorite_character_picker_timeout", settleMs = 0L)
                failure.addSuppressed(AssertionError(compose.onNode(isDialog()).printToString()))
            }
            throw failure
        }
        ScreenshotCapture.captureVerified(
            compose, "r1_favorite_character_picker", compose.onNode(isDialog()),
            characterTitle
        )
        compose.onNode(bruce).assertIsDisplayed()
        compose.onNodeWithTag("profile_favorite_picker_results").performScrollToNode(terry)
        compose.onNode(terry).performClick()
        compose.waitUntil(5000) {
            vm.appSettings.value.profileFavoriteCharacters == listOf("Batman (Terry McGinnis)")
        }
        assertEquals(listOf("e2e-batman-ano-um"), vm.appSettings.value.profileFavoriteComicIds)
        assertTrue(!comicPickerUsesPopup)
    }

    @Test
    fun r8_favoriteCharacterSelectionPersistsAcrossTwentyPickerCycles() {
        val vm = viewModel()
        val existingComic = "e2e-batman-ano-um"
        val bruce = "Batman (Bruce Wayne)"
        val profileList = compose.onNodeWithTag("reader_profile")
        val characterSlot = compose.onNodeWithTag("favorite-character-0")
        val result = hasText(bruce) and hasClickAction()
        val pickerTitle = "Personagem favorito"
        compose.runOnIdle { vm.switchMainTab("profile") }

        for (reduced in listOf(false, true)) {
            repeat(10) { cycle ->
                compose.runOnIdle {
                    vm.updateSettings {
                        it.copy(
                            reduceMotion = reduced,
                            profileFavoriteComicIds = listOf(existingComic),
                            profileFavoriteCharacters = emptyList(),
                            profileShowcaseDetails = emptyMap()
                        )
                    }
                }
                // Semantics can expose a partially visible slot behind the reading accessory.
                profileList.performScrollToIndex(2)
                if (cycle == 0) {
                    characterSlot.performClick()
                    compose.waitUntil(5_000) { compose.onNodeWithText(pickerTitle).isDisplayed() }
                    compose.onNodeWithContentDescription("Fechar").performClick()
                    compose.waitUntil(3000) {
                        compose.onAllNodesWithText(pickerTitle).fetchSemanticsNodes().isEmpty()
                    }
                    assertEquals(emptyList<String>(), vm.appSettings.value.profileFavoriteCharacters)
                }
                characterSlot.performClick()
                // The end-to-end flow above covers the IME. Keep these cycles focused on selection and persistence.
                compose.onNode(hasSetTextAction()).performSemanticsAction(SemanticsActions.SetText) { replace ->
                    replace(AnnotatedString("Batman"))
                }
                try {
                    compose.waitUntil(5000) {
                        compose.onAllNodes(result).fetchSemanticsNodes().isNotEmpty()
                    }
                } catch (failure: androidx.compose.ui.test.ComposeTimeoutException) {
                    runCatching {
                        ScreenshotCapture.capture(compose, "r8_favorite_timeout_${reduced}_${cycle + 1}", settleMs = 0L)
                        failure.addSuppressed(AssertionError(compose.onNode(isDialog()).printToString()))
                    }
                    throw failure
                }
                compose.onNode(result).performClick()
                compose.waitUntil(3000) {
                    compose.onAllNodesWithText(pickerTitle).fetchSemanticsNodes().isEmpty()
                }
                assertEquals("Modo reduzido=$reduced, ciclo=${cycle + 1}", listOf(bruce),
                    vm.appSettings.value.profileFavoriteCharacters)
                assertEquals(listOf(existingComic), vm.appSettings.value.profileFavoriteComicIds)
                characterSlot.assertIsDisplayed()
            }
        }
        profileList.performScrollToNode(hasTestTag("favorite-character-0"))
        // Invoke the slot action rather than injecting a tap where the fixed reading accessory may overlap it.
        compose.onNodeWithTag("favorite-character-0").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithText("Escolher arte").assertIsDisplayed().performClick()
        val artworkTitle = compose.onNodeWithText("Imagem do personagem")
        try {
            compose.waitUntil(5_000) { artworkTitle.isDisplayed() }
        } catch (failure: androidx.compose.ui.test.ComposeTimeoutException) {
            runCatching { ScreenshotCapture.capture(compose, "r8_favorite_artwork_timeout", settleMs = 0) }
            throw failure
        }
        ScreenshotCapture.capture(compose, "r8_favorite_character_artwork", settleMs = 300)
    }
}

@RunWith(AndroidJUnit4::class)
class E2ELiquidGlassMenusIsolatedTest {

    @get:Rule val frameGate = IsolatedBackdropFrameRule()

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun sheetToolbar_centersTitleAndSeparatesActionsAtLargeScale() {
        val scale = androidx.compose.runtime.mutableFloatStateOf(1f)
        compose.setContent {
            QuadrinheiroTheme(AppSettings(colorScheme = "light")) {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, scale.floatValue)) {
                    SheetToolbar(
                        title = "Registrar HQ", closeTag = "close", shareTag = "share",
                        onClose = {}, onShare = {}, onSave = {}, expandLabel = "Expandir",
                        onToggleExpand = {}, modifier = Modifier.width(344.dp)
                    )
                }
            }
        }
        for (fontScale in listOf(1f, 1.6f)) {
            compose.runOnIdle { scale.floatValue = fontScale }
            val title = compose.onNodeWithText("Registrar HQ").assertIsDisplayed().getUnclippedBoundsInRoot()
            val close = compose.onNodeWithTag("close").getUnclippedBoundsInRoot()
            val share = compose.onNodeWithTag("share").getUnclippedBoundsInRoot()
            val save = compose.onNodeWithTag("modal_header_save_button").getUnclippedBoundsInRoot()
            assertEquals((close.left + save.right).value, (title.left + title.right).value, 1f)
            assertTrue(share.right <= save.left)
            assertTrue(if (fontScale == 1f) title.right <= share.left else title.top >= share.bottom)
        }
    }

    @Test
    fun sheetToolbar_shareGlyphStaysCenteredInItsTouchTarget() {
        compose.setContent {
            QuadrinheiroTheme(AppSettings(colorScheme = "dark")) {
                Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = androidx.compose.ui.Alignment.Center) {
                    SheetToolbar(
                        title = "Registro de leitura",
                        closeTag = "toolbar_close",
                        shareTag = "toolbar_share",
                        onClose = {},
                        onShare = {},
                        expandLabel = "Expandir",
                        onToggleExpand = {}
                    )
                }
            }
        }
        val share = compose.onNodeWithTag("toolbar_share").assertIsDisplayed()
        val bounds = share.getUnclippedBoundsInRoot()
        assertEquals(48f, (bounds.right - bounds.left).value, 0.5f)
        assertEquals(48f, (bounds.bottom - bounds.top).value, 0.5f)
        val ink = PixelInspector.displayedIconInk(compose, share)
        val density = compose.density.density
        val dx = (ink.centerX - ink.containerCenterX) / density
        val dy = (ink.centerY - ink.containerCenterY) / density
        assertTrue("Share glyph should be visible", ink.inkCount > 15)
        assertTrue("Toolbar share center offset was ($dx, $dy)dp", abs(dx) <= 0.6f && abs(dy) <= 0.9f)
    }

    @Test
    fun morphingMoreIcon_hasThreeHorizontalDotsDuringExpansionAndReturn() {
        val host = LiquidGlassMenuHostState()
        compose.setContent {
            QuadrinheiroTheme(AppSettings(colorScheme = "dark", reduceTransparency = true)) {
                CompositionLocalProvider(LocalLiquidGlassMenuHost provides host) {
                    Box(Modifier.fillMaxSize().background(Color.Black).padding(24.dp)) {
                        LiquidMorphingIconButton(
                            icon = LucideIcons.MoreEllipsis,
                            contentDescription = "Mais opções",
                            onClick = {},
                            menuId = "ellipsis"
                        )
                    }
                }
            }
        }
        val icon = compose.onNodeWithContentDescription("Mais opções").assertIsDisplayed()
        fun assertDots(label: String) {
            val pixels = compose.onNodeWithContentDescription("Mais opções", useUnmergedTree = true)
                .captureToImage().toPixelMap()
            val columns = BooleanArray(pixels.width)
            var minY = pixels.height
            var maxY = -1
            for (x in 0 until pixels.width) {
                for (y in 0 until pixels.height) {
                    val color = pixels[x, y]
                    // On this dark opaque surface, the pressed ripple remains below the
                    // 50%-opacity white glyph at the furthest sampled expansion.
                    if (minOf(color.red, color.green, color.blue) >= 0.45f) {
                        columns[x] = true
                        minY = minOf(minY, y)
                        maxY = maxOf(maxY, y)
                    }
                }
            }
            val dotCount = columns.indices.count { columns[it] && (it == 0 || !columns[it - 1]) }
            assertEquals("Three separate dots $label", 3, dotCount)
            val width = columns.indexOfLast { it } - columns.indexOfFirst { it } + 1
            assertTrue("Dots should share a horizontal axis $label", width > 3 * (maxY - minY + 1))
        }
        compose.mainClock.autoAdvance = false
        try {
            icon.performTouchInput { down(center) }
            compose.mainClock.advanceTimeBy(96)
            assertDots("during pressure")
            icon.performTouchInput { up() }
        } finally {
            compose.mainClock.autoAdvance = true
        }
        for (progress in listOf(0f, 0.10f, 0.18f, 0.10f, 0f)) {
            compose.runOnIdle {
                host.morphingMenuId = "ellipsis"
                host.activeMenuProgress = progress
            }
            assertDots("at progress $progress")
        }
    }

    @Test
    fun appleMenuPicker_withoutOuterMenuHost_usesOneFocusableRetainedMenuAndReopens() {
        val selected = mutableStateOf(0)
        compose.setContent {
            QuadrinheiroTheme(AppSettings(colorScheme = "dark", reduceMotion = true)) {
                Box(Modifier.fillMaxSize().padding(24.dp)) {
                    AppleMenuPicker(
                        options = listOf(
                            SegmentOption(0, "Mais Recentes"),
                            SegmentOption(1, "Título (A–Z)")
                        ),
                        value = selected.value,
                        onChange = { selected.value = it }
                    )
                }
            }
        }
        // Exercise entry focus in keyboard mode. Touch activation need not show input focus.
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_TAB)
        compose.onNodeWithText("Mais Recentes").assertIsFocused()
        instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_ENTER)
        // The local host needs a focusable window so the menu can escape ancestor clipping.
        compose.onNodeWithTag("retained_glass_menu").assertIsDisplayed()
        assertEquals(1, compose.onAllNodes(isPopup()).fetchSemanticsNodes().size)
        assertEquals(1, compose.onAllNodes(hasTestTag("retained_glass_menu")).fetchSemanticsNodes().size)
        val selectedRow = hasText("Mais Recentes") and hasAnyAncestor(hasTestTag("retained_glass_menu"))
        compose.onNode(selectedRow).assertIsSelected()
        val focused = SemanticsMatcher.expectValue(SemanticsProperties.Focused, true)
        compose.waitUntil(3000) { compose.onAllNodes(selectedRow and focused).fetchSemanticsNodes().size == 1 }
        compose.onNode(hasText("Título (A–Z)") and hasAnyAncestor(hasTestTag("retained_glass_menu")))
            .performClick()
        compose.runOnIdle { assertEquals(1, selected.value) }
        compose.onNodeWithTag("retained_glass_menu").assertDoesNotExist()
        compose.onNodeWithText("Título (A–Z)").performClick()
        compose.onNode(hasText("Título (A–Z)") and hasAnyAncestor(hasTestTag("retained_glass_menu")))
            .assertIsSelected()
    }

    @Test
    fun listItemOptionsStayHorizontalThroughOpening() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val comics = E2EFixtures.sampleComics(E2EFixtures.ensureLocalCovers(context))
        val list = E2EFixtures.sampleLists(comics).first()
        val entryKey = list.items.first().key
        compose.setContent {
            val scope = androidx.compose.runtime.rememberCoroutineScope()
            val controller = remember {
                com.example.data.CurationController(context, scope, { "guest_local" }, {})
            }
            QuadrinheiroTheme(AppSettings(colorScheme = "dark", reduceTransparency = true)) {
                com.example.ui.components.ListEditor(
                    initial = list, library = comics, controller = controller,
                    searchCatalog = null, onOpenComic = {}, onClose = {}
                )
            }
        }
        compose.onNodeWithTag("list_editor_items").performScrollToKey(entryKey)
        val icon = compose.onNodeWithTag("list_item_options_$entryKey").assertIsDisplayed()
        val rest = PixelInspector.displayedIconInk(compose, icon)
        assertTrue("Horizontal at rest: $rest", rest.maxX - rest.minX > rest.maxY - rest.minY)
        compose.mainClock.autoAdvance = false
        try {
            icon.performClick()
            compose.mainClock.advanceTimeBy(48L)
            val mid = PixelInspector.displayedIconInk(compose, icon)
            val width = mid.maxX - mid.minX + 1
            val height = mid.maxY - mid.minY + 1
            assertTrue("Ink while opening: $mid", mid.inkCount > 4)
            assertTrue("Horizontal while opening: $mid", width > height * 1.6f &&
                height <= (rest.maxY - rest.minY + 1) * 1.25f)
        } finally {
            compose.mainClock.autoAdvance = true
        }
        compose.onNodeWithTag("retained_glass_menu").assertIsDisplayed()
    }

    @Test
    fun curationSheet_defaultMenusParameter_hostsRetainedGlassMenu() {
        val selected = mutableStateOf(0)
        compose.setContent {
            QuadrinheiroTheme(AppSettings(colorScheme = "dark", reduceMotion = true)) {
                CurationSheet(title = "Preferências", onClose = {}) {
                    AppleMenuPicker(
                        options = listOf(
                            SegmentOption(0, "Privada"),
                            SegmentOption(1, "Pública")
                        ),
                        value = selected.value,
                        onChange = { selected.value = it }
                    )
                }
            }
        }
        compose.onNodeWithText("Privada").performClick()
        // Expected-Red on 8fb14b9 until M2 enables menus=true by default in CurationSheet
        compose.onNodeWithTag("retained_glass_menu").assertIsDisplayed()
    }

    @Test
    fun retainedGlassMenu_noDarkScrimBehindMenuOverPureWhiteBackdrop() {
        lateinit var host: LiquidGlassMenuHostState
        compose.setContent {
            QuadrinheiroTheme(AppSettings(colorScheme = "light", reduceMotion = true)) {
                host = remember { LiquidGlassMenuHostState() }
                Box(Modifier.fillMaxSize()) {
                    LiquidGlassTestShell(
                        appSettings = AppSettings(colorScheme = "light", reduceMotion = true),
                        backdropColor = Color.White,
                        provideMenuHost = false
                    ) {
                        LiquidGlassMenuOverlayHost(host, emptyBackdrop(), Modifier.fillMaxSize())
                    }
                }
            }
        }
        compose.runOnIdle {
            host.showMenu(
                LiquidGlassMenuRequest(
                    id = "scrim_probe",
                    anchorBounds = androidx.compose.ui.unit.IntRect(260, 260, 380, 320),
                    items = listOf(
                        LiquidGlassMenuItemData("Item A") {},
                        LiquidGlassMenuItemData("Item B") {}
                    ),
                    onDismiss = {},
                    selectionMenu = true
                )
            )
        }
        val bounds = compose.onNodeWithTag("retained_glass_menu").assertIsDisplayed().getUnclippedBoundsInRoot()
        val rectPx = with(compose.density) {
            androidx.compose.ui.geometry.Rect(
                bounds.left.toPx(),
                bounds.top.toPx(),
                bounds.right.toPx(),
                bounds.bottom.toPx()
            )
        }
        PixelInspector.assertNoDarkScrimOutsideBounds(compose, rectPx, minOutsideLuminance = 0.90f)
    }

    @Test
    fun retainedGlassMenu_selectionModeExposesRadioRole() {
        lateinit var host: LiquidGlassMenuHostState
        compose.setContent {
            QuadrinheiroTheme(AppSettings(colorScheme = "dark", reduceMotion = true)) {
                host = remember { LiquidGlassMenuHostState() }
                Box(Modifier.fillMaxSize()) {
                    LiquidGlassMenuOverlayHost(host, emptyBackdrop(), Modifier.fillMaxSize())
                }
            }
        }
        compose.runOnIdle {
            host.showMenu(
                LiquidGlassMenuRequest(
                    id = "radio_probe",
                    anchorBounds = androidx.compose.ui.unit.IntRect(120, 120, 220, 180),
                    items = listOf(
                        LiquidGlassMenuItemData("Opção 1", selected = true) {},
                        LiquidGlassMenuItemData("Opção 2", selected = false) {}
                    ),
                    onDismiss = {},
                    selectionMenu = true
                )
            )
        }
        compose.onNode(
            SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton) and hasText("Opção 1")
        ).assertIsSelected()
    }
}
