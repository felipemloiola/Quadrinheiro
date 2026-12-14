package com.example.e2e

import android.app.Application
import android.content.Context
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.core.app.ApplicationProvider
import com.example.QuadrinheiroApp
import com.example.data.CloudUserPreferences
import com.example.data.ComicList
import com.example.data.CommunityAutoSync
import com.example.data.SafeStorage
import com.example.model.AppSettings
import com.example.model.AuthMode
import com.example.model.ComicMoment
import com.example.model.ReadingStatus
import com.example.ui.components.AppleMenuPicker
import com.example.ui.components.BannerCropModal
import com.example.ui.components.CatalogSheetModal
import com.example.ui.components.ExpandedComicCover
import com.example.ui.components.ListCoverCropDialog
import com.example.ui.components.ListEditor
import com.example.ui.components.LoadingLine
import com.example.ui.components.ProgressiveBlurBackdrop
import com.example.ui.components.SegmentOption
import com.example.ui.components.SheetToolbar
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BannerArtworkPicker
import com.example.ui.screens.ComicDetailDialog
import com.example.ui.screens.CommunityCommentComposer
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.ProfileEditorScreen
import com.example.ui.screens.ReaderProfileScreen
import com.example.ui.screens.SettingsTabScreen
import com.example.ui.screens.WelcomeIntroScreen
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
class E2eTier3PairwiseTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        E2eTestHarness.seedGuestStorage(context, settings = AppSettings(reduceMotion = true))
        E2eTestHarness.setNetworkOnline(context, true)
    }

    @Test // F1 + F3 + F6 (EXPECTED-RED until M1/M2 complete)
    fun pairwise_01_f1_f3_f6_detailMoreMenuWhySheetAndInPlaceReadingLog() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = QuadrinheiroViewModel(app)
        val rec = E2eTestHarness.fixtureRecommendation()
        compose.setContent {
            QuadrinheiroApp(viewModel = vm)
        }
        compose.runOnIdle { vm.openInfoSynopsisModal(rec.comic, rec) }
        compose.onNodeWithTag("open_comic_page").performClick()
        compose.onNodeWithContentDescription("Mais opções").performClick()
        compose.onNodeWithTag("retained_glass_menu").assertIsDisplayed()
        compose.onNodeWithText("Por que esta HQ?").performClick()
        compose.onNodeWithText("Já li / Quero ler…").performClick()
        compose.onNodeWithTag("editor_list").assertIsDisplayed()
        compose.onNodeWithTag("comic_detail_page").assertExists()
        compose.onNodeWithTag("modal_cancel_button").performClick()
        compose.onNodeWithTag("comic_detail_page").assertIsDisplayed()
    }

    @Test // F2 + F12 + F6 (EXPECTED-RED until M1/M2 complete)
    fun pairwise_02_f2_f12_f6_centeredShareIconAndShareSheetAndInPlaceDetail() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val comic = E2eTestHarness.fixtureComic(
            id = "pw2-c1",
            title = "Watchmen Pairwise",
            moments = listOf(ComicMoment("m1", 12, "⚡ Momento Épico", "Citações"))
        )
        E2eTestHarness.seedGuestStorage(app, comics = listOf(comic), settings = AppSettings(reduceMotion = true, reduceTransparency = true))
        val vm = QuadrinheiroViewModel(app)
        var density = Density(1f)
        compose.setContent {
            density = LocalDensity.current
            QuadrinheiroApp(viewModel = vm)
        }
        compose.runOnIdle { vm.openInfoSynopsisModal(comic) }
        compose.onNodeWithTag("open_comic_page").performClick()
        val shareBtn = compose.onNodeWithContentDescription("Compartilhar")
        val metrics = E2eTestHarness.analyzeIconInk(E2eTestHarness.rasterizeNode(shareBtn), density)
        val dyMassDp = with(density) { abs(metrics.inkMassCenterYPx - metrics.buttonCenterYPx).toDp().value }
        assertTrue("ShareIos vertical center offset <= 0.8dp (was $dyMassDp)", dyMassDp <= 0.8f)

        shareBtn.performClick()
        compose.onNodeWithTag("social_share_sheet").assertIsDisplayed()
        compose.onNodeWithText("Momento").performClick()
        compose.onNodeWithTag("social_share_close_button").performClick()

        compose.onNodeWithText("Editar registro").performClick()
        compose.onNodeWithTag("editor_list").assertIsDisplayed()
        compose.onNodeWithTag("comic_detail_page").assertExists()
    }

    @Test // F7 + F8 + F4 (EXPECTED-RED until M2 completes F7 on ExploreScreen)
    fun pairwise_03_f7_f8_f4_exploreCollapsingBackPillPredictiveBackAndProgressiveBlur() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val comics = E2eTestHarness.fixtureComicsList(6)
        E2eTestHarness.seedGuestStorage(app, comics = comics, settings = AppSettings(reduceMotion = true))
        E2eTestHarness.seedExploreRecommendationsAndShelves(app, comics = comics)
        val vm = QuadrinheiroViewModel(app)
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                Box(Modifier.fillMaxSize()) {
                    val listState = rememberLazyListState()
                    ExploreScreen(
                        comics = comics,
                        listState = listState,
                        onComic = {},
                        onSearch = {},
                        profile = E2eTestHarness.fixtureProfile(),
                        viewModel = vm
                    )
                    ProgressiveBlurBackdrop(
                        tintColor = Color.Black.copy(alpha = 0.2f),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    )
                }
            }
        }
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("Para você").fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodesWithText("Recomendada E2E #0").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Para você").performClick()
        compose.onNodeWithTag("explore_collection").assertIsDisplayed()
        val backBefore = compose.onNodeWithTag("settings_back_button").getUnclippedBoundsInRoot()
        compose.onNodeWithTag("explore_collection").performScrollToIndex(4)
        val backAfter = compose.onNodeWithTag("settings_back_button").getUnclippedBoundsInRoot()
        assertTrue(abs(backAfter.top.value - backBefore.top.value) <= 4f)
        assertTrue(abs(backAfter.width.value - backAfter.height.value) <= 6f)

        compose.runOnUiThread {
            E2eTestHarness.dispatchPredictiveBack(compose.activity.onBackPressedDispatcher, cancel = true)
        }
        compose.onNodeWithTag("explore_collection").assertIsDisplayed()
        compose.runOnUiThread {
            E2eTestHarness.dispatchPredictiveBack(compose.activity.onBackPressedDispatcher, cancel = false)
        }
        compose.onNodeWithTag("explore_page").assertIsDisplayed()
    }

    @Test // F5 + F10 + F11 (EXPECTED-RED until M2 completes F5)
    fun pairwise_04_f5_f10_f11_favoritePickerProfileEditorAndBannerCrop() {
        val fav = E2eTestHarness.fixtureComic(id = "pw4-fav", title = "HQ Showcase")
        var step by mutableStateOf(0)
        var savedBanner = ""
        val bmp = E2eTestHarness.createTestBitmap(240, 120)
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                when (step) {
                    0 -> {
                        val listState = rememberLazyListState()
                        ReaderProfileScreen(
                            comics = listOf(fav),
                            profile = E2eTestHarness.fixtureProfile(),
                            settings = AppSettings(reduceMotion = true),
                            listState = listState,
                            onSettings = {},
                            onLibrary = {},
                            onEditProfile = { step = 1 },
                            onUpdateShowcase = { _, _, _ -> },
                            onComic = {},
                            onStatistics = {}
                        )
                    }
                    1 -> ProfileEditorScreen(
                        profile = E2eTestHarness.fixtureProfile(),
                        settings = AppSettings(reduceMotion = true),
                        onBack = { step = 0 },
                        onSave = { _, _ -> true }
                    )
                    2 -> BannerArtworkPicker(
                        initialQuery = "Batman",
                        initialKind = "volume",
                        onClose = { step = 1 },
                        onGallery = { step = 3 },
                        onChoose = {}
                    )
                    else -> BannerCropModal(
                        bitmap = bmp,
                        onDismiss = { step = 1 },
                        onConfirm = { savedBanner = it; step = 1 }
                    )
                }
            }
        }
        compose.onNodeWithTag("reader_profile").performScrollToNode(hasTestTag("favorite-comic-0"))
        E2eTestHarness.clickFavoriteComicSlot(compose, 0)
        compose.onNodeWithText("HQ favorita").assertIsDisplayed()
        E2eTestHarness.assertNoMaterialBottomSheet(compose)
        compose.onNodeWithText("Fechar").performClick()

        compose.runOnIdle { step = 2 }
        compose.onNodeWithTag("banner_artwork_picker").assertIsDisplayed()
        compose.onNodeWithText("Abrir galeria").performClick()
        compose.onNodeWithTag("banner_crop").assertIsDisplayed()
        compose.onNodeWithTag("confirm_crop_banner_button").performScrollTo().performClick()
        compose.waitUntil(5_000) { savedBanner.startsWith("data:image/jpeg;base64,") }
    }

    @Test // F9 + F6 + F8 (EXPECTED-RED until M2 completes F6)
    fun pairwise_05_f9_f6_f8_curationListDetailInPlaceRegisterAndBack() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val comic = E2eTestHarness.fixtureComic(id = "pw5-c1", title = "Sandman Pairwise")
        val list = E2eTestHarness.fixtureComicList(name = "Lista Pairwise", comics = listOf(comic))
        E2eTestHarness.seedGuestStorage(app, comics = listOf(comic), settings = AppSettings(reduceMotion = true))
        E2eTestHarness.createGuestCurationController(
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
        compose.onNodeWithText("Lista Pairwise").performClick()
        compose.onNodeWithText("Sandman Pairwise").performClick()
        compose.onNodeWithTag("comic_detail_page").assertIsDisplayed()
        compose.onNodeWithText("Editar registro").performClick()
        compose.onNodeWithTag("editor_list").assertIsDisplayed()
        compose.onNodeWithTag("comic_detail_page").assertExists()
        compose.onNodeWithTag("modal_cancel_button").performClick()
        compose.onNodeWithTag("comic_detail_page").assertIsDisplayed()
        compose.onNodeWithTag("settings_back_button").performClick()
        compose.onNodeWithTag("comic_detail_page").assertDoesNotExist()
        compose.onNodeWithText("Lista Pairwise").assertIsDisplayed()
    }

    @Test // F11 + F10 + F13
    fun pairwise_06_f11_f10_f13_welcomeAuthGuestSettingsUpdateAnchorAndInvariants() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        var stage by mutableStateOf(0)
        var guestEntered = false
        val vm = QuadrinheiroViewModel(app)
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                when (stage) {
                    0 -> WelcomeIntroScreen(onContinue = { stage = 1 })
                    1 -> AuthScreen(
                        isLoading = false,
                        feedbackMessage = null,
                        isFeedbackError = false,
                        initialMode = AuthMode.LOGIN,
                        onClearFeedback = {},
                        onLoginWithEmail = { _, _ -> },
                        onRegisterWithEmail = { _, _, _ -> },
                        onLoginWithGoogle = {},
                        onContinueAsGuest = { guestEntered = true; stage = 2 },
                        onResetPassword = {}
                    )
                    else -> {
                        val listState = rememberLazyListState()
                        SettingsTabScreen(
                            viewModel = vm,
                            comics = emptyList(),
                            profile = E2eTestHarness.fixtureProfile(),
                            appSettings = AppSettings(reduceMotion = true),
                            settingsSubPage = null,
                            settingsParentPage = null,
                            apiDiagnostics = null,
                            isTestingApis = false,
                            listState = listState,
                            onOpenSidebar = {},
                            onQuickRegister = {}
                        )
                    }
                }
            }
        }
        compose.onNodeWithTag("welcome_start_button").performClick()
        compose.onNodeWithTag("welcome_primary_button").performClick()
        compose.onNodeWithTag("auth_guest_button").performScrollTo().performClick()
        compose.runOnIdle { assertTrue(guestEntered) }
        compose.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("settings_update_button"))
        compose.onNodeWithTag("settings_update_button").assertIsDisplayed()
        val fields = CloudUserPreferences::class.java.declaredFields.count { !it.isSynthetic && it.name != "Companion" }
        assertTrue(fields <= 45)
    }

    @Test // F4 + F7 + F12
    fun pairwise_07_f4_f7_f12_reduceTransparencyReduceMotionAcrossBackPillAndLoading() {
        var backClicks = 0
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceTransparency = true, reduceMotion = true)) {
                Column {
                    com.example.ui.screens.SettingsBackButton(onBack = { backClicks++ }, label = "Perfil")
                    LoadingLine(Modifier.testTag("pw7_line"))
                    com.example.ui.components.LoadingSpinner(Modifier.testTag("pw7_spinner"))
                }
            }
        }
        compose.onNodeWithText("Carregando…").assertIsDisplayed()
        compose.onNodeWithTag("pw7_spinner").assertIsDisplayed()
        compose.onNodeWithTag("settings_back_button").performClick()
        assertEquals(1, backClicks)
    }

    @Test // F1 + F2 + F9
    fun pairwise_08_f1_f2_f9_listEditorActionMenuShareAndGlassFields() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val comics = E2eTestHarness.fixtureComicsList(2)
        val list = E2eTestHarness.fixtureComicList(comics = comics)
        var shareTriggered = false
        compose.setContent {
            val scope = rememberCoroutineScope()
            val controller = remember { E2eTestHarness.createGuestCurationController(context, scope, listOf(list)) }
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                Column {
                    SheetToolbar(
                        title = "Curadoria",
                        closeTag = "pw8_close",
                        shareTag = "pw8_share",
                        onClose = {},
                        onShare = { shareTriggered = true },
                        onSave = {},
                        expandLabel = "Expandir painel",
                        onToggleExpand = {}
                    )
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
        }
        compose.onNodeWithTag("pw8_share").performClick()
        assertTrue(shareTriggered)
        compose.onNodeWithText("Nome").performTextInput(" Atualizada")
        compose.onNodeWithText("Privada").performScrollTo().performClick()
        compose.onNodeWithTag("retained_glass_menu").assertIsDisplayed()
    }

    @Test // F3 + F5 + F13
    fun pairwise_09_f3_f5_f13_favoriteShowcasePersistenceAndCloudPreferencesBounds() {
        val fav = E2eTestHarness.fixtureComic(id = "pw9-fav", title = "Akira Pairwise")
        var settingsState by mutableStateOf(AppSettings(reduceMotion = true))
        compose.setContent {
            E2eThemeHost(settings = settingsState) {
                Column {
                    AppleMenuPicker(
                        options = listOf(SegmentOption("RECENT", "Mais Recentes"), SegmentOption("RATING", "Melhor Avaliação")),
                        value = settingsState.defaultShelfSort,
                        onChange = { settingsState = settingsState.copy(defaultShelfSort = it) }
                    )
                    val listState = rememberLazyListState()
                    ReaderProfileScreen(
                        comics = listOf(fav),
                        profile = E2eTestHarness.fixtureProfile(),
                        settings = settingsState,
                        listState = listState,
                        onSettings = {},
                        onLibrary = {},
                        onEditProfile = {},
                        onUpdateShowcase = { ids, chars, details ->
                            settingsState = settingsState.copy(
                                profileFavoriteComicIds = ids,
                                profileFavoriteCharacters = chars,
                                profileShowcaseDetails = details
                            )
                        },
                        onComic = {},
                        onStatistics = {}
                    )
                }
            }
        }
        compose.onNodeWithText("Mais Recentes").performClick()
        compose.onNodeWithTag("retained_glass_menu").assertIsDisplayed()
        compose.onNodeWithText("Melhor Avaliação").performClick()
        compose.onNodeWithTag("reader_profile").performScrollToNode(hasTestTag("favorite-comic-0"))
        E2eTestHarness.clickFavoriteComicSlot(compose, 0)
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("Akira Pairwise").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Akira Pairwise").performClick()

        val cloud = CloudUserPreferences.fromAppSettings(settingsState)
        assertEquals(listOf("pw9-fav"), cloud.profileFavoriteComicIds)
        assertEquals("RATING", cloud.defaultShelfSort)
    }

    @Test // F1 + F7 + F10 (EXPECTED-RED until M2 completes F7 on Detail Community tab)
    fun pairwise_10_f1_f7_f10_communityFeedCommentsAndCollapsedBackPill() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val targetComic = E2eTestHarness.fixtureComic(
            id = "pw10-c",
            title = "Maus Pairwise",
            status = ReadingStatus.READ,
            rating = 5f,
            review = "Leitura essencial."
        ).copy(externalId = "cv-888888")
        E2eTestHarness.seedLocalEmailSession(context, comics = listOf(targetComic))
        val storage = SafeStorage(context)
        for (idx in 1..12) {
            CommunityAutoSync.enqueue(storage, "pw10-author-$idx", targetComic.copy(review = "Comentário #$idx"))
        }
        var sentComment = ""
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                Column {
                    CommunityCommentComposer(enabled = true, onRefresh = {}, onSend = { sentComment = it })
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
        }
        compose.onNodeWithText("Comunidade").performScrollTo().performClick()
        val backBefore = compose.onNodeWithTag("settings_back_button").getUnclippedBoundsInRoot()
        compose.onNodeWithTag("community_feed").performScrollToIndex(6)
        val backAfter = compose.onNodeWithTag("settings_back_button").getUnclippedBoundsInRoot()
        assertTrue(abs(backAfter.width.value - backAfter.height.value) <= 6f)
        assertTrue(abs(backAfter.top.value - backBefore.top.value) <= 4f)
        assertFalse(sentComment.isNotEmpty())
    }

    @Test // F4 + F8 + F11
    fun pairwise_11_f4_f8_f11_expandedComicCoverZoomAndBackAndReduceMotion() {
        var coverOpen by mutableStateOf(true)
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true, reduceTransparency = true)) {
                Box(Modifier.fillMaxSize()) {
                    Text("Detalhe Base")
                    if (coverOpen) {
                        ExpandedComicCover(
                            url = "",
                            title = "Capa Zoom Pairwise",
                            inPlace = true,
                            onClose = { coverOpen = false }
                        )
                    }
                }
            }
        }
        compose.onNodeWithText("Ajustar ampliação").assertDoesNotExist()
        compose.onNodeWithContentDescription("Zoom da capa").assertDoesNotExist()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitUntil(5_000) { !coverOpen }
        compose.onNodeWithText("Detalhe Base").assertIsDisplayed()
    }

    @Test // F2 + F3 + F12 (EXPECTED-RED until M1 centers ShareIos)
    fun pairwise_12_f2_f3_f12_sheetToolbarShareAndCatalogModalMenu() {
        val comic = E2eTestHarness.fixtureComic(id = "pw12-c", title = "Vagabond")
        var density = Density(1f)
        var shared = false
        compose.setContent {
            density = LocalDensity.current
            E2eThemeHost(settings = AppSettings(reduceMotion = true, reduceTransparency = true, colorScheme = "light")) {
                CatalogSheetModal(
                    selectedComic = comic,
                    isExistingInShelf = true,
                    isSheetExpanded = true,
                    appSettings = AppSettings(reduceMotion = true, reduceTransparency = true, colorScheme = "light"),
                    onUpdateComic = {},
                    onToggleExpand = {},
                    onSave = {},
                    onDelete = {},
                    onDismiss = {},
                    onShareComic = { _, _, _ -> shared = true }
                )
            }
        }
        val shareBtn = compose.onNodeWithTag("modal_share_card_button")
        shareBtn.assertIsDisplayed()
        val metrics = E2eTestHarness.analyzeIconInk(E2eTestHarness.rasterizeNode(shareBtn), density)
        val dyMassDp = with(density) { abs(metrics.inkMassCenterYPx - metrics.buttonCenterYPx).toDp().value }
        assertTrue("SheetToolbar ShareIos vertical offset <= 0.8dp (was $dyMassDp)", dyMassDp <= 0.8f)
        shareBtn.performClick()
        assertTrue(shared)
    }

    @Test // F5 + F9 + F11
    fun pairwise_13_f5_f9_f11_profileFavoriteSelectionWithListCoverCropAndGlassFields() {
        val comic = E2eTestHarness.fixtureComic(id = "pw13-c", title = "Daytripper")
        val list = E2eTestHarness.fixtureComicList(name = "Lista Capa", comics = listOf(comic.copy(coverUrl = "https://example.org/cover.jpg")))
        var mode by mutableStateOf(0)
        var appliedCrop = false
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                if (mode == 0) {
                    val listState = rememberLazyListState()
                    ReaderProfileScreen(
                        comics = listOf(comic),
                        profile = E2eTestHarness.fixtureProfile(),
                        settings = AppSettings(reduceMotion = true),
                        listState = listState,
                        onSettings = {},
                        onLibrary = { mode = 1 },
                        onEditProfile = {},
                        onUpdateShowcase = { _, _, _ -> },
                        onComic = {},
                        onStatistics = {}
                    )
                } else {
                    ListCoverCropDialog(
                        initial = list,
                        onApply = { appliedCrop = true },
                        onBack = { mode = 0 }
                    )
                }
            }
        }
        compose.onNodeWithTag("reader_profile").performScrollToNode(hasText("Biblioteca"))
        compose.onNodeWithText("Biblioteca").performClick()
        compose.onNodeWithText("Ajustar capa").assertIsDisplayed()
        compose.onNodeWithText("Usar capa").performClick()
        compose.waitUntil(5_000) { appliedCrop }
    }
}
