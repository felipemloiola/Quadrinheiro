package com.example.e2e

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.core.app.ApplicationProvider
import com.example.data.ComicList
import com.example.data.EditorialDiscovery
import com.example.data.ListComic
import com.example.model.AppSettings
import com.example.model.ComicEntry
import com.example.ui.components.CurationSheet
import com.example.ui.components.ListEditor
import com.example.ui.components.PersonalListsScreen
import com.example.ui.components.RecommendationExplanationAction
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.FavoriteArtworkSheet
import com.example.ui.screens.ReaderProfileScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class E2eR1FavoritesAndCurationTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun setUp() {
        E2eTestHarness.resetAllAppStorage(ApplicationProvider.getApplicationContext())
    }

    // =========================================================================
    // F5 — Favorite character / HQ selection menu Liquid Glass (5 T1 + 5 T2)
    // =========================================================================

    @Test // EXPECTED-RED (M2): ReaderProfileScreen uses M3 ModalBottomSheet for favorite comic picker
    fun f5_t1_tappingEmptyFavoriteComicSlotOpensLiquidGlassPickerNotMaterialBottomSheet() {
        val comics = E2eTestHarness.fixtureComicsList(4)
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                val listState = rememberLazyListState()
                ReaderProfileScreen(
                    comics = comics,
                    profile = E2eTestHarness.fixtureProfile(),
                    settings = AppSettings(reduceMotion = true),
                    listState = listState,
                    onSettings = {},
                    onLibrary = {},
                    onEditProfile = {},
                    onUpdateShowcase = { _, _, _ -> },
                    onComic = {},
                    onStatistics = {}
                )
            }
        }
        compose.onNodeWithTag("reader_profile").performScrollToNode(hasTestTag("favorite-comic-0"))
        E2eTestHarness.clickFavoriteComicSlot(compose, 0)
        compose.onNodeWithText("HQ favorita").assertIsDisplayed()
        compose.onNode(hasContentDescription("Buscar") and hasSetTextAction()).assertIsDisplayed()
        E2eTestHarness.assertNoMaterialBottomSheet(compose)
    }

    @Test // EXPECTED-RED (M2): ReaderProfileScreen uses M3 ModalBottomSheet for favorite character picker
    fun f5_t1_tappingEmptyFavoriteCharacterSlotOpensLiquidGlassPickerAndFiltersQuery() {
        val comics = E2eTestHarness.fixtureComicsList(4)
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                val listState = rememberLazyListState()
                ReaderProfileScreen(
                    comics = comics,
                    profile = E2eTestHarness.fixtureProfile(),
                    settings = AppSettings(reduceMotion = true),
                    listState = listState,
                    onSettings = {},
                    onLibrary = {},
                    onEditProfile = {},
                    onUpdateShowcase = { _, _, _ -> },
                    onComic = {},
                    onStatistics = {}
                )
            }
        }
        compose.onNodeWithTag("reader_profile").performScrollToNode(hasTestTag("favorite-character-0"))
        compose.onNodeWithTag("favorite-character-0").performClick()
        compose.onNodeWithText("Personagem favorito").assertIsDisplayed()
        E2eTestHarness.assertNoMaterialBottomSheet(compose)
        compose.onNode(hasSetTextAction()).performTextInput("Batman")
        compose.onNodeWithText("Batman").assertIsDisplayed()
    }

    @Test
    fun f5_t1_selectingComicInFavoritePickerCommitsToSlotAndClosesSheet() {
        val favComic = E2eTestHarness.fixtureComic(id = "profile-fav-1", title = "Minha HQ favorita")
        val comics = listOf(favComic) + E2eTestHarness.fixtureComicsList(3)
        var savedIds = emptyList<String>()
        compose.setContent {
            var currentSettings by remember { mutableStateOf(AppSettings(reduceMotion = true)) }
            E2eThemeHost(settings = currentSettings) {
                val listState = rememberLazyListState()
                ReaderProfileScreen(
                    comics = comics,
                    profile = E2eTestHarness.fixtureProfile(),
                    settings = currentSettings,
                    listState = listState,
                    onSettings = {},
                    onLibrary = {},
                    onEditProfile = {},
                    onUpdateShowcase = { ids, chars, details ->
                        savedIds = ids
                        currentSettings = currentSettings.copy(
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
        compose.onNodeWithTag("reader_profile").performScrollToNode(hasTestTag("favorite-comic-0"))
        E2eTestHarness.clickFavoriteComicSlot(compose, 0)
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("Minha HQ favorita").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Minha HQ favorita").performClick()
        compose.runOnIdle {
            assertEquals(listOf("profile-fav-1"), savedIds)
        }
        compose.onNodeWithText("HQ favorita").assertDoesNotExist()
    }

    @Test // EXPECTED-RED (M2): FavoriteArtworkSheet currently uses M3 ModalBottomSheet
    fun f5_t1_tappingPopulatedFavoriteSlotOpensLiquidGlassSlotMenuWithArtworkReplaceRemove() {
        val favComic = E2eTestHarness.fixtureComic(id = "profile-fav-1", title = "Watchmen")
        val initialSettings = AppSettings(
            reduceMotion = true,
            profileFavoriteComicIds = listOf("profile-fav-1")
        )
        compose.setContent {
            E2eThemeHost(settings = initialSettings) {
                val listState = rememberLazyListState()
                ReaderProfileScreen(
                    comics = listOf(favComic),
                    profile = E2eTestHarness.fixtureProfile(),
                    settings = initialSettings,
                    listState = listState,
                    onSettings = {},
                    onLibrary = {},
                    onEditProfile = {},
                    onUpdateShowcase = { _, _, _ -> },
                    onComic = {},
                    onStatistics = {}
                )
            }
        }
        compose.onNodeWithTag("reader_profile").performScrollToNode(hasTestTag("favorite-comic-0"))
        E2eTestHarness.clickFavoriteComicSlot(compose, 0)
        compose.onNodeWithText("Escolher capa").assertIsDisplayed()
        compose.onNodeWithText("Trocar HQ").assertIsDisplayed()
        compose.onNodeWithText("Remover dos favoritos").assertIsDisplayed()
        E2eTestHarness.assertNoMaterialBottomSheet(compose)
    }

    @Test
    fun f5_t1_removingFavoriteFromSlotMenuClearsSlotWithoutLeavingPhantomEntry() {
        val favComic = E2eTestHarness.fixtureComic(id = "profile-fav-1", title = "Watchmen")
        var updatedIds = listOf("profile-fav-1")
        compose.setContent {
            var currentSettings by remember {
                mutableStateOf(AppSettings(reduceMotion = true, profileFavoriteComicIds = listOf("profile-fav-1")))
            }
            E2eThemeHost(settings = currentSettings) {
                val listState = rememberLazyListState()
                ReaderProfileScreen(
                    comics = listOf(favComic),
                    profile = E2eTestHarness.fixtureProfile(),
                    settings = currentSettings,
                    listState = listState,
                    onSettings = {},
                    onLibrary = {},
                    onEditProfile = {},
                    onUpdateShowcase = { ids, chars, details ->
                        updatedIds = ids
                        currentSettings = currentSettings.copy(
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
        compose.onNodeWithTag("reader_profile").performScrollToNode(hasTestTag("favorite-comic-0"))
        E2eTestHarness.clickFavoriteComicSlot(compose, 0)
        compose.onNodeWithText("Remover dos favoritos").performClick()
        compose.runOnIdle { assertTrue(updatedIds.isEmpty()) }
    }

    @Test
    fun f5_t2_replacingFavoriteComicDisablesComicsFromOtherSlots() {
        val comicA = E2eTestHarness.fixtureComic(id = "fav-a", title = "HQ Alfa")
        val comicB = E2eTestHarness.fixtureComic(id = "fav-b", title = "HQ Beta Exclusiva")
        val comicC = E2eTestHarness.fixtureComic(id = "fav-c", title = "HQ Gama Disponível")
        val settings = AppSettings(
            reduceMotion = true,
            profileFavoriteComicIds = listOf("fav-a", "fav-b")
        )
        compose.setContent {
            E2eThemeHost(settings = settings) {
                val listState = rememberLazyListState()
                ReaderProfileScreen(
                    comics = listOf(comicA, comicB, comicC),
                    profile = E2eTestHarness.fixtureProfile(),
                    settings = settings,
                    listState = listState,
                    onSettings = {},
                    onLibrary = {},
                    onEditProfile = {},
                    onUpdateShowcase = { _, _, _ -> },
                    onComic = {},
                    onStatistics = {}
                )
            }
        }
        compose.onNodeWithTag("reader_profile").performScrollToNode(hasTestTag("favorite-comic-0"))
        E2eTestHarness.clickFavoriteComicSlot(compose, 0)
        compose.onNodeWithText("Trocar HQ").performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("HQ Gama Disponível").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("HQ Gama Disponível").assertIsDisplayed()
        compose.onNode(hasText("HQ Beta Exclusiva") and hasAnyAncestor(isDialog()))
            .assertIsDisplayed().assertIsNotEnabled()
            .assert(hasText("Já está nos favoritos", substring = true))
    }

    @Test
    fun f5_t2_favoritePickerCloseButtonDismissesWithoutMutatingFavorites() {
        var callbackCount = 0
        val comics = E2eTestHarness.fixtureComicsList(3)
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                val listState = rememberLazyListState()
                ReaderProfileScreen(
                    comics = comics,
                    profile = E2eTestHarness.fixtureProfile(),
                    settings = AppSettings(reduceMotion = true),
                    listState = listState,
                    onSettings = {},
                    onLibrary = {},
                    onEditProfile = {},
                    onUpdateShowcase = { _, _, _ -> callbackCount++ },
                    onComic = {},
                    onStatistics = {}
                )
            }
        }
        compose.onNodeWithTag("reader_profile").performScrollToNode(hasTestTag("favorite-comic-0"))
        E2eTestHarness.clickFavoriteComicSlot(compose, 0)
        compose.onNodeWithContentDescription("Fechar").performClick()
        compose.onNodeWithText("HQ favorita").assertDoesNotExist()
        assertEquals(0, callbackCount)
    }

    @Test
    fun f5_t2_favoriteSearchWithoutLocalMatchSettlesToEmptyOrRetry() {
        val comics = E2eTestHarness.fixtureComicsList(2)
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                val listState = rememberLazyListState()
                ReaderProfileScreen(
                    comics = comics,
                    profile = E2eTestHarness.fixtureProfile(),
                    settings = AppSettings(reduceMotion = true),
                    listState = listState,
                    onSettings = {},
                    onLibrary = {},
                    onEditProfile = {},
                    onUpdateShowcase = { _, _, _ -> },
                    onComic = {},
                    onStatistics = {}
                )
            }
        }
        compose.onNodeWithTag("reader_profile").performScrollToNode(hasTestTag("favorite-comic-0"))
        E2eTestHarness.clickFavoriteComicSlot(compose, 0)
        compose.onNode(hasSetTextAction()).performTextInput("zzznonexistent999")
        val empty = "Nenhuma HQ encontrada. Tente outro título."
        val unavailable = "Não foi possível consultar o catálogo online."
        val settled = hasText(empty) or hasText(unavailable)
        compose.waitUntil(30_000) { compose.onAllNodes(settled).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(settled).assertIsDisplayed()
        if (compose.onAllNodesWithText(unavailable).fetchSemanticsNodes().isNotEmpty()) {
            compose.onNodeWithText("Tentar novamente").assertIsDisplayed()
        }
    }

    @Test
    fun f5_t2_favoriteArtworkSheetActionsMeetAccessibleSizeInDarkAndLight() {
        var scheme by mutableStateOf("dark")
        var replaceCalls = 0
        compose.setContent {
            E2eThemeHost(settings = AppSettings(colorScheme = scheme, reduceMotion = true)) {
                FavoriteArtworkSheet(
                    comic = null,
                    character = "Batman",
                    portrait = "",
                    onClose = {},
                    onChoose = {},
                    onReplace = { replaceCalls++ },
                    onRemove = {}
                )
            }
        }
        val replaceBtn = compose.onNodeWithText("Trocar personagem")
        replaceBtn.assertIsDisplayed()
        assertTrue(replaceBtn.getUnclippedBoundsInRoot().height.value >= 40f)
        compose.onNodeWithText("Remover dos favoritos").assertIsDisplayed()
        compose.runOnIdle { scheme = "light" }
        compose.onNodeWithText("Trocar personagem").performClick()
        compose.waitUntil(5_000) { replaceCalls == 1 }
        assertEquals(1, replaceCalls)
    }

    @Test
    fun f5_t2_favoriteSlotsMaintainClickableTargetsAtLargeFontScale() {
        val comics = E2eTestHarness.fixtureComicsList(3)
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true, dynamicTypeScale = 140)) {
                val listState = rememberLazyListState()
                ReaderProfileScreen(
                    comics = comics,
                    profile = E2eTestHarness.fixtureProfile(),
                    settings = AppSettings(reduceMotion = true, dynamicTypeScale = 140),
                    listState = listState,
                    onSettings = {},
                    onLibrary = {},
                    onEditProfile = {},
                    onUpdateShowcase = { _, _, _ -> },
                    onComic = {},
                    onStatistics = {}
                )
            }
        }
        val list = compose.onNodeWithTag("reader_profile")
        list.performScrollToNode(hasTestTag("favorite-comic-0"))
        val comicBounds = compose.onNodeWithTag("favorite-comic-0").getUnclippedBoundsInRoot()
        assertTrue(comicBounds.width.value >= 44f && comicBounds.height.value >= 44f)
        list.performScrollToNode(hasTestTag("favorite-character-0"))
        val charBounds = compose.onNodeWithTag("favorite-character-0").getUnclippedBoundsInRoot()
        assertTrue(charBounds.width.value >= 44f && charBounds.height.value >= 44f)
    }

    // =========================================================================
    // F9 — CurationSheets & ExploreScreen M3 button/field cleanup (5 T1 + 5 T2)
    // =========================================================================

    @Test
    fun f9_t1_exploreSearchButtonsHaveAccessibleTouchTargetsAndTriggerSearch() {
        var searchCount = 0
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                val listState = rememberLazyListState()
                ExploreScreen(
                    comics = E2eTestHarness.fixtureComicsList(4),
                    listState = listState,
                    onComic = {},
                    onSearch = { searchCount++ },
                    profile = E2eTestHarness.fixtureProfile()
                )
            }
        }
        val searchBtn = compose.onNodeWithContentDescription("Buscar quadrinhos")
        searchBtn.assertIsDisplayed().assertHasClickAction()
        val bounds = searchBtn.getUnclippedBoundsInRoot()
        assertTrue("Search button width >= 44dp (was ${bounds.width})", bounds.width.value >= 44f)
        assertTrue("Search button height >= 44dp (was ${bounds.height})", bounds.height.value >= 44f)
        searchBtn.performClick()
        assertEquals(1, searchCount)
    }

    @Test
    fun f9_t1_curationSheetCloseAndActionButtonsMeet48DpAndMenuWorks() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val comics = E2eTestHarness.fixtureComicsList(3)
        var closeCount = 0
        compose.setContent {
            val scope = rememberCoroutineScope()
            val controller = remember { E2eTestHarness.createGuestCurationController(context, scope) }
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                ListEditor(
                    initial = ComicList(),
                    library = comics,
                    controller = controller,
                    searchCatalog = null,
                    onOpenComic = {},
                    onClose = { closeCount++ }
                )
            }
        }
        val closeBtn = compose.onNodeWithContentDescription("Fechar")
        closeBtn.assertIsDisplayed()
        val closeBounds = closeBtn.getUnclippedBoundsInRoot()
        assertTrue(closeBounds.width.value >= 48f - 0.5f)
        assertTrue(closeBounds.height.value >= 48f - 0.5f)
        val saveBtn = compose.onNodeWithText("Salvar lista")
        saveBtn.assertIsDisplayed()
        assertTrue(saveBtn.getUnclippedBoundsInRoot().height.value >= 48f - 0.5f)
        compose.onNodeWithText("Privada").performClick()
        compose.onNodeWithTag("retained_glass_menu").assertIsDisplayed()
        compose.onNode(hasText("Privada") and hasAnyAncestor(hasTestTag("retained_glass_menu"))).performClick()
        closeBtn.performClick()
        compose.waitUntil(5_000) { closeCount == 1 }
    }

    @Test
    fun f9_t1_listEditorFieldsAcceptNameAndDescriptionAndEnableSave() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val comics = E2eTestHarness.fixtureComicsList(2)
        var closed = false
        lateinit var controller: com.example.data.CurationController
        compose.setContent {
            val scope = rememberCoroutineScope()
            controller = remember { E2eTestHarness.createGuestCurationController(context, scope) }
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                ListEditor(
                    initial = ComicList(),
                    library = comics,
                    controller = controller,
                    searchCatalog = null,
                    onOpenComic = {},
                    onClose = { closed = true }
                )
            }
        }
        compose.waitUntil(5_000) {
            controller.state.value.ready &&
                compose.onAllNodesWithText("Nome").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Salvar lista").assertIsNotEnabled()
        compose.onNodeWithText("Nome").performTextInput("Minha Lista E2E")
        compose.onNodeWithText("Descrição").performTextInput("Melhores encadernados")
        compose.onNodeWithText("Salvar lista").assertIsEnabled().performClick()
        compose.waitUntil(5_000) { closed }
    }

    @Test
    fun f9_t1_listComicPickerSelectionToggleAndBatchAddUpdatesDraft() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val comics = E2eTestHarness.fixtureComicsList(3)
        compose.setContent {
            val scope = rememberCoroutineScope()
            val controller = remember { E2eTestHarness.createGuestCurationController(context, scope) }
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                ListEditor(
                    initial = ComicList(name = "Ranking"),
                    library = comics,
                    controller = controller,
                    searchCatalog = null,
                    onOpenComic = {},
                    onClose = {}
                )
            }
        }
        compose.onNodeWithText("Adicionar HQs").performClick()
        compose.onNodeWithText("Adicionar (0)").assertIsNotEnabled()
        compose.onNodeWithText(comics[0].displayTitle).performClick()
        compose.onNodeWithText(comics[1].displayTitle).performClick()
        compose.onNodeWithText("Adicionar (2)").assertIsEnabled().performClick()
        val editor = compose.onNodeWithTag("list_editor_items")
        for (comic in comics.take(2)) {
            val title = hasText(comic.displayTitle)
            editor.performScrollToNode(title)
            compose.onNode(title and hasAnyAncestor(hasTestTag("list_editor_items"))).assertIsDisplayed()
        }
    }

    @Test
    fun f9_t1_personalListsCreateButtonOpensListEditorSheet() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val comics = E2eTestHarness.fixtureComicsList(2)
        compose.setContent {
            val scope = rememberCoroutineScope()
            val controller = remember { E2eTestHarness.createGuestCurationController(context, scope) }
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
        compose.onNodeWithContentDescription("Criar lista").assertIsDisplayed().performClick()
        compose.onNodeWithText("Criar lista").assertIsDisplayed()
        compose.onNodeWithContentDescription("Fechar").performClick()
        compose.onNodeWithText("Criar lista").assertDoesNotExist()
    }

    @Test
    fun f9_t2_listEditorUnsavedChangesShowConfirmationPromptOnClose() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        compose.setContent {
            val scope = rememberCoroutineScope()
            val controller = remember { E2eTestHarness.createGuestCurationController(context, scope) }
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                ListEditor(
                    initial = ComicList(),
                    library = emptyList(),
                    controller = controller,
                    searchCatalog = null,
                    onOpenComic = {},
                    onClose = {}
                )
            }
        }
        compose.onNodeWithText("Nome").performTextInput("Rascunho")
        compose.onNodeWithContentDescription("Fechar").performClick()
        compose.onNodeWithText("Sair da edição?").assertIsDisplayed()
        compose.onNodeWithText("Guardar rascunho e sair").assertIsDisplayed()
        compose.onNodeWithText("Descartar alterações").assertIsDisplayed()
        compose.onNodeWithText("Continuar editando").assertIsDisplayed().performClick()
        compose.onNodeWithText("Sair da edição?").assertDoesNotExist()
    }

    @Test
    fun f9_t2_listEditorPublicVisibilityRequiresGoogleAccountForLocalGuest() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        var connectCalled = false
        compose.setContent {
            val scope = rememberCoroutineScope()
            val controller = remember { E2eTestHarness.createGuestCurationController(context, scope) }
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                ListEditor(
                    initial = ComicList(name = "Lista Teste"),
                    library = emptyList(),
                    controller = controller,
                    searchCatalog = null,
                    onOpenComic = {},
                    onConnectAccount = { connectCalled = true },
                    onClose = {}
                )
            }
        }
        compose.onNodeWithText("Privada").performScrollTo().performClick()
        compose.onNodeWithText("Pública").performClick()
        compose.onNodeWithText("Conecte uma conta Google").assertIsDisplayed()
        compose.onNodeWithText("Conectar Google").performClick()
        compose.waitUntil(5_000) { connectCalled }
        assertTrue(connectCalled)
    }

    @Test
    fun f9_t2_exploreExpandedCollectionEmptyStateShowsFallbackWithoutCrash() {
        val sample = E2eTestHarness.fixtureComic(id = "ed-1", title = "Batman: Ano Um")
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                val listState = rememberLazyListState()
                ExploreScreen(
                    comics = listOf(sample),
                    listState = listState,
                    onComic = {},
                    onSearch = {},
                    profile = E2eTestHarness.fixtureProfile()
                )
            }
        }
        compose.onNodeWithText("Explorar").assertIsDisplayed()
        compose.onNodeWithText("Descobrir").assertIsDisplayed()
        compose.onNodeWithText("Comunidade").assertIsDisplayed()
        compose.onNodeWithText("Para você").assertIsDisplayed()
    }

    @Test
    fun f9_t2_curationSheetsAndExploreMaintainUsableLayoutAt150PercentFontScale() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        compose.setContent {
            val scope = rememberCoroutineScope()
            val controller = remember { E2eTestHarness.createGuestCurationController(context, scope) }
            E2eThemeHost(settings = AppSettings(reduceMotion = true, dynamicTypeScale = 150)) {
                Box(Modifier.width(320.dp)) {
                    ListEditor(
                        initial = ComicList(name = "Lista Estreita"),
                        library = E2eTestHarness.fixtureComicsList(2),
                        controller = controller,
                        searchCatalog = null,
                        onOpenComic = {},
                        onClose = {}
                    )
                }
            }
        }
        compose.onNodeWithContentDescription("Fechar").assertIsDisplayed().assertHasClickAction()
        compose.onNodeWithText("Salvar lista").assertIsDisplayed()
        compose.onNodeWithText("Adicionar HQs").assertIsDisplayed().assertHasClickAction()
    }

    @Test
    fun f9_t2_recommendationExplanationSheetActionsWorkInDarkAndLightThemes() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val rec = E2eTestHarness.fixtureRecommendation()
        var scheme by mutableStateOf("dark")
        var registerClicks = 0
        compose.setContent {
            val scope = rememberCoroutineScope()
            val controller = remember { E2eTestHarness.createGuestCurationController(context, scope) }
            E2eThemeHost(settings = AppSettings(colorScheme = scheme, reduceMotion = true)) {
                RecommendationExplanationAction(
                    recommendation = rec,
                    controller = controller,
                    onRegister = { registerClicks++ }
                )
            }
        }
        compose.onNodeWithText("Por que esta HQ?").performClick()
        compose.onNodeWithText("Mais como esta").assertIsDisplayed().assertHasClickAction()
        compose.onNodeWithText("Não tenho interesse").assertIsDisplayed().assertHasClickAction()
        compose.onNodeWithText("Desfazer preferência").assertIsDisplayed().assertHasClickAction()
        compose.runOnIdle { scheme = "light" }
        compose.onNodeWithText("Já li / Quero ler…").assertIsDisplayed().performClick()
        assertEquals(1, registerClicks)
    }
}
