package com.example.e2e

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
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
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.core.app.ApplicationProvider
import com.example.model.AppSettings
import com.example.model.AuthMode
import com.example.model.ComicMoment
import com.example.model.ReadingStatus
import com.example.ui.components.AppleMenuPicker
import com.example.ui.components.BannerCropModal
import com.example.ui.components.CatalogSheetModal
import com.example.ui.components.CropPositionControls
import com.example.ui.components.ExpandedComicCover
import com.example.ui.components.IOSLoadingIndicator
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.ListCoverCropDialog
import com.example.ui.components.LoadingLine
import com.example.ui.components.LoadingSpinner
import com.example.ui.components.OnlineSessionGate
import com.example.ui.components.ProfilePhotoCropModal
import com.example.ui.components.ProgressiveBlurBackdrop
import com.example.ui.components.SegmentOption
import com.example.ui.components.SheetToolbar
import com.example.ui.components.SocialShareCardSheetModal
import com.example.ui.components.SocialShareCardType
import com.example.ui.components.SocialShareRequest
import com.example.ui.components.liquidGlassNavSurface
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BannerArtworkPicker
import com.example.ui.screens.CloudCacheRecoveryScreen
import com.example.ui.screens.CommunityCommentComposer
import com.example.ui.screens.GuestProfilePanel
import com.example.ui.screens.SettingsBackButton
import com.example.ui.screens.SettingsTabScreen
import com.example.ui.screens.StorageSettingsCard
import com.example.ui.screens.WelcomeIntroScreen
import com.example.updates.AppUpdateDialog
import com.example.updates.UpdateDialogAction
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class E2eR3LiquidGlassScreensTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        E2eTestHarness.seedGuestStorage(context, settings = AppSettings(reduceMotion = true))
        E2eTestHarness.setNetworkOnline(context, true)
    }

    // =========================================================================
    // F4 — Unused Kyant0/AndroidLiquidGlass capabilities (5 T1 + 5 T2)
    // =========================================================================

    @Test
    fun f4_t1_adaptiveLuminanceLightAndDarkBackdropKeepsControlsVisible() {
        var bg by mutableStateOf(Color.White)
        var scheme by mutableStateOf("light")
        var clicks = 0
        compose.setContent {
            E2eThemeHost(
                settings = AppSettings(colorScheme = scheme, reduceMotion = true),
                backdropBackground = bg
            ) {
                Box(Modifier.fillMaxSize().background(bg).padding(24.dp)) {
                    SettingsBackButton(onBack = { clicks++ }, label = "Explorar")
                }
            }
        }
        compose.onNodeWithTag("settings_back_button").assertIsDisplayed().performClick()
        compose.runOnIdle {
            bg = Color(0xFF0B0C10)
            scheme = "dark"
        }
        compose.onNodeWithTag("settings_back_button").assertIsDisplayed().performClick()
        assertEquals(2, clicks)
    }

    @Test
    fun f4_t1_progressiveBlurScrollEdgeRendersOverScrollingListWithoutBlockingClicks() {
        val itemsList = (1..20).map { "Item HQ #$it" }
        var clickedItem: String? = null
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                Box(Modifier.fillMaxSize()) {
                    LazyColumn(
                        Modifier.fillMaxSize().testTag("f4_scroll_list"),
                        contentPadding = PaddingValues(top = 64.dp, bottom = 80.dp)
                    ) {
                        items(itemsList) { title ->
                            Text(
                                text = title,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { clickedItem = title }
                                    .padding(16.dp)
                            )
                        }
                    }
                    ProgressiveBlurBackdrop(
                        blurRadius = 20f,
                        tintColor = Color(0xFF000000).copy(alpha = 0.25f),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .height(64.dp)
                            .testTag("f4_progressive_blur")
                    )
                }
            }
        }
        compose.onNodeWithTag("f4_progressive_blur").assertIsDisplayed()
        compose.onNodeWithTag("f4_scroll_list").performScrollToIndex(12)
        compose.onNodeWithText("Item HQ #14").performClick()
        assertEquals("Item HQ #14", clickedItem)
    }

    @Test
    fun f4_t1_liquidGlassDialogConfirmAndDismiss() {
        var confirmed = false
        var dismissed = false
        compose.setContent {
            var showDialog by remember { mutableStateOf(true) }
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                if (showDialog) {
                    AppUpdateDialog(
                        onDismissRequest = { dismissed = true; showDialog = false },
                        containerColor = Color.Unspecified,
                        title = { Text("Atualização Disponível") },
                        text = { Text("Melhorias no acabamento Liquid Glass.") },
                        confirmButton = {
                            UpdateDialogAction(onClick = { confirmed = true; showDialog = false }) {
                                Text("Atualizar")
                            }
                        },
                        dismissButton = {
                            UpdateDialogAction(onClick = { dismissed = true; showDialog = false }) {
                                Text("Depois")
                            }
                        }
                    )
                }
            }
        }
        compose.onNodeWithText("Atualização Disponível").assertIsDisplayed()
        compose.onNodeWithText("Melhorias no acabamento Liquid Glass.").assertIsDisplayed()
        compose.onNodeWithText("Atualizar").assertIsDisplayed().performClick()
        assertTrue(confirmed)
        assertFalse(dismissed)
    }

    @Test
    fun f4_t1_highlightAndSurfaceRenderInBothThemes() {
        var scheme by mutableStateOf("dark")
        compose.setContent {
            E2eThemeHost(settings = AppSettings(colorScheme = scheme, glassIntensity = 1.2f, reduceMotion = true)) {
                Column(Modifier.padding(24.dp)) {
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(80.dp)
                            .testTag("f4_glass_surface")
                    ) {
                        Text("Superfície Liquid Glass", modifier = Modifier.padding(16.dp))
                    }
                    Box(
                        Modifier
                            .padding(top = 12.dp)
                            .fillMaxWidth()
                            .height(48.dp)
                            .liquidGlassNavSurface(RoundedCornerShape(24.dp))
                            .testTag("f4_nav_surface")
                    )
                }
            }
        }
        assertEquals(80f, compose.onNodeWithTag("f4_glass_surface").getUnclippedBoundsInRoot().height.value, 1f)
        assertEquals(48f, compose.onNodeWithTag("f4_nav_surface").getUnclippedBoundsInRoot().height.value, 1f)
        compose.runOnIdle { scheme = "light" }
        compose.onNodeWithText("Superfície Liquid Glass").assertIsDisplayed()
        assertEquals(48f, compose.onNodeWithTag("f4_nav_surface").getUnclippedBoundsInRoot().height.value, 1f)
    }

    @Test
    fun f4_t1_combinedBackdropStacksMenuOverSheetCleanly() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val list = E2eTestHarness.fixtureComicList()
        compose.setContent {
            val scope = rememberCoroutineScope()
            val controller = remember { E2eTestHarness.createGuestCurationController(context, scope, listOf(list)) }
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                com.example.ui.components.ListEditor(
                    initial = list,
                    library = E2eTestHarness.fixtureComicsList(2),
                    controller = controller,
                    searchCatalog = null,
                    onOpenComic = {},
                    onClose = {}
                )
            }
        }
        compose.onNodeWithText("Privada").performScrollTo().performClick()
        compose.onNodeWithTag("retained_glass_menu").assertIsDisplayed()
        compose.onNodeWithText("Privada").performClick()
        compose.onNodeWithTag("retained_glass_menu").assertDoesNotExist()
    }

    @Test
    fun f4_t2_reduceTransparencySwitchesToOpaqueSurfaceWithoutBreakingInteractions() {
        var clicks = 0
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceTransparency = true, reduceMotion = true)) {
                Column(Modifier.padding(20.dp)) {
                    SettingsBackButton(onBack = { clicks++ }, label = "Voltar")
                    AppleMenuPicker(
                        options = listOf(SegmentOption("1", "Um"), SegmentOption("2", "Dois")),
                        value = "1",
                        onChange = { clicks++ }
                    )
                }
            }
        }
        compose.onNodeWithTag("settings_back_button").performClick()
        compose.onNodeWithText("Um").performClick()
        compose.onNodeWithText("Dois").performClick()
        assertEquals(2, clicks)
    }

    @Test
    fun f4_t2_reduceMotionDisablesOvershootAndSettlesImmediately() {
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                AppleMenuPicker(
                    options = listOf(SegmentOption("A", "Alfa"), SegmentOption("B", "Beta")),
                    value = "A",
                    onChange = {}
                )
            }
        }
        compose.onNodeWithText("Alfa").performClick()
        compose.onNodeWithTag("retained_glass_menu").assertIsDisplayed()
        compose.onNodeWithText("Beta").performClick()
        compose.onNodeWithTag("retained_glass_menu").assertDoesNotExist()
    }

    @Test
    fun f4_t2_zeroGlassIntensityClampsSafelyOnCompactPills() {
        compose.setContent {
            E2eThemeHost(
                settings = AppSettings(
                    glassIntensity = 0f,
                    glassBlurIntensity = 0.2f,
                    glassOpacity = 0.2f,
                    reduceMotion = true
                )
            ) {
                SettingsBackButton(onBack = {}, label = "Perfil")
            }
        }
        val bounds = compose.onNodeWithTag("settings_back_button").getUnclippedBoundsInRoot()
        assertTrue(bounds.width.value >= 44f - 0.5f)
        assertTrue(bounds.height.value >= 44f - 0.5f)
    }

    @Test
    fun f4_t2_fontScale150KeepsDialogAndProgressiveBlurReadable() {
        compose.setContent {
            E2eThemeHost(settings = AppSettings(dynamicTypeScale = 150, reduceMotion = true)) {
                Box(Modifier.fillMaxSize()) {
                    ProgressiveBlurBackdrop(
                        tintColor = Color.Black.copy(alpha = 0.2f),
                        modifier = Modifier.fillMaxWidth().height(56.dp)
                    )
                    AppUpdateDialog(
                        onDismissRequest = {},
                        containerColor = Color.Unspecified,
                        title = { Text("Nova Versão") },
                        text = { Text("Texto ampliado em 150% para acessibilidade.") },
                        confirmButton = { UpdateDialogAction(onClick = {}) { Text("Confirmar") } },
                        dismissButton = { UpdateDialogAction(onClick = {}) { Text("Cancelar") } }
                    )
                }
            }
        }
        compose.onNodeWithText("Nova Versão").assertIsDisplayed()
        compose.onNodeWithText("Confirmar").assertIsDisplayed().assertHasClickAction()
        compose.onNodeWithText("Cancelar").assertIsDisplayed().assertHasClickAction()
    }

    @Test
    fun f4_t2_rapidThemeFlipDoesNotCrashGlassSurfaces() {
        var scheme by mutableStateOf("dark")
        compose.setContent {
            E2eThemeHost(settings = AppSettings(colorScheme = scheme, reduceMotion = true)) {
                LiquidGlassSurface(
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth().height(72.dp)
                ) {
                    SettingsBackButton(onBack = {}, label = "Explorar")
                }
            }
        }
        repeat(5) { idx ->
            compose.runOnIdle { scheme = if (idx % 2 == 0) "light" else "dark" }
            compose.onNodeWithTag("settings_back_button").assertIsDisplayed()
        }
    }

    // =========================================================================
    // F10 — R3 Material/Legacy Modals & Pickers (5 T1 + 5 T2)
    // =========================================================================

    @Test
    fun f10_t1_bannerArtworkPickerSwitchesSegmentAndSearches() {
        var closed = false
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                BannerArtworkPicker(
                    initialQuery = "",
                    initialKind = "volume",
                    onClose = { closed = true },
                    onGallery = {},
                    onChoose = {}
                )
            }
        }
        compose.onNodeWithTag("banner_artwork_picker").assertIsDisplayed()
        compose.onNodeWithText("Título da HQ").assertIsDisplayed()
        compose.onNodeWithText("Personagens").performClick()
        compose.onNodeWithText("Nome do personagem").assertIsDisplayed()
        compose.onNodeWithText("Fechar").performClick()
        assertTrue(closed)
    }

    @Test
    fun f10_t1_communityCommentsOpensComposerAndSubmits() {
        var sentBody: String? = null
        var refreshCount = 0
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                CommunityCommentComposer(
                    enabled = true,
                    onRefresh = { refreshCount++ },
                    onSend = { body -> sentBody = body }
                )
            }
        }
        compose.onNodeWithText("Enviar").assertIsNotEnabled()
        compose.onNode(hasContentDescription("Adicione um comentário") and hasSetTextAction())
            .performTextInput("Excelente edição!")
        compose.onNodeWithText("Enviar").assertIsEnabled().performClick()
        compose.waitUntil(5_000) { sentBody == "Excelente edição!" }
        assertEquals(1, refreshCount)
    }

    @Test
    fun f10_t1_cloudCacheRecoveryConfirmAndCancel() {
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                CloudCacheRecoveryScreen(onContinue = {})
            }
        }
        compose.onNodeWithText("Revisar sincronização").assertIsDisplayed()
        compose.onNodeWithText("Preparar recuperação").performClick()
        compose.onNodeWithText("Reconstruir a fila local?").assertIsDisplayed()
        compose.onNodeWithText("Criar cópia e reconstruir").assertIsDisplayed()
        compose.onNodeWithText("Cancelar").performClick()
        compose.onNodeWithText("Reconstruir a fila local?").assertDoesNotExist()
        compose.onNodeWithText("Revisar sincronização").assertIsDisplayed()
    }

    @Test
    fun f10_t1_appUpdateDialogRendersAndActionsMeet48Dp() {
        var confirmClicks = 0
        var dismissClicks = 0
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                AppUpdateDialog(
                    onDismissRequest = { dismissClicks++ },
                    containerColor = Color.Unspecified,
                    title = { Text("Atualizar Quadrinheiro") },
                    text = { Text("Build assinada pronta.") },
                    confirmButton = { UpdateDialogAction(onClick = { confirmClicks++ }) { Text("Atualizar") } },
                    dismissButton = { UpdateDialogAction(onClick = { dismissClicks++ }) { Text("Depois") } }
                )
            }
        }
        val confirm = compose.onNodeWithText("Atualizar")
        val dismiss = compose.onNodeWithText("Depois")
        assertTrue(confirm.getUnclippedBoundsInRoot().height.value >= 48f - 0.5f)
        assertTrue(dismiss.getUnclippedBoundsInRoot().height.value >= 48f - 0.5f)
        confirm.performClick()
        dismiss.performClick()
        assertEquals(1, confirmClicks)
        assertEquals(1, dismissClicks)
    }

    @Test
    fun f10_t1_storageSettingsCardExpandsDetailsAndCopiesDiagnostic() {
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                StorageSettingsCard()
            }
        }
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("Ver detalhes").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("storage_details").performClick()
        compose.onNodeWithTag("copy_storage_diagnostic").assertIsDisplayed().performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("Diagnóstico copiado (sem dados pessoais)").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("clear_recoverable_cache").assertIsDisplayed()
    }

    @Test
    fun f10_t2_bannerArtworkPickerShortQueryDisablesSearchButton() {
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                BannerArtworkPicker(
                    initialQuery = "A",
                    initialKind = "volume",
                    onClose = {},
                    onGallery = {},
                    onChoose = {}
                )
            }
        }
        compose.onNodeWithTag("search_banner_artwork").assertIsNotEnabled()
        compose.onNodeWithText("Abrir galeria").assertIsEnabled()
    }

    @Test
    fun f10_t2_communityCommentFailurePreservesDraftForRetry() {
        val attempts = mutableListOf<String>()
        var refreshCount = 0
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                CommunityCommentComposer(
                    enabled = true,
                    onRefresh = { refreshCount++ },
                    onSend = { body ->
                        attempts += body
                        if (attempts.size == 1) throw IllegalStateException("Falha simulada de rede")
                    }
                )
            }
        }
        val editor = compose.onNode(hasContentDescription("Adicione um comentário") and hasSetTextAction())
        editor.performTextInput("Rascunho preservado")
        compose.onNodeWithText("Enviar").performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("Tentar enviar novamente").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Rascunho preservado").assertIsDisplayed()
        compose.onNodeWithText("Não foi possível enviar. Seu texto foi mantido.").assertIsDisplayed()
        compose.onNodeWithText("Tentar enviar novamente").assertIsEnabled().performClick()
        compose.waitUntil(5_000) { refreshCount == 1 }
        compose.runOnIdle { assertEquals(listOf("Rascunho preservado", "Rascunho preservado"), attempts) }
        compose.onNodeWithText("Rascunho preservado").assertDoesNotExist()
    }

    @Test
    fun f10_t2_cloudCacheRecoveryContinueWithoutRepairCallsCallback() {
        var continued = false
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                CloudCacheRecoveryScreen(onContinue = { continued = true })
            }
        }
        compose.onNodeWithText("Continuar sem reparar").performClick()
        assertTrue(continued)
    }

    @Test
    fun f10_t2_appUpdateDialogLongBodyScrollsWithoutClippingButtons() {
        val longBody = (1..25).joinToString("\n") { "Nota de revisão #$it com detalhes visuais." }
        var clicked = false
        compose.setContent {
            E2eThemeHost(settings = AppSettings(dynamicTypeScale = 140, reduceMotion = true)) {
                AppUpdateDialog(
                    onDismissRequest = {},
                    containerColor = Color.Unspecified,
                    title = { Text("Notas da Versão") },
                    text = { Text(longBody) },
                    confirmButton = { UpdateDialogAction(onClick = { clicked = true }) { Text("Atualizar") } },
                    dismissButton = { UpdateDialogAction(onClick = {}) { Text("Depois") } }
                )
            }
        }
        compose.onNodeWithText("Atualizar").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(clicked)
    }

    @Test
    fun f10_t2_settingsUpdateAnchorPreservedInSettingsRoot() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = QuadrinheiroViewModel(app)
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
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
        compose.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("settings_update_button"))
        compose.onNodeWithTag("settings_update_button").assertIsDisplayed().assertHasClickAction()
    }

    // =========================================================================
    // F11 — R3 Auth, Onboarding, Guest, Crop & Zoom Dialogs/Controls (5 T1 + 5 T2)
    // =========================================================================

    @Test
    fun f11_t1_authScreenTogglesLoginRegisterAndSubmitsEmail() {
        var loggedEmail = ""
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                AuthScreen(
                    isLoading = false,
                    feedbackMessage = null,
                    isFeedbackError = false,
                    initialMode = AuthMode.LOGIN,
                    onClearFeedback = {},
                    onLoginWithEmail = { email, _ -> loggedEmail = email },
                    onRegisterWithEmail = { _, _, _ -> },
                    onLoginWithGoogle = {},
                    onContinueAsGuest = {},
                    onResetPassword = {}
                )
            }
        }
        compose.onNodeWithTag("auth_screen_root").assertIsDisplayed()
        compose.onNodeWithText("Criar conta").performScrollTo().performClick()
        compose.onNodeWithTag("auth_name_field").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("auth_confirm_password_field").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Entrar").performScrollTo().performClick()
        compose.onNodeWithTag("auth_name_field").assertDoesNotExist()
        compose.onNodeWithTag("auth_email_field").performScrollTo().performTextInput("leitor@quadrinheiro.com")
        compose.onNodeWithTag("auth_password_field").performScrollTo().performTextInput("segredo123")
        compose.onNodeWithTag("auth_primary_button").performScrollTo().performClick()
        assertEquals("leitor@quadrinheiro.com", loggedEmail)
    }

    @Test
    fun f11_t1_welcomeIntroTwoStageTransitionAndContinue() {
        var continued = false
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                WelcomeIntroScreen(onContinue = { continued = true })
            }
        }
        compose.onNodeWithTag("welcome_intro_root").assertIsDisplayed()
        compose.onNodeWithTag("welcome_start_button").performClick()
        compose.onNodeWithText("Sua biblioteca").assertIsDisplayed()
        compose.onNodeWithText("Descobertas e sequências").assertIsDisplayed()
        compose.onNodeWithText("Histórico de leitura").assertIsDisplayed()
        compose.onNodeWithText("Conta e sincronização").assertIsDisplayed()
        compose.onNodeWithTag("welcome_primary_button").performClick()
        assertTrue(continued)
    }

    @Test
    fun f11_t1_expandedComicCoverOpensZoomsAndCloses() {
        var closed = false
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                ExpandedComicCover(
                    url = "",
                    title = "Capa Ampliada Teste",
                    inPlace = true,
                    onClose = { closed = true }
                )
            }
        }
        compose.onNodeWithText("Ajustar ampliação").assertDoesNotExist()
        compose.onNodeWithContentDescription("Zoom da capa").assertDoesNotExist()
        val coverNode = compose.onNodeWithContentDescription("Capa Ampliada Teste")
        compose.runOnIdle {
            coverNode.fetchSemanticsNode().config[SemanticsActions.CustomActions]
                .first { it.label == "Ampliar capa" }
                .action()
        }
        coverNode.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Ampliação de 150%"))
        compose.onNodeWithContentDescription("Fechar capa").performClick()
        compose.waitUntil(5_000) { closed }
    }

    @Test
    fun f11_t1_bannerAndProfilePhotoCropModalsConfirmDataUrls() {
        val bmp = E2eTestHarness.createTestBitmap(240, 120)
        var bannerResult = ""
        var avatarResult = ""
        var showAvatar by mutableStateOf(false)
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                if (!showAvatar) {
                    BannerCropModal(
                        bitmap = bmp,
                        onDismiss = {},
                        onConfirm = { bannerResult = it }
                    )
                } else {
                    ProfilePhotoCropModal(
                        bitmap = bmp,
                        onDismiss = {},
                        onConfirmCrop = { avatarResult = it }
                    )
                }
            }
        }
        compose.onNodeWithTag("banner_crop").assertIsDisplayed()
        compose.onNodeWithContentDescription("Zoom do banner").assertIsDisplayed()
        compose.onNodeWithTag("confirm_crop_banner_button").performScrollTo().performClick()
        compose.waitUntil(5_000) { bannerResult.startsWith("data:image/jpeg;base64,") }

        compose.runOnIdle { showAvatar = true }
        compose.onNodeWithTag("avatar_zoom_slider").assertIsDisplayed()
        compose.onNodeWithTag("reset_crop_avatar_button").assertIsDisplayed()
        compose.onNodeWithTag("confirm_crop_avatar_button").performClick()
        compose.waitUntil(5_000) { avatarResult.startsWith("data:image/jpeg;base64,") }
    }

    @Test
    fun f11_t1_listCoverCropDialogAdjustsAndApplies() {
        val list = E2eTestHarness.fixtureComicList()
        var applied = false
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                ListCoverCropDialog(
                    initial = list,
                    onApply = { applied = true },
                    onBack = {}
                )
            }
        }
        compose.onNodeWithText("Ajustar capa").assertIsDisplayed()
        compose.onNodeWithContentDescription("Zoom da capa").assertDoesNotExist()
        compose.onNodeWithText("Centralizar").performClick()
        compose.onNodeWithText("Usar capa").performClick()
        compose.waitUntil(5_000) { applied }
    }

    @Test
    fun f11_t2_authScreenPasswordVisibilityAndLinkingMode() {
        var dismissed = false
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                AuthScreen(
                    isLoading = false,
                    feedbackMessage = null,
                    isFeedbackError = false,
                    isLinkingFromGuest = true,
                    onClearFeedback = {},
                    onLoginWithEmail = { _, _ -> },
                    onRegisterWithEmail = { _, _, _ -> },
                    onLoginWithGoogle = {},
                    onContinueAsGuest = {},
                    onResetPassword = {},
                    onDismissModal = { dismissed = true }
                )
            }
        }
        compose.onNodeWithTag("auth_guest_button").assertDoesNotExist()
        val toggle = compose.onNodeWithTag("auth_toggle_password_visibility")
        toggle.performScrollTo()
        toggle.assertContentDescriptionEquals("Mostrar senha")
        toggle.performClick()
        toggle.assertContentDescriptionEquals("Ocultar senha")
        compose.onNodeWithTag("auth_close_modal_button").performScrollTo().performClick()
        assertTrue(dismissed)
    }

    @Test
    fun f11_t2_welcomeIntroBackHandlerReturnsFromFeaturesToHero() {
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                WelcomeIntroScreen(onContinue = {})
            }
        }
        compose.onNodeWithTag("welcome_start_button").performClick()
        compose.onNodeWithTag("welcome_primary_button").assertIsDisplayed()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithTag("welcome_start_button").assertIsDisplayed()
    }

    @Test
    fun f11_t2_onlineSessionGateBlocksContentWhenOffline() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        E2eTestHarness.setNetworkOnline(context, false)
        compose.setContent {
            OnlineSessionGate {
                Text("Conteúdo Protegido")
            }
        }
        compose.onNodeWithText("Sem conexão").assertIsDisplayed()
        compose.onNodeWithText("Conecte-se à internet para usar o Quadrinheiro.").assertIsDisplayed()
        compose.onNodeWithText("Conteúdo Protegido").assertDoesNotExist()
    }

    @Test
    fun f11_t2_cropPositionControlsHideWhenLimitZeroAndAppearWhenZoomed() {
        var limit by mutableStateOf(Offset.Zero)
        var currentOffset by mutableStateOf(Offset.Zero)
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                CropPositionControls(
                    offset = currentOffset,
                    limit = limit,
                    onChange = { currentOffset = it },
                    labelColor = Color.White
                )
            }
        }
        compose.onNodeWithContentDescription("Posição horizontal").assertDoesNotExist()
        compose.onNodeWithContentDescription("Posição vertical").assertDoesNotExist()
        compose.runOnIdle { limit = Offset(100f, 100f) }
        compose.onNodeWithContentDescription("Posição horizontal").assertIsDisplayed()
        compose.onNodeWithContentDescription("Posição vertical").assertIsDisplayed()
    }

    @Test
    fun f11_t2_guestProfilePanelTriggersLoginRegisterLogoutAndBack() {
        var action = ""
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                GuestProfilePanel(
                    onBack = { action = "back" },
                    onLogin = { action = "login" },
                    onRegister = { action = "register" },
                    onLogout = { action = "logout" }
                )
            }
        }
        compose.onNodeWithText("Convidado").assertIsDisplayed()
        compose.onNodeWithText("Entrar").performClick()
        assertEquals("login", action)
        compose.onNodeWithText("Criar conta").performClick()
        assertEquals("register", action)
        compose.onNodeWithText("Sair do Modo Convidado").performClick()
        assertEquals("logout", action)
        compose.onNodeWithTag("settings_back_button").performClick()
        assertEquals("back", action)
    }

    // =========================================================================
    // F12 — R3 Remaining Polish: Toolbars, Share Sheet, Loading, Settings (5 T1 + 5 T2)
    // =========================================================================

    @Test
    fun f12_t1_sheetToolbarTargetsAre48dpAndTriggerCallbacks() {
        var closed = 0
        var shared = 0
        var saved = 0
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                SheetToolbar(
                    title = "Editar HQ",
                    closeTag = "f12_close",
                    shareTag = "f12_share",
                    onClose = { closed++ },
                    onShare = { shared++ },
                    onSave = { saved++ },
                    expandLabel = "Expandir painel",
                    onToggleExpand = {}
                )
            }
        }
        listOf("f12_close", "f12_share", "modal_header_save_button").forEach { tag ->
            val bounds = compose.onNodeWithTag(tag).getUnclippedBoundsInRoot()
            assertTrue("$tag width >= 48dp (${bounds.width})", bounds.width.value >= 48f - 0.5f)
            assertTrue("$tag height >= 48dp (${bounds.height})", bounds.height.value >= 48f - 0.5f)
            compose.onNodeWithTag(tag).performClick()
        }
        assertEquals(1, closed)
        assertEquals(1, shared)
        assertEquals(1, saved)
    }

    @Test
    fun f12_t1_socialShareSheetSwitchesCardTypesAndGoalPeriods() {
        val comic = E2eTestHarness.fixtureComic(
            moments = listOf(ComicMoment("m1", 32, "⚡ Momento Épico", "Grande cena"))
        )
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                SocialShareCardSheetModal(
                    request = SocialShareRequest(SocialShareCardType.COMPLETED_READING, comic),
                    allComics = listOf(comic),
                    profile = E2eTestHarness.fixtureProfile(),
                    appSettings = AppSettings(reduceMotion = true),
                    onShowToast = {},
                    onDismiss = {}
                )
            }
        }
        compose.onNodeWithTag("social_share_sheet").assertIsDisplayed()
        compose.onNodeWithTag("social_share_card_preview_canvas").assertIsDisplayed()
        compose.onNodeWithText("Momento").performClick()
        compose.onNodeWithTag("social_share_card_preview_canvas").assertIsDisplayed()
        compose.onNodeWithText("Metas").performClick()
        compose.onNodeWithText("Meta anual").assertIsDisplayed()
        compose.onNodeWithText("Resumo do mês").assertIsDisplayed().performClick()
        compose.onNodeWithTag("social_share_card_preview_canvas").assertIsDisplayed()
    }

    @Test
    fun f12_t1_loadingIndicatorsExposePoliteLiveRegionSemantics() {
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = false)) {
                Column {
                    LoadingLine(Modifier.testTag("f12_line"))
                    LoadingSpinner(Modifier.testTag("f12_spinner"))
                    IOSLoadingIndicator(Modifier.testTag("f12_ios"))
                }
            }
        }
        compose.onNodeWithTag("f12_line")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Carregando"))
        compose.onNodeWithTag("f12_spinner")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Carregando"))
        compose.onNodeWithTag("f12_ios")
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo))
    }

    @Test
    fun f12_t1_settingsClearAllConfirmationShowsAndCancelsCleanly() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val comics = E2eTestHarness.fixtureComicsList(4)
        E2eTestHarness.seedGuestStorage(app, comics = comics, settings = AppSettings(reduceMotion = true))
        val vm = QuadrinheiroViewModel(app)
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                val listState = rememberLazyListState()
                SettingsTabScreen(
                    viewModel = vm,
                    comics = comics,
                    profile = E2eTestHarness.fixtureProfile(),
                    appSettings = AppSettings(reduceMotion = true),
                    settingsSubPage = "backupConfig",
                    settingsParentPage = null,
                    apiDiagnostics = null,
                    isTestingApis = false,
                    listState = listState,
                    onOpenSidebar = {},
                    onQuickRegister = {}
                )
            }
        }
        compose.onNodeWithTag("settings_list").performScrollToNode(hasText("Limpar todo o acervo"))
        compose.onNodeWithText("Limpar todo o acervo").performClick()
        compose.onNodeWithText("Apagar tudo").assertIsDisplayed()
        compose.onNodeWithText("Cancelar").assertIsDisplayed().performClick()
        compose.onNodeWithText("Apagar tudo").assertDoesNotExist()
        assertEquals(4, vm.comics.value.size)
    }

    @Test
    fun f12_t1_catalogModalMomentsAndBottomActionsAccessible() {
        val comic = E2eTestHarness.fixtureComic(
            moments = listOf(ComicMoment("m1", 52, "⚡ Momento Épico", "Cena memorável"))
        )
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
                    onDismiss = {}
                )
            }
        }
        val editorList = compose.onNodeWithTag("editor_list")
        editorList.performScrollToNode(hasContentDescription("Compartilhar Momento"))
        compose.onNodeWithContentDescription("Compartilhar Momento").assertIsDisplayed()
        editorList.performScrollToNode(hasContentDescription("Remover momento"))
        compose.onNodeWithContentDescription("Remover momento").assertIsDisplayed()
        editorList.performScrollToNode(hasText("Salvar"))
        compose.onNodeWithText("Salvar").assertIsDisplayed().assertHasClickAction()
        editorList.performScrollToNode(hasText("Excluir da biblioteca"))
        compose.onNodeWithText("Excluir da biblioteca").assertIsDisplayed().assertHasClickAction()
    }

    @Test
    fun f12_t2_loadingIndicatorsDegradeCleanlyUnderReducedMotion() {
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                Column {
                    LoadingLine(Modifier.testTag("f12_line_rm"))
                    LoadingSpinner(Modifier.testTag("f12_spinner_rm"))
                }
            }
        }
        compose.onNodeWithText("Carregando…").assertIsDisplayed()
        compose.onNodeWithTag("f12_spinner_rm").assertIsDisplayed()
    }

    @Test
    fun f12_t2_socialShareSheetClosesViaButton() {
        var dismissCount = 0
        val comic = E2eTestHarness.fixtureComic()
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                SocialShareCardSheetModal(
                    request = SocialShareRequest(SocialShareCardType.COMPLETED_READING, comic),
                    allComics = listOf(comic),
                    profile = E2eTestHarness.fixtureProfile(),
                    appSettings = AppSettings(reduceMotion = true),
                    onShowToast = {},
                    onDismiss = { dismissCount++ }
                )
            }
        }
        compose.onNodeWithTag("social_share_close_button").performClick()
        compose.waitUntil(5_000) { dismissCount == 1 }
        assertEquals(1, dismissCount)
    }

    @Test
    fun f12_t2_sheetToolbarAccessibilityCustomActionTogglesExpand() {
        var toggleCount = 0
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                SheetToolbar(
                    title = "Título do Painel",
                    closeTag = "c",
                    shareTag = "s",
                    onClose = {},
                    onShare = {},
                    onSave = null,
                    expandLabel = "Expandir painel",
                    onToggleExpand = { toggleCount++ }
                )
            }
        }
        compose.runOnIdle {
            compose.onNodeWithText("Título do Painel").fetchSemanticsNode().config[SemanticsActions.CustomActions]
                .first { it.label == "Expandir painel" }
                .action()
        }
        assertEquals(1, toggleCount)
    }

    @Test
    fun f12_t2_socialShareMomentTabKeepsPreviewCanvasStable() {
        val comic = E2eTestHarness.fixtureComic(
            moments = listOf(ComicMoment("m1", 88, "💬 Frase Marcante", "Texto de teste"))
        )
        compose.setContent {
            E2eThemeHost(settings = AppSettings(reduceMotion = true)) {
                SocialShareCardSheetModal(
                    request = SocialShareRequest(SocialShareCardType.EPIC_MOMENT, comic, "m1"),
                    allComics = listOf(comic),
                    profile = E2eTestHarness.fixtureProfile(),
                    appSettings = AppSettings(reduceMotion = true),
                    onShowToast = {},
                    onDismiss = {}
                )
            }
        }
        compose.onNodeWithTag("social_share_card_preview_canvas").assertIsDisplayed()
        compose.onNodeWithTag("social_share_save_gallery_button").assertIsDisplayed()
        compose.onNodeWithTag("social_share_dispatch_button").assertIsDisplayed()
    }

    @Test
    fun f12_t2_settingsCardRemainsUsableAtLargeFontScaleAndNarrowWidth() {
        compose.setContent {
            E2eThemeHost(settings = AppSettings(dynamicTypeScale = 140, reduceMotion = true)) {
                Box(Modifier.width(320.dp)) {
                    StorageSettingsCard()
                }
            }
        }
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("Ver detalhes").fetchSemanticsNodes().isNotEmpty()
        }
        val details = compose.onNodeWithTag("storage_details")
        assertTrue(details.getUnclippedBoundsInRoot().height.value >= 44f - 0.5f)
        val clear = compose.onNodeWithTag("clear_recoverable_cache")
        assertTrue(clear.getUnclippedBoundsInRoot().height.value >= 44f - 0.5f)
    }
}
