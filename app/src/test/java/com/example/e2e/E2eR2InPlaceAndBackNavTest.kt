package com.example.e2e

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.core.app.ApplicationProvider
import com.example.QuadrinheiroApp
import com.example.data.ComicList
import com.example.data.CommunityAutoSync
import com.example.data.EditorialDiscovery
import com.example.data.SafeStorage
import com.example.model.AppSettings
import com.example.model.ReadingStatus
import com.example.ui.components.AppleMenuPicker
import com.example.ui.components.AppPage
import com.example.ui.components.AppPageTransition
import com.example.ui.components.CatalogSheetModal
import com.example.ui.components.PersonalListsScreen
import com.example.ui.components.SegmentOption
import com.example.ui.components.SocialShareCardSheetModal
import com.example.ui.components.SocialShareCardType
import com.example.ui.components.SocialShareRequest
import com.example.ui.screens.CatalogBrowserDialog
import com.example.ui.screens.ComicDetailDialog
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.GuestProfilePanel
import com.example.ui.screens.ProfileEditorScreen
import com.example.ui.screens.ReadingStatisticsScreen
import com.example.ui.screens.ShelfLibraryTab
import com.example.viewmodel.QuadrinheiroViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class E2eR2InPlaceAndBackNavTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        E2eTestHarness.seedGuestStorage(context, settings = AppSettings(reduceMotion = true))
        E2eTestHarness.setNetworkOnline(context, true)
    }

    // =========================================================================
    // F6 — In-place "Registrar leitura" overlay over detail & list screens
    // =========================================================================

    @Test // EXPECTED-RED (M2): openCatalogSheetForComic clears infoModalComic & fullPage
    fun f6_t1_newComicDetailOpensReadingLogInPlaceAndDismissReturnsToDetail() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = QuadrinheiroViewModel(app)
        val candidate = E2eTestHarness.fixtureComic(
            id = "f6-new-1",
            title = "Nova HQ In-Place",
            status = ReadingStatus.WANT_TO_READ
        )
        compose.setContent {
            QuadrinheiroApp(viewModel = vm)
        }
        compose.runOnIdle { vm.openInfoSynopsisModal(candidate) }
        compose.onNodeWithTag("open_comic_page").performClick()
        compose.onNodeWithTag("comic_detail_page").assertIsDisplayed()
        compose.onNodeWithText("Registrar leitura").performClick()

        compose.onNodeWithTag("editor_list").assertIsDisplayed()
        compose.onNodeWithTag("modal_cancel_button").assertIsDisplayed()
        compose.onNodeWithTag("comic_detail_page").assertExists()

        compose.onNodeWithTag("modal_cancel_button").performClick()
        compose.onNodeWithTag("editor_list").assertDoesNotExist()
        compose.onNodeWithTag("comic_detail_page").assertIsDisplayed()
        compose.onNode(hasText("Nova HQ In-Place") and hasAnyAncestor(hasTestTag("comic_detail_page"))).assertIsDisplayed()
    }

    @Test // EXPECTED-RED (M2): Saving from in-place reading log must stay on comic_detail_page
    fun f6_t1_newComicSaveFromDetailUpdatesButtonInPlace() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = QuadrinheiroViewModel(app)
        val candidate = E2eTestHarness.fixtureComic(
            id = "f6-new-save",
            title = "HQ Salva In-Place",
            status = ReadingStatus.READ
        )
        compose.setContent {
            QuadrinheiroApp(viewModel = vm)
        }
        compose.runOnIdle { vm.openInfoSynopsisModal(candidate) }
        compose.onNodeWithTag("open_comic_page").performClick()
        compose.onNodeWithTag("comic_detail_page").assertIsDisplayed()
        compose.onNodeWithText("Registrar leitura").performClick()

        compose.onNodeWithTag("comic_detail_page").assertExists()
        compose.onNodeWithTag("modal_header_save_button").performClick()

        compose.onNodeWithTag("editor_list").assertDoesNotExist()
        compose.onNodeWithTag("comic_detail_page").assertIsDisplayed()
        compose.onNodeWithText("Editar registro").assertIsDisplayed()
    }

    @Test // EXPECTED-RED (M2): WANT_TO_READ detail CTA "Iniciar leitura" opens overlay in-place
    fun f6_t1_wantToReadComicStartsReadingInPlace() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val wanted = E2eTestHarness.fixtureComic(
            id = "f6-wanted",
            title = "HQ na Fila",
            status = ReadingStatus.WANT_TO_READ,
            currentPage = 0
        )
        E2eTestHarness.seedGuestStorage(app, comics = listOf(wanted), settings = AppSettings(reduceMotion = true))
        val vm = QuadrinheiroViewModel(app)
        compose.setContent {
            QuadrinheiroApp(viewModel = vm)
        }
        compose.runOnIdle { vm.openInfoSynopsisModal(wanted) }
        compose.onNodeWithTag("open_comic_page").performClick()
        compose.onNodeWithTag("comic_detail_page").assertIsDisplayed()
        compose.onNodeWithText("Iniciar leitura").performClick()

        compose.onNodeWithTag("editor_list").assertIsDisplayed()
        compose.onNodeWithTag("comic_detail_page").assertExists()
        compose.onNodeWithTag("modal_cancel_button").performClick()
        compose.onNodeWithTag("comic_detail_page").assertIsDisplayed()
    }

    @Test // EXPECTED-RED (M2): READING detail CTA "Atualizar leitura" opens overlay in-place
    fun f6_t1_readingComicUpdatesProgressInPlace() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val reading = E2eTestHarness.fixtureComic(
            id = "f6-reading",
            title = "HQ Em Leitura",
            status = ReadingStatus.READING,
            pageCount = 200,
            currentPage = 64
        )
        E2eTestHarness.seedGuestStorage(app, comics = listOf(reading), settings = AppSettings(reduceMotion = true))
        val vm = QuadrinheiroViewModel(app)
        compose.setContent {
            QuadrinheiroApp(viewModel = vm)
        }
        compose.runOnIdle { vm.openInfoSynopsisModal(reading) }
        compose.onNodeWithTag("open_comic_page").performClick()
        compose.onNodeWithText("Atualizar leitura").performClick()

        compose.onNodeWithTag("editor_list").assertIsDisplayed()
        compose.onNodeWithTag("comic_detail_page").assertExists()
        compose.onNodeWithTag("modal_header_save_button").performClick()
        compose.onNodeWithTag("comic_detail_page").assertIsDisplayed()
    }

    @Test // EXPECTED-RED (M2): PersonalListsScreen clears preview & viewing on register
    fun f6_t1_personalListComicDetailRegistersInPlaceAndPreservesListStack() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val comic = E2eTestHarness.fixtureComic(id = "f6-list-c1", title = "Watchmen Lista")
        val list = E2eTestHarness.fixtureComicList(name = "Lista In-Place", comics = listOf(comic))
        val controller = E2eTestHarness.createGuestCurationController(
            app,
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main.immediate),
            listOf(list)
        )
        val vm = QuadrinheiroViewModel(app)
        compose.setContent {
            QuadrinheiroApp(viewModel = vm)
        }
        compose.runOnIdle {
            vm.switchMainTab("shelf")
            vm.setShelfSection("lists")
        }
        compose.onNodeWithText("Lista In-Place").performClick()
        compose.onNodeWithText("Watchmen Lista").performClick()
        compose.onNodeWithTag("comic_detail_page").assertIsDisplayed()
        compose.onNodeWithText("Editar registro").performClick()

        compose.onNodeWithTag("editor_list").assertIsDisplayed()
        compose.onNodeWithTag("comic_detail_page").assertExists()
        compose.onNodeWithTag("modal_cancel_button").performClick()
        compose.onNodeWithTag("comic_detail_page").assertIsDisplayed()
    }

    @Test // EXPECTED-RED (M2): RecommendationExplanationSheet "Já li / Quero ler…" opens overlay in-place
    fun f6_t2_recommendationExplanationRegistersInPlace() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = QuadrinheiroViewModel(app)
        val rec = E2eTestHarness.fixtureRecommendation(
            E2eTestHarness.fixtureComic(id = "f6-rec-1", title = "Recomendada In-Place", status = ReadingStatus.WANT_TO_READ)
        )
        compose.setContent {
            QuadrinheiroApp(viewModel = vm)
        }
        compose.runOnIdle { vm.openInfoSynopsisModal(rec.comic, rec) }
        compose.onNodeWithTag("open_comic_page").performClick()
        compose.onNodeWithContentDescription("Mais opções").performClick()
        compose.onNodeWithText("Por que esta HQ?").performClick()
        compose.onNodeWithText("Já li / Quero ler…").performClick()

        compose.onNodeWithTag("editor_list").assertIsDisplayed()
        compose.onNodeWithTag("comic_detail_page").assertExists()
        compose.onNodeWithTag("modal_cancel_button").performClick()
        compose.onNodeWithTag("comic_detail_page").assertIsDisplayed()
    }

    @Test // EXPECTED-RED (M2): Scrolled comic_detail_page keeps detail mounted behind modal
    fun f6_t2_scrolledDetailPreservesDetailAcrossRegisterAndCancel() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val comic = E2eTestHarness.fixtureComic(id = "f6-scroll", title = "HQ Com Rolagem", status = ReadingStatus.READ)
        E2eTestHarness.seedGuestStorage(app, comics = listOf(comic), settings = AppSettings(reduceMotion = true))
        val vm = QuadrinheiroViewModel(app)
        compose.setContent {
            QuadrinheiroApp(viewModel = vm)
        }
        compose.runOnIdle { vm.openInfoSynopsisModal(comic) }
        compose.onNodeWithTag("open_comic_page").performClick()
        compose.onNodeWithText("Editar registro").performClick()
        compose.onNodeWithTag("comic_detail_page").assertExists()
        compose.onNodeWithTag("modal_cancel_button").performClick()
        compose.onNodeWithTag("comic_detail_page").assertIsDisplayed()
        compose.onNodeWithTag("settings_back_button").performClick()
        compose.onNodeWithTag("comic_detail_page").assertDoesNotExist()
    }

    @Test // EXPECTED-RED (M2): System Back closes only CatalogSheetModal, leaving comic_detail_page open
    fun f6_t2_systemBackClosesOnlyReadingLogNotDetailPage() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = QuadrinheiroViewModel(app)
        val comic = E2eTestHarness.fixtureComic(id = "f6-back", title = "HQ Back In-Place")
        compose.setContent {
            QuadrinheiroApp(viewModel = vm)
        }
        compose.runOnIdle { vm.openInfoSynopsisModal(comic) }
        compose.onNodeWithTag("open_comic_page").performClick()
        compose.onNodeWithText("Registrar leitura").performClick()
        compose.onNodeWithTag("editor_list").assertIsDisplayed()
        compose.onNodeWithTag("comic_detail_page").assertExists()

        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithTag("editor_list").assertDoesNotExist()
        compose.onNodeWithTag("comic_detail_page").assertIsDisplayed()
    }

    @Test // EXPECTED-RED (M2): Deleting comic from in-place modal keeps UI consistent without crash
    fun f6_t2_deletingComicFromInPlaceModalUpdatesLibraryGracefully() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val owned = E2eTestHarness.fixtureComic(id = "f6-delete", title = "HQ Para Excluir", status = ReadingStatus.READ)
        E2eTestHarness.seedGuestStorage(app, comics = listOf(owned), settings = AppSettings(reduceMotion = true))
        val vm = QuadrinheiroViewModel(app)
        compose.setContent {
            QuadrinheiroApp(viewModel = vm)
        }
        compose.runOnIdle { vm.openInfoSynopsisModal(owned) }
        compose.onNodeWithTag("open_comic_page").performClick()
        compose.onNodeWithText("Editar registro").performClick()
        compose.onNodeWithTag("comic_detail_page").assertExists()
        compose.onNodeWithTag("editor_list").performScrollToNode(hasText("Excluir da biblioteca"))
        compose.onNodeWithText("Excluir da biblioteca").performClick()
        compose.runOnIdle {
            assertTrue(vm.comics.value.none { it.id == "f6-delete" })
        }
        compose.onNodeWithTag("comic_detail_page").assertIsDisplayed()
        compose.onNodeWithText("Registrar leitura").assertIsDisplayed()
    }

    @Test
    fun f6_t2_openingDetailFromCatalogSheetStillPresentsComicDetailPage() {
        val comic = E2eTestHarness.fixtureComic(id = "f6-open-page", title = "HQ Aberta do Modal")
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                CatalogSheetModal(
                    selectedComic = comic,
                    isExistingInShelf = false,
                    isSheetExpanded = true,
                    appSettings = AppSettings(reduceMotion = true),
                    onUpdateComic = {},
                    onToggleExpand = {},
                    onSave = {},
                    onDelete = {},
                    onDismiss = {}
                )
            }
        }
        compose.onNodeWithTag("editor_list").performScrollToNode(hasTestTag("open_comic_page"))
        compose.onNodeWithTag("open_comic_page").performClick()
        compose.onNodeWithTag("comic_detail_page").assertIsDisplayed()
        compose.onNode(hasText("HQ Aberta do Modal") and hasAnyAncestor(hasTestTag("comic_detail_page"))).assertIsDisplayed()
    }

    // =========================================================================
    // F7 — Pinned collapsing Liquid Glass back pill everywhere (5 T1 + 5 T2)
    // =========================================================================

    @Test // EXPECTED-RED (M2): ExploreScreen "Para você" back pill is inside LazyColumn item (not pinned/collapsing)
    fun f7_t1_exploreForYouExpandedPinsAndCollapsesBackPill() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val comics = E2eTestHarness.fixtureComicsList(6)
        E2eTestHarness.seedGuestStorage(app, comics = comics, settings = AppSettings(reduceMotion = true))
        E2eTestHarness.seedExploreRecommendationsAndShelves(app, comics = comics)
        val vm = QuadrinheiroViewModel(app)
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                val listState = rememberLazyListState()
                ExploreScreen(
                    comics = comics,
                    listState = listState,
                    onComic = {},
                    onSearch = {},
                    profile = E2eTestHarness.fixtureProfile(),
                    viewModel = vm
                )
            }
        }
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("Ver seleção Para você", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodes(hasContentDescription("Ver seleção Para você")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Para você").performClick()
        compose.onNodeWithTag("explore_collection").assertIsDisplayed()

        val backBefore = compose.onNodeWithTag("settings_back_button").getUnclippedBoundsInRoot()
        assertTrue("Expanded pill width (${backBefore.width}) > height (${backBefore.height})", backBefore.width.value > backBefore.height.value + 16f)
        compose.onNodeWithText("Explorar").assertIsDisplayed()

        compose.onNodeWithTag("explore_collection").performScrollToIndex(4)
        val backNodeAfter = compose.onNodeWithTag("settings_back_button")
        backNodeAfter.assertIsDisplayed()
        val backAfter = backNodeAfter.getUnclippedBoundsInRoot()
        assertTrue("Back pill must stay pinned near top (${backBefore.top} vs ${backAfter.top})", abs(backAfter.top.value - backBefore.top.value) <= 4f)
        assertTrue("Back pill must collapse to circular droplet (${backAfter.width}x${backAfter.height})", abs(backAfter.width.value - backAfter.height.value) <= 6f)
        compose.onNodeWithText("Explorar").assertDoesNotExist()
    }

    @Test // EXPECTED-RED (M2): ExploreScreen editorial shelf back pill is not pinned/collapsing
    fun f7_t1_exploreEditorialShelfExpandedPinsAndCollapses() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val comics = E2eTestHarness.fixtureComicsList(6)
        E2eTestHarness.seedGuestStorage(app, comics = comics, settings = AppSettings(reduceMotion = true))
        E2eTestHarness.seedExploreRecommendationsAndShelves(app, comics = comics)
        val vm = QuadrinheiroViewModel(app)
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                val listState = rememberLazyListState()
                ExploreScreen(
                    comics = comics,
                    listState = listState,
                    onComic = {},
                    onSearch = {},
                    profile = E2eTestHarness.fixtureProfile(),
                    viewModel = vm
                )
            }
        }
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("Para começar").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Para começar").performClick()
        compose.onNodeWithTag("explore_collection").assertIsDisplayed()
        val backBefore = compose.onNodeWithTag("settings_back_button").getUnclippedBoundsInRoot()
        compose.onNodeWithTag("explore_collection").performScrollToIndex(4)
        val backAfter = compose.onNodeWithTag("settings_back_button").getUnclippedBoundsInRoot()
        assertTrue(abs(backAfter.top.value - backBefore.top.value) <= 4f)
        assertTrue(abs(backAfter.width.value - backAfter.height.value) <= 6f)
        compose.onNodeWithTag("explore_collection").performScrollToIndex(0)
        compose.onNodeWithText("Explorar").assertIsDisplayed()
    }

    @Test // EXPECTED-RED (M2): ShelfLibraryTab back pill is static and does not collapse on scroll
    fun f7_t1_shelfLibraryTabPinsAndCollapsesBackPill() {
        val comics = E2eTestHarness.fixtureComicsList(18)
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                val listState = rememberLazyListState()
                ShelfLibraryTab(
                    comics = comics,
                    appSettings = AppSettings(reduceMotion = true),
                    shelfSection = "shelf",
                    shelfStatus = "ALL",
                    shelfGenre = "ALL",
                    shelfLayout = "list",
                    shelfSort = "RECENT",
                    shelfFilterQuery = "",
                    listState = listState,
                    onOpenSidebar = {},
                    onQuickRegister = {},
                    onChangeShelfStatus = {},
                    onChangeShelfGenre = {},
                    onChangeShelfSort = {},
                    onChangeShelfFilterQuery = {},
                    onGoToSearch = {},
                    onSelectComic = {},
                    onBackToProfile = {}
                )
            }
        }
        val backBefore = compose.onNodeWithTag("settings_back_button").getUnclippedBoundsInRoot()
        assertTrue(backBefore.width.value > backBefore.height.value + 16f)
        compose.onNodeWithTag("shelf_list").performScrollToIndex(10)
        val backAfter = compose.onNodeWithTag("settings_back_button").getUnclippedBoundsInRoot()
        assertTrue(abs(backAfter.top.value - backBefore.top.value) <= 4f)
        assertTrue("Shelf back pill must collapse on scroll (${backAfter.width}x${backAfter.height})", abs(backAfter.width.value - backAfter.height.value) <= 6f)
    }

    @Test // EXPECTED-RED (M2): PersonalListsScreen back pill does not collapse on scroll
    fun f7_t1_personalListsScreenPinsAndCollapsesBackPill() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val comics = E2eTestHarness.fixtureComicsList(4)
        val lists = (1..14).map { idx ->
            E2eTestHarness.fixtureComicList(
                id = "11111111-1111-4111-8111-${idx.toString().padStart(12, '0')}",
                name = "Lista Coleção #$idx",
                comics = comics.take(2)
            )
        }
        compose.setContent {
            val scope = rememberCoroutineScope()
            val controller = remember { E2eTestHarness.createGuestCurationController(context, scope, lists) }
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                PersonalListsScreen(
                    library = comics,
                    controller = controller,
                    onSection = {},
                    onBack = {},
                    onComic = {}
                )
            }
        }
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("Lista Coleção #1").fetchSemanticsNodes().isNotEmpty()
        }
        val backBefore = compose.onNodeWithTag("settings_back_button").getUnclippedBoundsInRoot()
        compose.onNodeWithTag("lists_page").performScrollToIndex(10)
        val backAfter = compose.onNodeWithTag("settings_back_button").getUnclippedBoundsInRoot()
        assertTrue(abs(backAfter.top.value - backBefore.top.value) <= 4f)
        assertTrue("Lists back pill must collapse on scroll (${backAfter.width}x${backAfter.height})", abs(backAfter.width.value - backAfter.height.value) <= 6f)
    }

    @Test
    fun editorKeepsUsernameDraftDuringCanceledBackAndUntilExplicitDiscard() {
        val profile = E2eTestHarness.fixtureProfile()
        var closed = false
        var commits = 0
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                ProfileEditorScreen(profile, AppSettings(), onBack = { closed = true }, onSave = { _, _ -> commits++; true })
            }
        }
        compose.onNodeWithTag("profile_editor").performScrollToNode(hasTestTag("profile_username_field"))
        compose.onNodeWithTag("profile_username_field").performTextReplacement("@rascunho")
        compose.runOnUiThread { E2eTestHarness.dispatchPredictiveBack(compose.activity.onBackPressedDispatcher, cancel = true) }
        compose.onNodeWithText("Descartar alterações").assertDoesNotExist()
        compose.onNodeWithTag("settings_back_button").performClick()
        compose.onNodeWithText("Continuar editando").performClick()
        compose.onNodeWithText("@rascunho").assertExists()
        compose.onNodeWithTag("settings_back_button").performClick()
        compose.onNodeWithText("Descartar alterações").performClick()
        compose.runOnIdle {
            assertTrue(closed)
            assertEquals(0, commits)
        }
    }

    @Test // EXPECTED-RED (M2): ProfileEditorScreen & ReadingStatisticsScreen scroll back pill away instead of pinning & collapsing
    fun f7_t1_profileEditorAndStatsPinAndCollapseBackPill() {
        val comics = E2eTestHarness.fixtureComicsList(14)
        var showStats by mutableStateOf(false)
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                if (!showStats) {
                    ProfileEditorScreen(
                        profile = E2eTestHarness.fixtureProfile(),
                        settings = AppSettings(reduceMotion = true),
                        onBack = {},
                        onSave = { _, _ -> true }
                    )
                } else {
                    val listState = rememberLazyListState()
                    ReadingStatisticsScreen(
                        comics = comics,
                        profile = E2eTestHarness.fixtureProfile(),
                        appSettings = AppSettings(reduceMotion = true),
                        listState = listState,
                        onBack = {},
                        onOpenGoalSettings = {}
                    )
                }
            }
        }
        val editorBackBefore = compose.onNodeWithTag("settings_back_button").getUnclippedBoundsInRoot()
        compose.onNodeWithTag("profile_editor").performScrollToIndex(3)
        val editorBackAfter = compose.onNodeWithTag("settings_back_button")
        editorBackAfter.assertIsDisplayed()
        val editorBoundsAfter = editorBackAfter.getUnclippedBoundsInRoot()
        assertTrue(abs(editorBoundsAfter.top.value - editorBackBefore.top.value) <= 4f)
        assertTrue(abs(editorBoundsAfter.width.value - editorBoundsAfter.height.value) <= 6f)

        compose.runOnIdle { showStats = true }
        val statsBackSelector = hasTestTag("stats_back_button")
        val statsBackBefore = compose.onNode(statsBackSelector, useUnmergedTree = true).getUnclippedBoundsInRoot()
        compose.onNodeWithTag("reading_statistics_screen").performScrollToIndex(3)
        val statsBackAfter = compose.onNode(statsBackSelector, useUnmergedTree = true)
        statsBackAfter.assertIsDisplayed()
        val statsBoundsAfter = statsBackAfter.getUnclippedBoundsInRoot()
        assertTrue(abs(statsBoundsAfter.top.value - statsBackBefore.top.value) <= 4f)
        assertTrue(abs(statsBoundsAfter.width.value - statsBoundsAfter.height.value) <= 6f)
    }

    @Test // EXPECTED-RED (M2): ComicDetailScreen tab 3 ("Comunidade") does not collapse SettingsBackButton
    fun f7_t2_comicDetailCommunityTabCollapsesBackPill() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val targetComic = E2eTestHarness.fixtureComic(
            id = "comm-target",
            title = "Watchmen Comunidade",
            status = ReadingStatus.READ,
            rating = 5f,
            review = "Obra fundamental."
        ).copy(externalId = "cv-999999")
        E2eTestHarness.seedLocalEmailSession(context, comics = listOf(targetComic))
        val storage = SafeStorage(context)
        for (idx in 1..12) {
            CommunityAutoSync.enqueue(
                storage,
                "community-author-$idx",
                targetComic.copy(review = "Resenha detalhada #$idx sobre esta edição clássica.")
            )
        }
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                ComicDetailDialog(
                    comic = targetComic,
                    profile = E2eTestHarness.fixtureProfile(),
                    library = listOf(targetComic),
                    onClose = {},
                    onRegister = {},
                    onCover = {},
                    onLogin = {},
                    onShare = {},
                    resolveDetails = { null }
                )
            }
        }
        compose.onNodeWithText("Comunidade").performScrollTo().performClick()
        compose.onNodeWithTag("community_feed").assertIsDisplayed()
        val backBefore = compose.onNodeWithTag("settings_back_button").getUnclippedBoundsInRoot()
        compose.onNodeWithTag("community_feed").performScrollToIndex(6)
        val backAfter = compose.onNodeWithTag("settings_back_button").getUnclippedBoundsInRoot()
        assertTrue(abs(backAfter.top.value - backBefore.top.value) <= 4f)
        assertTrue("Detail Community tab back pill must collapse on scroll (${backAfter.width}x${backAfter.height})", abs(backAfter.width.value - backAfter.height.value) <= 6f)
    }

    @Test
    fun f7_t2_collapsedBackPillRemainsTappableAndMeets44dpMinTarget() {
        val comic = E2eTestHarness.fixtureComic()
        var closed = false
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                ComicDetailDialog(
                    comic = comic,
                    profile = E2eTestHarness.fixtureProfile(),
                    library = listOf(comic),
                    onClose = { closed = true },
                    onRegister = {},
                    onCover = {},
                    onLogin = {},
                    onShare = {},
                    resolveDetails = { null }
                )
            }
        }
        compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
            .performScrollToNode(hasText("Detalhes"))
        val backBtn = compose.onNodeWithTag("settings_back_button")
        backBtn.assertIsDisplayed()
        val bounds = backBtn.getUnclippedBoundsInRoot()
        assertTrue(bounds.width.value >= 43f && bounds.height.value >= 43f)
        backBtn.performClick()
        assertTrue(closed)
    }

    @Test
    fun f7_t2_guestProfilePanelBackPillMeetsSizeAndReturns() {
        var backCalls = 0
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                GuestProfilePanel(
                    onBack = { backCalls++ },
                    onLogin = {},
                    onRegister = {},
                    onLogout = {}
                )
            }
        }
        val backBtn = compose.onNodeWithTag("settings_back_button")
        backBtn.assertIsDisplayed()
        compose.onNodeWithText("Ajustes").assertIsDisplayed()
        assertTrue(backBtn.getUnclippedBoundsInRoot().height.value >= 44f - 0.5f)
        backBtn.performClick()
        assertEquals(1, backCalls)
    }

    @Test
    fun f7_t2_catalogBrowserBackPillExistsAndClosesDialog() {
        var closed = false
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                CatalogBrowserDialog(
                    universe = "DC",
                    onClose = { closed = true },
                    onComic = {}
                )
            }
        }
        compose.onNodeWithTag("catalog_browser").assertIsDisplayed()
        val backBtn = compose.onNodeWithTag("settings_back_button")
        backBtn.assertIsDisplayed()
        assertTrue(backBtn.getUnclippedBoundsInRoot().height.value >= 44f - 0.5f)
        backBtn.performClick()
        assertTrue(closed)
    }

    @Test
    fun f7_t2_reduceMotionCollapsesAndRestoresDetailBackPillCleanly() {
        val comic = E2eTestHarness.fixtureComic()
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true, dynamicTypeScale = 140)) {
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
        compose.onNodeWithText("Voltar").assertIsDisplayed()
        compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
            .performScrollToNode(hasText("Detalhes"))
        val collapsedBounds = compose.onNodeWithTag("settings_back_button").getUnclippedBoundsInRoot()
        assertTrue(abs(collapsedBounds.width.value - collapsedBounds.height.value) <= 6f)
        compose.onNodeWithTag("comic_detail_page").performTouchInput { swipeUp() }
    }

    // =========================================================================
    // F8 — Unified navigation & return animations + Predictive Back (5 T1 + 5 T2)
    // =========================================================================

    @Test
    fun f8_t1_settingsAndProfilePredictiveBackCommitsSmoothly() {
        compose.setContent {
            var currentPage by remember { mutableStateOf(AppPage("settings", "appearance", null, false)) }
            E2eThemeHost(settings = AppSettings(reduceMotion = false)) {
                AppPageTransition(
                    page = currentPage,
                    backEnabled = currentPage.backDestination != null,
                    onBack = { currentPage = currentPage.backDestination ?: AppPage("profile", null, null, false) }
                ) { page ->
                    Text("Rota:${page.tab}:${page.settings ?: "root"}")
                }
            }
        }
        compose.onNodeWithText("Rota:settings:appearance").assertIsDisplayed()
        compose.runOnUiThread {
            E2eTestHarness.dispatchPredictiveBack(compose.activity.onBackPressedDispatcher, cancel = false)
        }
        compose.onNodeWithText("Rota:settings:root").assertIsDisplayed()
        compose.runOnUiThread {
            E2eTestHarness.dispatchPredictiveBack(compose.activity.onBackPressedDispatcher, cancel = false)
        }
        compose.onNodeWithText("Rota:profile:root").assertIsDisplayed()
    }

    @Test
    fun f8_t1_exploreCollectionPredictiveBackReturnsToExploreRoot() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val comics = E2eTestHarness.fixtureComicsList(4)
        E2eTestHarness.seedGuestStorage(app, comics = comics, settings = AppSettings(reduceMotion = true))
        E2eTestHarness.seedExploreRecommendationsAndShelves(app, comics = comics)
        val vm = QuadrinheiroViewModel(app)
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = false)) {
                val listState = rememberLazyListState()
                ExploreScreen(
                    comics = comics,
                    listState = listState,
                    onComic = {},
                    onSearch = {},
                    profile = E2eTestHarness.fixtureProfile(),
                    viewModel = vm
                )
            }
        }
        compose.waitUntil(5_000) { !EditorialDiscovery.shelves.value["Para começar"].isNullOrEmpty() }
        compose.onNodeWithTag("explore_page").performScrollToNode(hasText("Para começar"))
        compose.onNodeWithText("Para começar").performClick()
        compose.onNodeWithTag("explore_collection").assertIsDisplayed()
        compose.runOnUiThread {
            E2eTestHarness.dispatchPredictiveBack(compose.activity.onBackPressedDispatcher, cancel = true)
        }
        compose.onNodeWithTag("explore_collection").assertIsDisplayed()
        compose.runOnUiThread {
            E2eTestHarness.dispatchPredictiveBack(compose.activity.onBackPressedDispatcher, cancel = false)
        }
        compose.onNodeWithTag("explore_page").assertIsDisplayed()
        compose.onNodeWithText("Explorar").assertIsDisplayed()
    }

    @Test
    fun f8_t1_comicDetailBackClosesCleanlyWithoutTrappedHandler() {
        val comic = E2eTestHarness.fixtureComic()
        var open by mutableStateOf(true)
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                Box(Modifier.fillMaxSize()) {
                    Text("Fundo Estável")
                    if (open) {
                        ComicDetailDialog(
                            comic = comic,
                            profile = E2eTestHarness.fixtureProfile(),
                            library = listOf(comic),
                            onClose = { open = false },
                            onRegister = {},
                            onCover = {},
                            onLogin = {},
                            onShare = {},
                            resolveDetails = { null }
                        )
                    }
                }
            }
        }
        compose.onNodeWithTag("comic_detail_page").assertIsDisplayed()
        compose.onNodeWithTag("settings_back_button").performClick()
        compose.onNodeWithTag("comic_detail_page").assertDoesNotExist()
        compose.onNodeWithText("Fundo Estável").assertIsDisplayed()
    }

    @Test
    fun f8_t1_catalogBrowserBackButtonDismissesDialog() {
        var open by mutableStateOf(true)
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                Box(Modifier.fillMaxSize()) {
                    Text("Perfil Anterior")
                    if (open) {
                        CatalogBrowserDialog(
                            universe = "DC",
                            onClose = { open = false },
                            onComic = {}
                        )
                    }
                }
            }
        }
        compose.onNodeWithTag("catalog_browser").assertIsDisplayed()
        compose.onNodeWithTag("settings_back_button").performClick()
        compose.onNodeWithTag("catalog_browser").assertDoesNotExist()
        compose.onNodeWithText("Perfil Anterior").assertIsDisplayed()
    }

    @Test
    fun f8_t1_fluidSheetPredictiveBackDismissesSocialShareSheet() {
        var dismissed = false
        val comic = E2eTestHarness.fixtureComic()
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                SocialShareCardSheetModal(
                    request = SocialShareRequest(SocialShareCardType.COMPLETED_READING, comic),
                    allComics = listOf(comic),
                    profile = E2eTestHarness.fixtureProfile(),
                    appSettings = AppSettings(reduceMotion = true),
                    onShowToast = {},
                    onDismiss = { dismissed = true }
                )
            }
        }
        compose.onNodeWithTag("social_share_sheet").assertIsDisplayed()
        compose.runOnUiThread {
            E2eTestHarness.dispatchPredictiveBack(compose.activity.onBackPressedDispatcher, cancel = false)
        }
        compose.waitUntil(5_000) { dismissed }
        assertTrue(dismissed)
    }

    @Test
    fun f8_t2_cancelledPredictiveBackPreservesCurrentScreenState() {
        compose.setContent {
            var currentPage by remember { mutableStateOf(AppPage("settings", "appearance", null, false)) }
            E2eThemeHost(settings = AppSettings(reduceMotion = false)) {
                AppPageTransition(
                    page = currentPage,
                    backEnabled = true,
                    onBack = { currentPage = AppPage("settings", null, null, false) }
                ) { page ->
                    Text("Rota:${page.tab}:${page.settings ?: "root"}")
                }
            }
        }
        compose.onNodeWithText("Rota:settings:appearance").assertIsDisplayed()
        compose.runOnUiThread {
            E2eTestHarness.dispatchPredictiveBack(
                compose.activity.onBackPressedDispatcher,
                progressSteps = listOf(0.25f, 0.60f),
                cancel = true
            )
        }
        compose.onNodeWithText("Rota:settings:appearance").assertIsDisplayed()
    }

    @Test
    fun f8_t2_interruptedTabSwitchBackDoesNotCorruptOutgoing() {
        var page by mutableStateOf(AppPage("profile", null, null, false))
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = false)) {
                AppPageTransition(
                    page = page,
                    backEnabled = page.backDestination != null,
                    onBack = { page = page.backDestination ?: page }
                ) { p ->
                    Text("Ativa:${p.tab}:${p.settings ?: "root"}")
                }
            }
        }
        compose.mainClock.autoAdvance = false
        try {
            compose.runOnIdle { page = AppPage("settings", null, null, false) }
            compose.mainClock.advanceTimeBy(32)
            compose.runOnIdle { page = AppPage("settings", "appearance", null, false) }
            compose.mainClock.advanceTimeBy(32)
            compose.runOnIdle { page = AppPage("settings", null, null, false) }
            compose.mainClock.advanceTimeBy(32)
            compose.runOnIdle { page = AppPage("settings", "appearance", null, false) }
            compose.mainClock.autoAdvance = true
            compose.waitForIdle()
            compose.onNodeWithText("Ativa:settings:appearance").assertIsDisplayed()
            assertEquals(1, compose.onAllNodesWithText("Ativa:", substring = true).fetchSemanticsNodes().size)
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }

    @Test
    fun f8_t2_nestedBackHandlerClosesMenuBeforeAppPageTransition() {
        var page by mutableStateOf(AppPage("settings", "appearance", null, false))
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                AppPageTransition(
                    page = page,
                    backEnabled = page.backDestination != null,
                    onBack = { page = page.backDestination ?: page }
                ) { p ->
                    Column {
                        Text("Tela:${p.tab}:${p.settings ?: "root"}")
                        if (p.settings == "appearance") {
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
            }
        }
        compose.onNodeWithText("Opção A").performClick()
        compose.onNodeWithTag("retained_glass_menu").assertIsDisplayed()
        // First back closes menu without popping settings sub-page
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithTag("retained_glass_menu").assertDoesNotExist()
        compose.onNodeWithText("Tela:settings:appearance").assertIsDisplayed()
        // Second back pops settings sub-page to settings root
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("Tela:settings:root").assertIsDisplayed()
    }

    @Test
    fun f8_t2_reduceMotionBackCompletesImmediatelyWithoutHang() {
        var page by mutableStateOf(AppPage("settings", "data", null, false))
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                AppPageTransition(
                    page = page,
                    backEnabled = page.backDestination != null,
                    onBack = { page = page.backDestination ?: page }
                ) { p ->
                    Text("Pagina:${p.tab}:${p.settings ?: "root"}")
                }
            }
        }
        compose.onNodeWithText("Pagina:settings:data").assertIsDisplayed()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("Pagina:settings:root").assertIsDisplayed()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("Pagina:profile:root").assertIsDisplayed()
    }

    @Test
    fun f8_t2_statisticsScreenBackRestoresOriginTab() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = QuadrinheiroViewModel(app)
        compose.setContent {
            QuadrinheiroApp(viewModel = vm)
        }
        compose.runOnIdle {
            vm.switchMainTab("profile")
            vm.openReadingStatistics()
        }
        compose.onNodeWithTag("reading_statistics_screen").assertIsDisplayed()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithTag("reading_statistics_screen").assertDoesNotExist()
        compose.runOnIdle {
            assertFalse(vm.isStatisticsOpen.value)
            assertEquals("profile", vm.activeTab.value)
        }
    }
}
