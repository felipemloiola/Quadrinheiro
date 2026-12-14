package com.example

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.espresso.Espresso.pressBack
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.model.*
import com.example.reading.ReadingNowBarPreference
import com.example.ui.components.*
import com.example.ui.screens.HomeReadingNowComicCard
import com.example.ui.screens.ReaderProfileScreen
import com.example.ui.screens.ReadingStatisticsScreen
import com.example.ui.screens.SettingsMenuRow
import com.example.ui.screens.SettingsToggleItem
import com.example.ui.screens.ShelfLayoutPicker
import com.example.ui.screens.WelcomeIntroScreen
import com.example.ui.theme.LocalIOS27Theme
import com.example.ui.theme.QuadrinheiroTheme
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class LibraryDisplayFollowupTest {
    @get:Rule val compose = createComposeRule()
    private val settings = AppSettings(colorScheme = "dark", reduceMotion = true)
    private val comic = ComicEntry("layout-fixture", "", "Uma história", authors = "Autor", publisher = "Editora", status = ReadingStatus.READ)

    private fun snapshot(name: String, node: SemanticsNodeInteraction = compose.onRoot()) {
        val bitmap = node.captureToImage().asAndroidBitmap()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        File(context.getExternalFilesDir(null), name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun compactActionsKeepComfortableTouchTargetsAndFitInOneNormalTextRow() {
        var chosen = ""
        compose.setContent {
            QuadrinheiroTheme(settings) {
                Row(Modifier.width(220.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("+ Lido", "Lendo", "Quero Ler").forEach { label ->
                        CompactReadingAction(label, prominent = label == "+ Lido", onClick = { chosen = label })
                    }
                }
            }
        }
        val faces = listOf("+ Lido", "Lendo", "Quero Ler").map {
            compose.onNodeWithTag("catalog-action-face-$it", useUnmergedTree = true).getUnclippedBoundsInRoot()
        }
        assertTrue(faces.all { it.bottom - it.top <= 34.dp })
        assertEquals(faces.first().top, faces.last().top)
        val target = compose.onNode(hasClickAction() and hasText("Quero Ler"))
        val touchBounds = target.getUnclippedBoundsInRoot()
        assertTrue(touchBounds.bottom - touchBounds.top >= 48.dp)
        target.performClick()
        compose.runOnIdle { assertEquals("Quero Ler", chosen) }
    }

    @Test fun welcomeMeasuresOnlyVisibleStageAndContinueRemainsReachable() {
        var continued = false
        compose.setContent { QuadrinheiroTheme(settings) { WelcomeIntroScreen { continued = true } } }
        compose.onNodeWithText("Sua biblioteca").assertDoesNotExist()
        val brand = compose.onNodeWithTag("welcome_brand").getUnclippedBoundsInRoot()
        val button = compose.onNodeWithTag("welcome_start_button").getUnclippedBoundsInRoot()
        assertTrue(button.top > brand.bottom)
        assertTrue("The first screen must not reserve the hidden feature page", button.top - brand.bottom < 100.dp)
        snapshot("followup-welcome.png")
        compose.onNodeWithTag("welcome_start_button").performClick()
        compose.onNodeWithText("Sua biblioteca").assertExists()
        compose.onNodeWithTag("welcome_primary_button").assertIsDisplayed().performClick()
        compose.runOnIdle { assertTrue(continued) }
    }

    @Test fun shortWelcomeViewportKeepsBothActionsReachableAtLargeText() {
        var continued = false
        compose.setContent {
            QuadrinheiroTheme(settings) {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 1.6f)) {
                    Box(Modifier.size(width = 360.dp, height = 225.dp)) {
                        WelcomeIntroScreen { continued = true }
                    }
                }
            }
        }
        val start = compose.onNodeWithTag("welcome_start_button")
        val continueButton = compose.onNodeWithTag("welcome_primary_button")
        start.performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithText("Sua biblioteca").assertIsDisplayed()
        continueButton.performScrollTo().assertIsDisplayed()
        pressBack()
        start.performScrollTo().assertIsDisplayed().performClick()
        continueButton.performScrollTo().assertIsDisplayed().performClick()
        compose.runOnIdle { assertTrue(continued) }
    }

    @Test fun settingsAndShelfStayLegibleAndSelectOnceAtLargeText() {
        var layout by mutableStateOf("grid")
        var checked by mutableStateOf(false)
        var toggles = 0
        compose.setContent {
            QuadrinheiroTheme(settings.copy(reduceTransparency = true)) {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 1.6f)) {
                    Column(Modifier.fillMaxSize().background(LocalIOS27Theme.current.bgPrimary).padding(16.dp)) {
                        SettingsMenuRow(icon = { Icon(LucideIcons.Calendar, null, tint = LocalIOS27Theme.current.textPrimary) }, title = "Ordem do registro de leitura",
                            subtitle = "Organiza as edições do diário", trailingValue = "Mais recentes primeiro", onClick = {})
                        SettingsToggleItem("Texto em negrito", "Aumenta o peso do texto no aplicativo", checked) {
                            toggles++
                            checked = it
                        }
                        ShelfLayoutPicker(layout) { layout = it }
                    }
                }
            }
        }
        val title = compose.onNodeWithText("Ordem do registro de leitura", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val value = compose.onNodeWithText("Mais recentes primeiro", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue(value.top >= title.bottom)
        assertEquals(title.left, value.left)
        val row = compose.onNode(isToggleable() and hasText("Texto em negrito"))
        row.assertIsOff().performClick().assertIsOn()
        compose.runOnIdle { assertEquals(1, toggles) }
        compose.onNodeWithText("Grade").assertIsSelected().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithText("Lista").assertIsNotSelected().performClick().assertIsSelected()
        compose.onNodeWithText("Grade").assertIsNotSelected()
        compose.onNodeWithText("Sequências").assertIsDisplayed().assertIsNotSelected().assertHeightIsAtLeast(48.dp)
        snapshot("review007-preferencias-estante-160.png")
    }

    @Test fun homeReadingExposesOneEditionActionAndAnIndependentStepper() {
        val edition = comic.copy(title = "Batman Absoluto (2024) 2", currentPage = 1250, pageCount = 1600)
        var opens = 0
        var page = edition.currentPage
        compose.setContent {
            QuadrinheiroTheme(settings) {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 1.6f)) {
                    Box(Modifier.width(320.dp)) {
                        HomeReadingNowComicCard(edition, settings, { opens++ }, { _, next -> page = next })
                    }
                }
            }
        }
        val opener = hasClickAction() and hasText(edition.title)
        compose.onAllNodes(opener).assertCountEquals(1)
        val label = compose.onNodeWithText("Pág. 1250 de 1600", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val increase = compose.onNodeWithContentDescription("Aumentar")
        assertTrue(increase.getUnclippedBoundsInRoot().top >= label.bottom)
        increase.performTouchInput { click() }
        compose.runOnIdle { assertEquals(1255, page); assertEquals(0, opens) }
        compose.onNode(opener).performClick()
        compose.runOnIdle { assertEquals(1, opens) }
    }

    @Test fun profileNameKeepsItsWordAndStacksEditingWhenSpaceIsTight() {
        var scale by mutableStateOf(1f)
        var name by mutableStateOf("Convidado")
        compose.setContent {
            QuadrinheiroTheme(settings) {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = scale)) {
                    Box(Modifier.fillMaxSize().background(LocalIOS27Theme.current.bgPrimary)) {
                        ReaderProfileScreen(emptyList(), ReaderProfile(name = name), settings, rememberLazyListState(),
                            onSettings = {}, onLibrary = {}, onEditProfile = {}, onUpdateShowcase = { _, _, _ -> },
                            onComic = {}, onStatistics = {})
                    }
                }
            }
        }
        compose.onNodeWithText("Convidado", useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { getLayout ->
                val layouts = mutableListOf<TextLayoutResult>()
                assertTrue(getLayout(layouts))
                assertEquals(1, layouts.single().lineCount)
            }
        val longName = "Mariana Pereira da Costa Albuquerque"
        compose.runOnIdle { name = longName; scale = 1.6f }
        val title = compose.onNodeWithText(longName, useUnmergedTree = true).assertIsDisplayed()
        title.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { getLayout ->
            val layouts = mutableListOf<TextLayoutResult>()
            assertTrue(getLayout(layouts))
            assertFalse(layouts.single().hasVisualOverflow)
        }
        val edit = compose.onNodeWithText("Editar perfil").assertIsDisplayed()
        assertTrue(edit.getUnclippedBoundsInRoot().top >= title.getUnclippedBoundsInRoot().bottom)
        snapshot("review007-profile-160.png")
    }

    @Test fun statisticsExposeMonthSelectionAndTheFullRingsTitleAtLargeText() {
        val light = settings.copy(colorScheme = "light", reduceTransparency = true)
        compose.setContent {
            QuadrinheiroTheme(light) {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 1.6f)) {
                    Box(Modifier.fillMaxSize().background(LocalIOS27Theme.current.bgPrimary)) {
                        ReadingStatisticsScreen(listOf(comic), ReaderProfile(name = "Perfil de demonstração"),
                            light, rememberLazyListState(), onBack = {}, onOpenGoalSettings = {})
                    }
                }
            }
        }
        compose.onNodeWithContentDescription("Outubro").assertIsDisplayed().performClick().assertIsSelected()
        val year = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
        compose.onNodeWithText("Outubro, $year").assertIsDisplayed()
        compose.onNodeWithTag("reading_statistics_screen").performScrollToNode(hasText("Círculos de Atividade"))
        compose.onNodeWithText("Círculos de Atividade").assertIsDisplayed()
        snapshot("review007-estatisticas-160.png")
    }

    @Test fun statisticsGoalControlsUseDistinctLabelsAndRespectLimitsAt200Percent() {
        var profile by mutableStateOf(ReaderProfile(yearlyGoal = 1, dailyPagesGoal = 500))
        var changes = 0
        compose.setContent {
            QuadrinheiroTheme(settings) {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                    ReadingStatisticsScreen(listOf(comic), profile, settings, rememberLazyListState(),
                        onBack = {}, onOpenGoalSettings = {}, onUpdateGoals = { year, day ->
                            changes++
                            profile = profile.copy(yearlyGoal = year, dailyPagesGoal = day)
                        })
                }
            }
        }
        compose.onNodeWithTag("stats_adjust_goals_button").performClick()
        val downYear = compose.onNodeWithContentDescription("Diminuir meta anual de quadrinhos")
        val upYear = compose.onNodeWithContentDescription("Aumentar meta anual de quadrinhos")
        val upDay = compose.onNodeWithContentDescription("Aumentar meta de ritmo diário")
        downYear.performScrollTo().assertIsNotEnabled().assertHeightIsAtLeast(48.dp)
        upYear.performClick()
        downYear.assertIsEnabled()
        upDay.performScrollTo().assertIsNotEnabled().assertHeightIsAtLeast(48.dp)
        compose.runOnIdle {
            assertEquals(1, changes)
            assertEquals(2, profile.yearlyGoal)
            assertEquals(500, profile.dailyPagesGoal)
        }
    }

    @Test fun sharingOwnsItsBackdropAndAllCardTypesRemainSelectable() {
        val withMoment = comic.copy(moments = listOf(ComicMoment("moment-1", 24, note = "Uma boa cena")))
        compose.setContent {
            QuadrinheiroTheme(settings) {
                val outside = rememberLayerBackdrop()
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().background(Color.Magenta).layerBackdrop(outside)) { Text("FUNDO ANTERIOR") }
                    CompositionLocalProvider(LocalLiquidGlassBackdrop provides outside) {
                        SocialShareCardSheetModal(SocialShareRequest(comic = withMoment), listOf(withMoment), ReaderProfile(), settings, {}, {})
                    }
                }
            }
        }
        compose.onNodeWithText("Feed 1:1").assertIsDisplayed()
        compose.onNodeWithText("Stories 9:16").assertIsDisplayed()
        compose.onNodeWithText("1080×1920 • Letterboxd").assertDoesNotExist()
        compose.onNodeWithText("Momento").assertIsDisplayed().performClick()
        compose.onNodeWithText("Metas").assertIsDisplayed().performClick()
        compose.onNodeWithText("Concluída").performClick()
        snapshot("followup-sharing.png", compose.onNodeWithTag("social_share_sheet"))
    }

    @Test fun nowBarPreferenceTogglesAndRevealsSystemPermissions() {
        val enabled = mutableStateOf(false)
        compose.setContent { QuadrinheiroTheme(settings) { ReadingNowBarPreference(enabled.value) { enabled.value = it } } }
        compose.onNodeWithText("Leitura na Now Bar").assertIsDisplayed()
        compose.onNode(isToggleable()).performClick()
        compose.waitUntil { enabled.value }
        compose.onNodeWithText("Permissões da tela de bloqueio e Now Bar ›").assertIsDisplayed()
        compose.onNode(isToggleable()).performClick()
        compose.runOnIdle { assertFalse(enabled.value) }
    }
    @Test fun editorSharesThroughItsHeaderWithoutTheLargeRedundantCallout() {
        var shares = 0
        compose.setContent {
            QuadrinheiroTheme(settings) {
                CatalogSheetModal(comic, true, false, settings, onUpdateComic = {}, onToggleExpand = {},
                    onSave = {}, onDelete = {}, onDismiss = {}, onShareComic = { _, _, _ -> shares++ })
            }
        }
        val close = compose.onNodeWithTag("modal_cancel_button").getUnclippedBoundsInRoot()
        val share = compose.onNodeWithTag("modal_share_card_button").getUnclippedBoundsInRoot()
        val list = compose.onNodeWithTag("editor_list", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertEquals(close.top, share.top)
        assertEquals(close.bottom, share.bottom)
        assertTrue(list.top >= close.bottom)
        compose.onNodeWithTag("editor_list", useUnmergedTree = true).performScrollToIndex(3)
        snapshot("followup-editor.png")
        compose.onNodeWithText("Compartilhar Card de Leitura Concluída").assertDoesNotExist()
        compose.onNodeWithTag("modal_share_card_button").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(1, shares) }
    }
}
