package com.example.e2e

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.semantics.SemanticsActions
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.espresso.Espresso.pressBack
import androidx.test.platform.app.InstrumentationRegistry
import com.example.MainActivity
import com.example.data.ComicList
import com.example.data.BannerArtwork
import com.example.data.ListComic
import com.example.data.SafeStorage
import com.example.model.AppSettings
import com.example.model.AuthMode
import com.example.model.ComicEntry
import com.example.model.ReadingStatus
import com.example.model.UserProfile
import com.example.ui.components.BannerCropModal
import com.example.ui.components.ExpandedComicCover
import com.example.ui.components.ListCoverCropDialog
import com.example.ui.components.ProfilePhotoCropModal
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BannerArtworkPicker
import com.example.ui.screens.CloudCacheRecoveryScreen
import com.example.ui.screens.CommunityScreen
import com.example.ui.screens.WelcomeIntroScreen
import com.example.ui.theme.LocalIOS27Theme
import com.example.updates.AppUpdateDialog
import com.example.updates.UpdateDialogAction
import com.example.viewmodel.QuadrinheiroViewModel
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * R3 Tier 4 Isolated Composable & Visual Capture Suite (F4, F10, F11, F12).
 * Mounts every target screen/dialog inside QuadrinheiroTheme + rememberLayerBackdrop() +
 * LocalLiquidGlassBackdrop + LocalLiquidGlassMenuHost and captures SurfaceFlinger PNGs.
 *
 * Visibility / Gate notes:
 * - CommunityComments is `private fun` in CommunityScreen.kt:178; exercised via CommunityScreen
 *   with a seeded local non-guest AuthSession + local rated ComicEntry.
 * - OnlineSessionGate is driven by live ConnectivityManager; offline capture requires OS radio toggle.
 */
@RunWith(AndroidJUnit4::class)
class E2ER3AdaptedScreensAndDialogsTest {

    @get:Rule
    val compose = createComposeRule()

    private fun testArtworkBitmap(width: Int = 600, height: Int = 400): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                0xFF0A84FF.toInt(), 0xFF5E5CE6.toInt(), Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        val circle = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x88FFFFFF.toInt() }
        canvas.drawCircle(width / 2f, height / 2f, minOf(width, height) * 0.28f, circle)
        return bmp
    }

    @Test
    fun r3_welcomeIntro_stage1AndStage2() {
        var continued = false
        compose.setContent {
            LiquidGlassTestShell(AppSettings(colorScheme = "dark", reduceMotion = false), captureContent = false) {
                WelcomeIntroScreen(onContinue = { continued = true })
            }
        }
        compose.onNodeWithTag("welcome_start_button").assertIsDisplayed()
        val root = compose.onNodeWithTag("welcome_intro_root")
        val introduction = compose.onNodeWithText("Sua biblioteca definitiva de quadrinhos")
        ScreenshotCapture.captureVerified(compose, "r3_welcome_intro_stage1", root, introduction, "dark")

        compose.onNodeWithTag("welcome_start_button").performClick()
        compose.onNodeWithTag("welcome_primary_button").assertIsDisplayed()
        compose.onNodeWithText("Sua biblioteca").assertIsDisplayed()
        ScreenshotCapture.captureVerified(compose, "r3_welcome_intro_stage2", root, compose.onNodeWithText("Sua biblioteca"), "dark")

        pressBack()
        introduction.assertIsDisplayed()
        compose.onNodeWithTag("welcome_start_button").performClick()

        compose.onNodeWithTag("welcome_primary_button").performClick()
        compose.runOnIdle { assertTrue(continued) }
    }

    @Test
    fun r3_authScreen_loginDarkLightAndRegister() {
        var dark by mutableStateOf(true)
        compose.setContent {
            LiquidGlassTestShell(
                AppSettings(colorScheme = if (dark) "dark" else "light", reduceMotion = false),
                captureContent = false
            ) {
                AuthFixture()
            }
        }
        val authRoot = compose.onNodeWithTag("auth_screen_root").assertIsDisplayed()
        val primary = compose.onNodeWithTag("auth_primary_button")
        val primaryLabel = compose.onNodeWithText("Entrar na coleção", useUnmergedTree = true)
        primary.performScrollTo()
        ScreenshotCapture.captureVerified(compose, "r3_auth_screen_login_dark", authRoot, primaryLabel, "dark")
        assertPrimaryContrast(primary, isLight = false)
        val darkLuminance = authRoot.captureToImage().toPixelMap()[12, 96].luminance()

        compose.runOnIdle { dark = false }
        primary.performScrollTo()
        ScreenshotCapture.captureVerified(compose, "r3_auth_screen_login_light", authRoot, primaryLabel, "light")
        assertPrimaryContrast(primary, isLight = true)
        val lightLuminance = authRoot.captureToImage().toPixelMap()[12, 96].luminance()
        assertTrue("Tema claro deve clarear o fundo do formulário", lightLuminance > darkLuminance + 0.3f)

        compose.runOnIdle { dark = true }
        compose.onNodeWithText("Criar conta").performClick()
        compose.onNodeWithTag("auth_name_field").assertIsDisplayed()
        compose.onNodeWithTag("auth_confirm_password_field").assertIsDisplayed()
        ScreenshotCapture.captureVerified(compose, "r3_auth_screen_register", authRoot, compose.onNodeWithTag("auth_name_field"), "dark")
    }

    @Test fun r9_authStartsInLightTheme() = verifyAuthLaunch("light")
    @Test fun r9_authStartsInDarkTheme() = verifyAuthLaunch("dark")

    private fun verifyAuthLaunch(theme: String) {
        compose.setContent {
            LiquidGlassTestShell(AppSettings(colorScheme = theme, reduceMotion = false), captureContent = false) {
                AuthFixture()
            }
        }
        val root = compose.onNodeWithTag("auth_screen_root")
        val button = compose.onNodeWithTag("auth_primary_button")
        val label = compose.onNodeWithText("Entrar na coleção", useUnmergedTree = true)
        button.performScrollTo()
        ScreenshotCapture.captureVerified(compose, "r9_auth_launch_$theme", root, label, theme)
        assertPrimaryContrast(button, isLight = theme == "light")

        val email = compose.onNodeWithTag("auth_email_field")
        email.performScrollTo().performSemanticsAction(SemanticsActions.SetText) {
            it(androidx.compose.ui.text.AnnotatedString("endereco-invalido"))
        }
        button.performScrollTo()
        ScreenshotCapture.captureVerified(compose, "r9_auth_filled_$theme", root, label, theme)
        assertPrimaryContrast(button, isLight = theme == "light")
        button.performClick()
        compose.onNodeWithText("Digite um endereço de e-mail válido (ex: nome@dominio.com).")
            .performScrollTo().assertIsDisplayed()
    }

    @Composable
    private fun AuthFixture() {
        AuthScreen(isLoading = false, feedbackMessage = null, isFeedbackError = false,
            initialMode = AuthMode.LOGIN, onClearFeedback = {}, onLoginWithEmail = { _, _ -> },
            onRegisterWithEmail = { _, _, _ -> }, onLoginWithGoogle = {}, onContinueAsGuest = {}, onResetPassword = {})
    }

    private fun assertPrimaryContrast(button: SemanticsNodeInteraction, isLight: Boolean) {
        val pixels = button.captureToImage().toPixelMap()
        val center = pixels.height / 2
        val surfaceX = pixels.width / 8
        val surface = pixels[surfaceX, center].luminance()
        var ink = surface
        var inkX = 0
        var inkY = 0
        for (y in pixels.height / 3 until pixels.height * 2 / 3) {
            for (x in pixels.width / 4 until pixels.width * 3 / 4) {
                val value = pixels[x, y].luminance()
                if ((isLight && value > ink) || (!isLight && value < ink)) {
                    ink = value
                    inkX = x
                    inkY = y
                }
            }
        }
        val ratio = (maxOf(ink, surface) + .05f) / (minOf(ink, surface) + .05f)
        android.util.Log.i("E2EScreenshot", "Auth button isLight=$isLight contrast=$ratio ink=($inkX,$inkY) surface=($surfaceX,$center) within button")
        assertTrue("Auth primary action contrast at least 4.5:1, actual=$ratio, light=$isLight", ratio >= 4.5f)
    }

    @Test
    fun r8_authProgressStaysOnTheProviderAction() {
        var loading by mutableStateOf(false)
        val requests = mutableListOf<String>()
        compose.setContent {
            LiquidGlassTestShell(AppSettings(colorScheme = "dark", reduceMotion = true), captureContent = false) {
                AuthScreen(
                    isLoading = loading,
                    feedbackMessage = null,
                    isFeedbackError = false,
                    initialMode = AuthMode.LOGIN,
                    onClearFeedback = {},
                    onLoginWithEmail = { _, _ -> },
                    onRegisterWithEmail = { _, _, _ -> },
                    onLoginWithGoogle = { loading = true },
                    onContinueAsGuest = {},
                    onResetPassword = { requests.add(it); loading = true }
                )
            }
        }
        compose.onNodeWithContentDescription("Continuar com Google").performClick()
        compose.onNodeWithContentDescription("Conectando com Google").assertIsDisplayed().assertIsNotEnabled()
        compose.onNodeWithText("Entrar na coleção").assertIsDisplayed().assertIsNotEnabled()
        ScreenshotCapture.capture(compose, "entrada-progresso-provedor", settleMs = 300)
        compose.runOnIdle { loading = false }
        compose.onNodeWithContentDescription("Continuar com Google").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Esqueci minha senha").performScrollTo().performClick()
        compose.onNodeWithText("Informe seu endereço de e-mail.").performScrollTo().assertIsDisplayed()
        compose.runOnIdle { assertTrue(requests.isEmpty()) }
        compose.onNodeWithTag("auth_email_field").performScrollTo().performTextInput("leitor@example.org")
        compose.onNodeWithText("Esqueci minha senha").performScrollTo().performClick()
        compose.runOnIdle { assertTrue(requests == listOf("leitor@example.org")) }
        compose.onNodeWithText("Enviando link…").assertIsDisplayed().assertIsNotEnabled()
        compose.onNodeWithContentDescription("Continuar com Google").performScrollTo().assertIsDisplayed().assertIsNotEnabled()
        ScreenshotCapture.capture(compose, "entrada-progresso-recuperacao", settleMs = 300)
    }

    @Test
    fun r3_bannerArtworkPicker_rendersAndCaptures() {
        val deferred = kotlinx.coroutines.CompletableDeferred<List<BannerArtwork>>()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val source = java.io.File(context.cacheDir, "e2e-panorama.png")
        val image = testArtworkBitmap(600, 200)
        source.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        image.recycle()
        compose.setContent {
            LiquidGlassTestShell(AppSettings(colorScheme = "dark", reduceMotion = false), captureContent = false) {
                BannerArtworkPicker(
                    initialQuery = "Batman",
                    initialKind = "volume",
                    onClose = {},
                    onGallery = {},
                    onChoose = {},
                    searchArtwork = { _, _, _ -> deferred.await() }
                )
            }
        }
        compose.onNodeWithTag("banner_artwork_picker").assertIsDisplayed()
        compose.onNodeWithText("Escolher banner").assertIsDisplayed()
        compose.onNodeWithText("Buscando artes…").assertIsDisplayed()
        ScreenshotCapture.capture(compose, "r9_banner_loading", settleMs = 450L)
        deferred.complete(listOf(BannerArtwork(source.toURI().toString(), 600, 200, "Arte de Batman para teste")))
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Arte de Batman para teste").fetchSemanticsNodes().isNotEmpty() }
        ScreenshotCapture.capture(compose, "r3_banner_artwork_picker", settleMs = 450L)
    }

    @Test
    fun r9_bannerExplainsShortQueryAndSupportsRetry() {
        var requests = 0
        compose.setContent {
            LiquidGlassTestShell(AppSettings(colorScheme = "dark", reduceMotion = true), captureContent = false) {
                BannerArtworkPicker(initialQuery = "B", initialKind = "volume", onClose = {}, onGallery = {}, onChoose = {},
                    searchArtwork = { _, _, _ ->
                        requests++
                        if (requests == 1) throw com.example.data.BannerSearchException(com.example.data.BannerErrorKind.NETWORK_ERROR, "fixture")
                        emptyList()
                    })
            }
        }
        compose.onNodeWithText("Digite pelo menos duas letras para buscar artes.").performScrollTo().assertIsDisplayed()
        ScreenshotCapture.capture(compose, "r9_banner_short_query", settleMs = 250L)
        compose.onNode(hasSetTextAction()).performSemanticsAction(SemanticsActions.SetText) { setText ->
            setText(androidx.compose.ui.text.AnnotatedString("Batman"))
        }
        val retry = compose.onNodeWithTag("retry_banner_artwork")
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("retry_banner_artwork")).fetchSemanticsNodes().isNotEmpty() }
        retry.performScrollTo().assertIsDisplayed()
        ScreenshotCapture.capture(compose, "r9_banner_retry", settleMs = 250L)
        retry.performClick()
        val emptyText = "Nenhuma arte horizontal encontrada. Tente outra HQ ou personagem."
        compose.waitUntil(5_000) { compose.onAllNodesWithText(emptyText).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(emptyText).assertIsDisplayed()
        assertTrue(requests == 2)
        ScreenshotCapture.capture(compose, "r9_banner_empty", settleMs = 250L)
    }

    @Test
    fun r3_communityCommentsSheet_opensFromCommunityPost() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val storage = SafeStorage(context)
        val covers = E2EFixtures.ensureLocalCovers(context)
        val ratedComic = E2EFixtures.sampleComics(covers).first()
        val profile = E2EFixtures.defaultProfile()

        storage.saveAuthSession(
            UserProfile(
                uid = "e2e_comm_user",
                displayName = profile.name,
                email = "e2e@quadrinheiro.test",
                isGuest = false,
                provider = "email"
            )
        )
        try {
            compose.setContent {
                LiquidGlassTestShell(AppSettings(colorScheme = "dark", reduceMotion = false)) {
                    CommunityScreen(
                        comics = listOf(ratedComic),
                        profile = profile,
                        onLogin = {}
                    )
                }
            }
            compose.waitUntil(5000) {
                compose.onAllNodesWithText("Comentários").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onAllNodesWithText("Comentários")[0].performClick()
            compose.waitUntil(5000) {
                compose.onAllNodesWithText("Ainda não há comentários.").fetchSemanticsNodes().isNotEmpty() ||
                    compose.onAllNodesWithText("Enviar").fetchSemanticsNodes().isNotEmpty()
            }
            ScreenshotCapture.capture(compose, "r3_community_comments_sheet", settleMs = 550L)
        } finally {
            storage.clearAuthSession()
        }
    }

    @Test
    fun r3_cloudCacheRecovery_screenAndConfirmationDialog() {
        compose.setContent {
            LiquidGlassTestShell(AppSettings(colorScheme = "dark", reduceMotion = false)) {
                CloudCacheRecoveryScreen(onContinue = {})
            }
        }
        compose.onNodeWithText("Revisar sincronização").assertIsDisplayed()
        ScreenshotCapture.capture(compose, "r3_cloud_cache_recovery", settleMs = 500L)

        compose.onNodeWithText("Preparar recuperação").performClick()
        compose.onNodeWithText("Reconstruir a fila local?").assertIsDisplayed()
        ScreenshotCapture.capture(compose, "r3_cloud_cache_recovery_dialog", settleMs = 500L)

        compose.onNodeWithText("Cancelar").performClick()
        compose.onNodeWithText("Revisar sincronização").assertIsDisplayed()
    }

    @Test
    fun r3_appUpdateDialog_darkAndLight() {
        var dark by mutableStateOf(true)
        var confirmed = 0
        compose.setContent {
            LiquidGlassTestShell(
                AppSettings(colorScheme = if (dark) "dark" else "light", reduceMotion = false)
            ) {
                AppUpdateDialog(
                    onDismissRequest = {},
                    containerColor = LocalIOS27Theme.current.bgSecondary,
                    title = { Text("Atualização disponível") },
                    text = { Text("Nova versão com melhorias de Liquid Glass pronta para instalar.") },
                    confirmButton = {
                        UpdateDialogAction(onClick = { confirmed++ }) { Text("Atualizar") }
                    },
                    dismissButton = {
                        UpdateDialogAction(onClick = {}) { Text("Depois") }
                    }
                )
            }
        }
        compose.onNodeWithText("Atualizar").assertIsDisplayed()
        ScreenshotCapture.capture(compose, "r3_app_update_dialog_dark", settleMs = 550L)

        dark = false
        compose.waitForIdle()
        ScreenshotCapture.capture(compose, "r3_app_update_dialog_light", settleMs = 550L)

        compose.onNodeWithText("Atualizar").performClick()
        compose.runOnIdle { assertTrue(confirmed == 1) }
    }

    @Test
    fun r3_expandedComicCover_rendersAndCloses() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val cover = E2EFixtures.ensureLocalCovers(context)["batman_ano_um"].orEmpty()
        var closed = false
        compose.setContent {
            LiquidGlassTestShell(AppSettings(colorScheme = "dark", reduceMotion = false)) {
                ExpandedComicCover(
                    url = cover,
                    title = "Batman: Ano Um",
                    inPlace = true,
                    onClose = { closed = true }
                )
            }
        }
        compose.onNodeWithContentDescription("Fechar capa").assertIsDisplayed()
        ScreenshotCapture.capture(compose, "r3_expanded_comic_cover", settleMs = 550L)
        compose.onNodeWithContentDescription("Fechar capa").performClick()
        compose.waitUntil(3000) { closed }
        assertTrue(closed)
    }

    @Test
    fun r3_cropModals_bannerAvatarAndListCover() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val covers = E2EFixtures.ensureLocalCovers(context)
        val bitmap = testArtworkBitmap()
        val comic = E2EFixtures.sampleComics(covers).first()
        val comicList = ComicList(
            id = "33333333-3333-4333-8333-333333333333",
            name = "Lista Teste",
            items = listOf(ListComic.from(comic)),
            coverKey = ListComic.from(comic).key
        )

        var step by mutableStateOf(0)
        var bannerCrop: String? by mutableStateOf(null)
        var avatarCrop: String? by mutableStateOf(null)
        var cover: ComicList? by mutableStateOf(null)
        try {
            compose.setContent {
                LiquidGlassTestShell(AppSettings(colorScheme = "dark", reduceMotion = false), captureContent = false) {
                    when (step) {
                        0 -> BannerCropModal(bitmap = bitmap, onDismiss = {}, onConfirm = { bannerCrop = it })
                        1 -> ProfilePhotoCropModal(bitmap = bitmap, onDismiss = {}, onConfirmCrop = { avatarCrop = it })
                        else -> ListCoverCropDialog(initial = comicList, onApply = { cover = it }, onBack = {})
                    }
                }
            }
            compose.onNodeWithTag("banner_crop").assertIsDisplayed()
            ScreenshotCapture.capture(compose, "r3_crop_banner_modal", settleMs = 550L)
            compose.onNodeWithTag("confirm_crop_banner_button").performScrollTo().performClick()
            compose.waitUntil(5_000) { bannerCrop != null }
            assertCenteredCrop(bitmap, checkNotNull(bannerCrop), 3f)

            step = 1
            compose.waitUntil(5000) {
                compose.onAllNodes(hasTestTag("avatar_zoom_slider")).fetchSemanticsNodes().isNotEmpty()
            }
            ScreenshotCapture.capture(compose, "r3_crop_profile_photo_modal", settleMs = 550L)
            compose.onNodeWithTag("confirm_crop_avatar_button").performClick()
            compose.waitUntil(5_000) { avatarCrop != null }
            assertCenteredCrop(bitmap, checkNotNull(avatarCrop), 1f)

            step = 2
            compose.waitUntil(5000) {
                compose.onAllNodesWithText("Ajustar capa").fetchSemanticsNodes().isNotEmpty()
            }
            ScreenshotCapture.capture(compose, "r3_crop_list_cover_dialog", settleMs = 550L)
            compose.onNodeWithContentDescription("Zoom da capa").performScrollTo()
                .performSemanticsAction(SemanticsActions.SetProgress) { setProgress -> setProgress(1.4f) }
            compose.onNodeWithText("Usar capa").performClick()
            compose.waitUntil(5_000) { cover != null }
            assertTrue(cover?.coverKey == comicList.coverKey && (cover?.coverZoom ?: 0f) > 1.3f)
        } finally {
            bitmap.recycle()
        }
    }

    private fun assertCenteredCrop(source: Bitmap, dataUri: String, aspect: Float) {
        val bytes = android.util.Base64.decode(dataUri.substringAfter(','), android.util.Base64.DEFAULT)
        val result = checkNotNull(android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size))
        try {
            assertTrue(result.width.toFloat() / result.height == aspect)
            val sourceCenter = source.getPixel(source.width / 2, source.height / 2)
            val resultCenter = result.getPixel(result.width / 2, result.height / 2)
            assertTrue("The saved crop should retain the center of the preview",
                kotlin.math.abs(PixelInspector.pixelLuminance(sourceCenter) - PixelInspector.pixelLuminance(resultCenter)) < .08f)
        } finally {
            result.recycle()
        }
    }
}

@RunWith(AndroidJUnit4::class)
class E2ER3GuestProfilePanelMainActivityTest {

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

    @Test
    fun r3_guestProfilePanel_darkAndLight_viaMainActivity() {
        val vm = ViewModelProvider(compose.activity)[QuadrinheiroViewModel::class.java]
        compose.runOnIdle {
            vm.updateSettings { it.copy(colorScheme = "dark", reduceMotion = false, reduceTransparency = false) }
            vm.switchMainTab("settings")
            vm.openSettingsCategory("profile")
        }
        compose.onNodeWithText("Convidado").assertIsDisplayed()
        compose.onNodeWithText("Sair do Modo Convidado").assertIsDisplayed()
        ScreenshotCapture.capture(compose, "r3_guest_profile_panel_dark", settleMs = 550L)

        compose.runOnIdle { vm.updateSettings { it.copy(colorScheme = "light") } }
        compose.waitForIdle()
        ScreenshotCapture.capture(compose, "r3_guest_profile_panel_light", settleMs = 550L)
    }
}
