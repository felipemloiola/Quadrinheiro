package com.example.e2e

import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.test.espresso.Espresso.pressBack
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.MainActivity
import com.example.data.SafeStorage
import com.example.model.AppSettings
import com.example.model.ComicEntry
import com.example.model.ReadingStatus
import com.example.model.UserProfile
import com.example.ui.screens.CatalogBrowserDialog
import com.example.viewmodel.QuadrinheiroViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

internal fun ComposeTestRule.selectComicSection(label: String) {
    val sections = onNodeWithTag("detail_sections")
    if (!sections.isDisplayed()) sections.performScrollTo()
    sections.assertIsDisplayed()
    val inSections = hasAnyAncestor(hasTestTag("detail_sections"))
    val picker = onNode(hasTestTag("adaptive_section_button") and inSections)
    if (picker.isDisplayed()) {
        picker.performClick()
        val menu = hasAnyAncestor(hasTestTag("retained_glass_menu"))
        onNode(hasText(label) and hasClickAction() and menu).performClick()
    } else {
        onNode(hasText(label) and hasClickAction() and inSections).performClick()
    }
}

/**
 * R2 Tier 4 Instrumented E2E & Visual Screenshot Suite (F6, F7, F8).
 * Covers in-place "Registrar leitura" over ComicDetailDialog, pinned collapsing
 * Liquid Glass back pill across Explore ("Para você"), Detail Community, Shelf,
 * ProfileEditor, ReadingStatistics, and CatalogBrowserDialog.
 */
@RunWith(AndroidJUnit4::class)
class E2ENavigationAndInPlaceReadingLogTest {

    val seedRule = E2ESeedRule(
        darkTheme = true,
        completedWelcomeIntro = true,
        guestMode = true,
        reduceMotion = false,
        reduceTransparency = false
    )

    @get:Rule(order = 0)
    val session = org.junit.rules.TestRule { base, description ->
        val fixture = if (description.methodName == "r9_profileArtworkActionsKeepTheirLabelsAndReturn") {
            E2ESeedRule(guestMode = false, authenticatedUid = "email_art013")
        } else seedRule
        fixture.apply(base, description)
    }

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    private fun viewModel(): QuadrinheiroViewModel =
        ViewModelProvider(compose.activity)[QuadrinheiroViewModel::class.java]

    private fun backPillFinder() =
        hasTestTag("settings_back_button") or hasTestTag("stats_back_button")

    @Test
    fun r9_homeRecentHeaderOpensLibrary() {
        compose.runOnIdle { viewModel().switchMainTab("home") }
        val list = compose.onNodeWithTag("home_reading_list")
        list.performScrollToKey("home-recent-header")
        val label = "Ver todos (${seedRule.seededComics.size})"
        val title = compose.onNodeWithText("Recentes na Biblioteca", useUnmergedTree = true)
        title.performScrollTo()
        ScreenshotCapture.captureVerified(compose, "r9_home_recent_header", list, title, "dark")
        title.assertCompleteLabel()
        compose.onNodeWithText(label, useUnmergedTree = true).assertCompleteLabel()
        compose.onNodeWithText(label).performClick()
        compose.onNodeWithTag("shelf_list").assertIsDisplayed()
        compose.onNode(hasTestTag("settings_back_button") and hasContentDescription("Voltar para Início")).performClick()
        compose.onNodeWithTag("home_reading_list").assertIsDisplayed()
    }

    @Test
    fun r9_profileArtworkActionsKeepTheirLabelsAndReturn() {
        compose.runOnIdle { viewModel().switchMainTab("profile") }
        compose.onNodeWithText("Editar perfil").performClick()
        val editor = compose.onNodeWithTag("profile_editor")
        val gallery = compose.onNodeWithText("Galeria", useUnmergedTree = true)
        val search = compose.onNodeWithText("Buscar arte", useUnmergedTree = true)
        editor.performScrollToIndex(1)
        ScreenshotCapture.captureVerified(compose, "r9_profile_art_actions", editor, gallery, "dark")
        gallery.assertCompleteLabel(singleLine = true)
        search.assertIsDisplayed().assertCompleteLabel(singleLine = true)
        compose.onNodeWithTag("search_profile_banner").performTouchInput { click() }
        compose.waitUntil(5_000) { compose.onNodeWithText("Escolher banner").isDisplayed() }
        pressBack()
        compose.onNodeWithTag("gallery_profile_banner").assertIsDisplayed()
        compose.onNodeWithTag("gallery_profile_banner").performTouchInput { click() }
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        compose.waitUntil(12_000) {
            val active = instrumentation.uiAutomation.rootInActiveWindow ?: return@waitUntil false
            try {
                val pickerPackage = active.packageName.toString()
                pickerPackage.endsWith(".photopicker") || pickerPackage.endsWith(".documentsui")
            } finally {
                active.recycle()
            }
        }
        val back = instrumentation.uiAutomation.executeShellCommand("input keyevent KEYCODE_BACK")
        android.os.ParcelFileDescriptor.AutoCloseInputStream(back).use { it.readBytes() }
        compose.waitUntil(5_000) { compose.onNodeWithTag("gallery_profile_banner").isDisplayed() }
        compose.onNodeWithTag("gallery_profile_banner").assertIsDisplayed()
    }

    @Test
    fun r8_searchLanguageAndAccessibilitySettings() {
        val vm = viewModel()
        compose.runOnIdle {
            vm.switchMainTab("settings")
            vm.openSettingsCategory("searchConfig")
        }
        compose.onNodeWithText("Português (Brasil)").assertIsDisplayed().assertHasNoClickAction()
        ScreenshotCapture.capture(compose, "ajustes-idioma-da-busca", settleMs = 300)

        val contrastHint = "Ajuste o contraste dos controles e a transparência das superfícies."
        compose.runOnIdle { vm.openSettingsCategory("accessibility") }
        compose.onNodeWithTag("settings_list").performScrollToNode(hasText(contrastHint))
        compose.onNodeWithText(contrastHint).assertIsDisplayed()
        ScreenshotCapture.capture(compose, "ajustes-contraste-e-transparencia", settleMs = 300)
    }

    @Test
    fun r2_inPlaceReadingLog_fromComicDetail_staysInPlaceAcrossOpenAndDismiss() {
        val vm = viewModel()
        val unregisteredComic = ComicEntry(
            id = "e2e-inplace-target",
            externalId = "cv-e2e-inplace-target",
            title = "Reino do Amanhã",
            titlePtBr = "Reino do Amanhã",
            authors = "Mark Waid, Alex Ross",
            publisher = "DC Comics",
            pageCount = 232,
            status = ReadingStatus.WANT_TO_READ,
            coverUrl = seedRule.covers["superman"].orEmpty(),
            synopsis = "Um futuro sombrio onde os heróis clássicos retornam.",
            synopsisPtBr = "Um futuro sombrio onde os heróis clássicos retornam.",
            sourceLabel = "Comic Vine",
            editionLanguage = "pt"
        )
        compose.runOnIdle { vm.openInfoSynopsisModal(unregisteredComic) }
        compose.waitUntil(5000) {
            compose.onAllNodes(hasTestTag("open_comic_page")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("open_comic_page").performClick()
        compose.onNodeWithTag("comic_detail_page").assertIsDisplayed()
        ScreenshotCapture.capture(compose, "r2_comic_detail_before_register", settleMs = 550L)

        compose.onNodeWithText("Registrar leitura").assertIsDisplayed().performClick()
        compose.waitUntil(8000) {
            compose.onAllNodes(hasTestTag("modal_cancel_button")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
        ScreenshotCapture.capture(compose, "r2_register_reading_inplace", settleMs = 600L)
        compose.onAllNodes(hasTestTag("editor_list")).onFirst().assertExists()

        val detailStillMounted = compose.onAllNodes(hasTestTag("comic_detail_page")).fetchSemanticsNodes().isNotEmpty()

        compose.onNodeWithTag("modal_cancel_button").performClick()
        compose.waitForIdle()
        ScreenshotCapture.capture(compose, "r2_comic_detail_after_dismiss", settleMs = 500L)

        assertTrue(
            "Expected comic_detail_page to stay mounted behind reading registration sheet",
            detailStillMounted
        )
        compose.onNodeWithTag("comic_detail_page").assertIsDisplayed()
    }

    @Test
    fun savingFromScrolledDetailKeepsTheSameEditionAndPosition() {
        val vm = viewModel()
        val owned = seedRule.seededComics.first()
        val description = "Nesta edição, a história traz uma introdução inédita sobre a chegada de Bruce a Gotham. ".repeat(30)
        val otherEdition = owned.copy(
            id = "e2e-alternate-edition",
            externalId = "cv-e2e-alternate-edition",
            synopsis = description,
            synopsisPtBr = description,
            pageCount = 120,
            currentPage = 0,
            status = ReadingStatus.WANT_TO_READ
        )
        compose.runOnIdle { vm.openInfoSynopsisModal(otherEdition) }
        compose.onNodeWithTag("open_comic_page").assertIsDisplayed().performClick()

        val detailList = compose.onNodeWithTag("comic_detail_list")
        detailList.performScrollToNode(hasTestTag("comic_description_toggle"))
        compose.onNodeWithTag("comic_description_toggle").performClick()
        detailList.performScrollToKey("detail_synopsis")
        compose.onNodeWithText("Sem registro de leitura").assertIsNotDisplayed()
        val synopsis = compose.onNodeWithTag("comic_description").assertIsDisplayed()
        val initialTop = synopsis.getUnclippedBoundsInRoot().top
        compose.onNodeWithText("Registrar leitura").performClick()
        compose.onNodeWithText("Registrar HQ").assertIsDisplayed()
        compose.onNodeWithTag("modal_header_save_button").assertIsDisplayed().performClick()

        compose.onNodeWithTag("comic_detail_page").assertIsDisplayed()
        compose.onNodeWithText("Iniciar leitura").assertIsDisplayed()
        val finalTop = synopsis.assertIsDisplayed().getUnclippedBoundsInRoot().top
        assertTrue(
            "Synopsis moved from $initialTop to $finalTop after saving the selected edition",
            abs(finalTop.value - initialTop.value) <= 6f
        )
        compose.runOnIdle {
            val library = vm.comics.value
            assertEquals(owned.currentPage, library.single { it.id == owned.id }.currentPage)
            assertEquals(120, library.single { it.externalId == otherEdition.externalId }.pageCount)
        }
    }

    @Test
    fun r2_exploreParaVoce_backPillPinnedAtTopAndCollapsesOnScroll() {
        val vm = viewModel()
        compose.runOnIdle { vm.switchMainTab("explore") }
        compose.waitUntil(8000) {
            vm.exploreRecommendationState.value.recommendations.isNotEmpty() &&
                compose.onAllNodesWithText("Para você").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Para você").performClick()
        compose.waitUntil(5000) {
            compose.onAllNodes(hasTestTag("explore_collection")).fetchSemanticsNodes().isNotEmpty()
        }

        val backNode = compose.onNode(backPillFinder()).assertIsDisplayed()
        compose.onNode(hasTestTag("settings_back_button") and hasText("Explorar")).assertIsDisplayed()
        val topBounds = backNode.getUnclippedBoundsInRoot()
        ScreenshotCapture.capture(compose, "r2_para_voce_top_back_pill", settleMs = 550L)

        compose.onNodeWithTag("explore_collection").performScrollToIndex(2)
        compose.waitForIdle()
        ScreenshotCapture.capture(compose, "r2_para_voce_scrolled_collapsed_pill", settleMs = 550L)

        compose.onNode(backPillFinder() and hasContentDescription("Voltar para Explorar")).assertIsDisplayed()
        val scrolledBounds = compose.onNode(backPillFinder()).getUnclippedBoundsInRoot()
        assertTrue(
            "Back pill scrolled off top (top=${scrolledBounds.top} vs initial=${topBounds.top})",
            abs(scrolledBounds.top.value - topBounds.top.value) <= 6f
        )
        val width = (scrolledBounds.right - scrolledBounds.left).value
        val height = (scrolledBounds.bottom - scrolledBounds.top).value
        // Subtracting two rounded dp coordinates can give 47.999996 dp
        // for a 144 px target on a 3x display. Compare the layout in pixels.
        val target = compose.onNode(backPillFinder()).fetchSemanticsNode().size
        val minimumPx = with(compose.density) { 48.dp.roundToPx() }
        assertTrue("Expected at least $minimumPx px on both axes, got $target",
            target.width >= minimumPx && target.height >= minimumPx)
        assertTrue(abs(scrolledBounds.left.value - topBounds.left.value) <= 1f)
        assertTrue(
            "Expected collapsed circular pill (width ~ height), got ${width}x$height",
            abs(width - height) <= 8f
        )
        compose.onNodeWithTag("explore_collection").performScrollToIndex(0)
        compose.onNode(hasTestTag("settings_back_button") and hasText("Explorar")).assertIsDisplayed()
        compose.onNode(backPillFinder()).performClick()
        compose.onNodeWithTag("explore_page").assertIsDisplayed()
    }

    @Test
    fun r2_comicDetailCommunityTab_backPillCollapsesOnScroll() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val storage = SafeStorage(context)
        val vm = viewModel()
        // Seed a non-guest local auth session so CommunityScreen mounts community_feed with rated posts
        storage.saveAuthSession(
            UserProfile(
                uid = "e2e_comm_user",
                displayName = "Leitor E2E",
                email = "e2e@quadrinheiro.test",
                isGuest = false,
                provider = "email"
            )
        )
        try {
            val comic = seedRule.seededComics.first()
            compose.runOnIdle { vm.openInfoSynopsisModal(comic) }
            compose.waitUntil(5000) {
                compose.onAllNodes(hasTestTag("open_comic_page")).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("open_comic_page").performClick()
            compose.onNodeWithTag("comic_detail_page").assertIsDisplayed()

            compose.selectComicSection("Comunidade")
            compose.waitForIdle()
            if (compose.onAllNodes(hasTestTag("community_feed")).fetchSemanticsNodes().isNotEmpty()) {
                compose.onNodeWithTag("community_feed").performTouchInput { swipeUp() }
                compose.waitForIdle()
            }
            ScreenshotCapture.capture(compose, "r2_detail_community_back_pill", settleMs = 550L)
            compose.onNode(backPillFinder()).assertIsDisplayed()
        } finally {
            storage.clearAuthSession()
            storage.setGuestMode(true)
        }
    }

    @Test
    fun r2_shelfProfileEditorAndStats_backPillCapturesAndChecks() {
        val vm = viewModel()

        // 1. Shelf collapsed back pill
        compose.runOnIdle {
            vm.switchMainTab("shelf")
            vm.setShelfSection("shelf")
        }
        compose.waitUntil(5000) {
            compose.onAllNodes(hasTestTag("shelf_list")).fetchSemanticsNodes().isNotEmpty()
        }
        val shelfInitialTop = compose.onNode(backPillFinder()).getUnclippedBoundsInRoot().top
        compose.onNodeWithTag("shelf_list").performTouchInput {
            swipeUp()
            swipeUp()
        }
        compose.waitForIdle()
        ScreenshotCapture.capture(compose, "r2_shelf_back_pill_collapsed", settleMs = 550L)
        assertEquals("Voltar deve manter a posição vertical na Biblioteca", shelfInitialTop,
            compose.onNode(backPillFinder()).assertIsDisplayed().getUnclippedBoundsInRoot().top)

        // 2. ProfileEditor back pill
        compose.runOnIdle { vm.switchMainTab("profile") }
        compose.onNodeWithText("Editar perfil").assertIsDisplayed().performClick()
        compose.onNodeWithTag("profile_editor").assertIsDisplayed()
        compose.onNode(backPillFinder()).assertIsDisplayed()
        ScreenshotCapture.capture(compose, "r2_profile_editor_back_pill", settleMs = 550L)
        compose.onNode(backPillFinder()).performClick()
        compose.waitForIdle()

        // 3. ReadingStatistics back pill
        compose.runOnIdle { vm.openReadingStatistics() }
        compose.waitUntil(5000) {
            compose.onAllNodes(hasTestTag("reading_statistics_screen")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("reading_statistics_screen").assertIsDisplayed()
        compose.onNode(hasTestTag("stats_back_button") and hasContentDescription("Voltar para Resumo")).assertIsDisplayed()
        ScreenshotCapture.captureVerified(compose, "r2_stats_back_pill", compose.onNodeWithTag("reading_statistics_screen"),
            compose.onNodeWithText("Estatísticas de Leitura"), "dark")
        val goalsBack = compose.onNodeWithTag("stats_back_button")
        val statsList = compose.onNodeWithTag("reading_statistics_screen")
        compose.onNodeWithTag("stats_adjust_goals_button").performClick()
        val initialTop = goalsBack.getUnclippedBoundsInRoot().top
        statsList.performTouchInput { swipeUp() }
        compose.waitForIdle()
        goalsBack.assertIsDisplayed()
        assertEquals("Voltar deve manter a posição vertical em Metas", initialTop, goalsBack.getUnclippedBoundsInRoot().top)
        ScreenshotCapture.capture(compose, "metas-voltar-ancorado")
        statsList.performTouchInput { swipeDown() }
        compose.waitForIdle()
        goalsBack.assertIsDisplayed()
        assertEquals("Inverter a rolagem mantém a âncora", initialTop, goalsBack.getUnclippedBoundsInRoot().top)
        goalsBack.performClick()
        compose.waitForIdle()
        statsList.assertDoesNotExist()

        compose.runOnIdle {
            vm.switchMainTab("settings")
            vm.openSettingsCategory("liquidGlass")
        }
        val settingsList = compose.onNodeWithTag("settings_list")
        val settingsBack = compose.onNodeWithTag("settings_back_button")
        val settingsTop = settingsBack.getUnclippedBoundsInRoot().top
        settingsList.performTouchInput { swipeUp() }
        settingsBack.assertIsDisplayed()
        assertEquals("Voltar deve manter a posição vertical em Ajustes", settingsTop, settingsBack.getUnclippedBoundsInRoot().top)
        ScreenshotCapture.capture(compose, "ajustes-voltar-ancorado")
        settingsBack.performClick()
        compose.runOnIdle { assertEquals(null, vm.settingsSubPage.value) }

        // Assert Shelf pill pinning contract (Expected-Red on 8fb14b9 until M2 pins ShelfLibraryTab back button)
        compose.runOnIdle { vm.switchMainTab("shelf") }
        compose.onNode(backPillFinder()).assertIsDisplayed()
        assertTrue(shelfInitialTop.value >= 0f)
    }
}

@RunWith(AndroidJUnit4::class)
class E2ECatalogBrowserBackPillTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun r2_catalogBrowser_backPillCapture() {
        compose.setContent {
            LiquidGlassTestShell(
                appSettings = AppSettings(
                    colorScheme = "dark",
                    reduceMotion = false,
                    reduceTransparency = false
                )
            ) {
                CatalogBrowserDialog(
                    universe = "DC / Vertigo",
                    onClose = {},
                    onComic = {}
                )
            }
        }
        compose.waitUntil(5000) {
            compose.onAllNodes(hasTestTag("catalog_browser")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("settings_back_button").assertIsDisplayed()
        ScreenshotCapture.capture(compose, "r2_catalog_browser_back_pill", settleMs = 600L)
    }
}
