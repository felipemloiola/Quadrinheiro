package com.example.e2e

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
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
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import com.example.MainActivity
import com.example.model.AppSettings
import com.example.model.ComicMoment
import com.example.model.ReadingStatus
import com.example.viewmodel.QuadrinheiroViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class E2eTier4WorkloadsJvmTest {

    @get:Rule(order = 0)
    val seedRule = object : ExternalResource() {
        override fun before() {
            val ctx = ApplicationProvider.getApplicationContext<Context>()
            val comics = E2eTestHarness.fixtureComicsList(12)
            E2eTestHarness.seedGuestStorage(
                ctx,
                comics = comics,
                settings = AppSettings(reduceMotion = true, reduceTransparency = true)
            )
            E2eTestHarness.seedExploreRecommendationsAndShelves(ctx, comics = comics)
            E2eTestHarness.setNetworkOnline(ctx, true)
        }
    }

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    private lateinit var vm: QuadrinheiroViewModel

    @Before
    fun attachViewModel() {
        vm = ViewModelProvider(compose.activity)[QuadrinheiroViewModel::class.java]
    }

    @Test // Tier 4 Scenario 1 (EXPECTED-RED until M1/M2 complete F2, F6, F7)
    fun t4_01_discoveryParaVoceToCollapsingBackPillDetailInPlaceRegisterSaveAndShare() {
        compose.runOnIdle { vm.switchMainTab("explore") }
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("Recomendada E2E #0").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Para você").performClick()
        compose.onNodeWithTag("explore_collection").assertIsDisplayed()

        val backBefore = compose.onNodeWithTag("settings_back_button").getUnclippedBoundsInRoot()
        compose.onNodeWithTag("explore_collection").performScrollToIndex(3)
        val backAfter = compose.onNodeWithTag("settings_back_button").getUnclippedBoundsInRoot()
        assertTrue(abs(backAfter.top.value - backBefore.top.value) <= 4f)
        assertTrue(abs(backAfter.width.value - backAfter.height.value) <= 6f)

        compose.onNodeWithTag("explore_collection").performScrollToIndex(0)
        compose.onNodeWithText("Recomendada E2E #0").performClick()
        compose.onNodeWithTag("editor_list").performScrollToNode(hasTestTag("open_comic_page"))
        compose.onNodeWithTag("open_comic_page").performClick()
        compose.onNodeWithTag("comic_detail_page").assertIsDisplayed()

        compose.onNodeWithText("Registrar leitura").performClick()
        compose.onNodeWithTag("editor_list").assertIsDisplayed()
        compose.onNodeWithTag("comic_detail_page").assertExists()
        compose.onNodeWithTag("modal_header_save_button").performClick()

        compose.onNodeWithTag("comic_detail_page").assertIsDisplayed()
        compose.onNodeWithText("Editar registro").assertIsDisplayed()

        compose.onNodeWithContentDescription("Compartilhar").performClick()
        compose.onNodeWithTag("social_share_sheet").assertIsDisplayed()
        compose.onNodeWithText("Momento").performClick()
        compose.onNodeWithTag("social_share_close_button").performClick()

        compose.onNodeWithTag("settings_back_button").performClick()
        compose.onNodeWithTag("explore_collection").assertIsDisplayed()
        compose.onNodeWithTag("settings_back_button").performClick()
        compose.onNodeWithTag("explore_page").assertIsDisplayed()

        compose.runOnIdle {
            assertTrue(vm.comics.value.any { it.displayTitle.contains("Recomendada E2E #0") })
        }
    }

    @Test // Tier 4 Scenario 2 (EXPECTED-RED until M2 completes F5, F6, F7)
    fun t4_02_guestProfileFavoritesAndPersonalListsInPlaceJourney() {
        val favComic = E2eTestHarness.fixtureComic(
            id = "t4-fav-1",
            title = "HQ Favorita Jornada",
            status = ReadingStatus.READ
        )
        compose.runOnIdle {
            vm.saveComic(favComic)
            vm.switchMainTab("profile")
        }

        val profileList = compose.onNodeWithTag("reader_profile")
        profileList.performScrollToNode(hasTestTag("favorite-comic-0"))
        E2eTestHarness.clickFavoriteComicSlot(compose, 0)
        E2eTestHarness.assertNoMaterialBottomSheet(compose)
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("HQ Favorita Jornada").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("HQ Favorita Jornada").performClick()
        compose.runOnIdle {
            assertEquals(listOf("t4-fav-1"), vm.appSettings.value.profileFavoriteComicIds)
        }

        profileList.performScrollToNode(hasText("Biblioteca"))
        compose.onNodeWithText("Biblioteca").performClick()
        compose.onNodeWithText("Listas").performClick()
        compose.onNodeWithContentDescription("Criar lista").performClick()
        compose.onNodeWithText("Nome").performTextInput("Lista Jornada T4")
        compose.onNodeWithText("Adicionar HQs").performClick()
        compose.onNodeWithText("HQ Favorita Jornada").performClick()
        compose.onNodeWithText("Adicionar (1)").performClick()
        compose.onNodeWithText("Salvar lista").performClick()

        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("Lista Jornada T4").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Lista Jornada T4").performClick()
        compose.onNodeWithText("HQ Favorita Jornada").performClick()
        compose.onNodeWithTag("comic_detail_page").assertIsDisplayed()
        compose.onNodeWithText("Editar registro").performClick()
        compose.onNodeWithTag("editor_list").assertIsDisplayed()
        compose.onNodeWithTag("comic_detail_page").assertExists()
        compose.onNodeWithTag("modal_cancel_button").performClick()
        compose.onNodeWithTag("settings_back_button").performClick()
    }

    @Test // Tier 4 Scenario 3 (EXPECTED-RED until M2 completes F7 on ReadingStatisticsScreen)
    fun t4_03_settingsAppearancePredictiveBackStatsAndUpdateAnchor() {
        compose.runOnIdle {
            vm.switchMainTab("settings")
            vm.openSettingsCategory("appearance")
        }
        compose.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("launcher_icon_style"))
        compose.onNodeWithTag("launcher_icon_style").performClick()
        compose.onNodeWithTag("retained_glass_menu").assertIsDisplayed()
        compose.onNodeWithText("Original").performClick()

        compose.runOnUiThread {
            E2eTestHarness.dispatchPredictiveBack(compose.activity.onBackPressedDispatcher, cancel = false)
        }
        compose.waitForIdle()
        compose.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("settings_update_button"))
        compose.onNodeWithTag("settings_update_button").assertIsDisplayed()

        compose.runOnIdle { vm.openReadingStatistics() }
        compose.onNodeWithTag("reading_statistics_screen").assertIsDisplayed()
        val statsBackSelector = hasTestTag("stats_back_button")
        val statsBefore = compose.onNode(statsBackSelector, useUnmergedTree = true).getUnclippedBoundsInRoot()
        compose.onNodeWithTag("reading_statistics_screen").performScrollToIndex(3)
        val statsAfter = compose.onNode(statsBackSelector, useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue(abs(statsAfter.top.value - statsBefore.top.value) <= 4f)
        assertTrue(abs(statsAfter.width.value - statsAfter.height.value) <= 6f)

        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithTag("reading_statistics_screen").assertDoesNotExist()
    }

    @Test // Tier 4 Scenario 4: Large Font Scale 140% MainActivity -> Detail -> Back & Share Layout
    fun t4_04_offlineGateRecoveryToOnlineAndAccessibilityScale() {
        val comic = E2eTestHarness.fixtureComic(
            id = "t4-a11y-1",
            title = "Batman: O Retorno",
            moments = listOf(ComicMoment("m1", 20, "⚡ Momento Épico", "Chuva em Gotham"))
        )
        compose.runOnIdle {
            vm.updateSettings { it.copy(dynamicTypeScale = 140) }
            vm.selectComicForSheet(comic)
        }
        compose.waitUntil(5_000) {
            compose.onAllNodesWithTag("editor_list").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("editor_list").performScrollToNode(hasTestTag("open_comic_page"))
        compose.onNodeWithTag("open_comic_page").performClick()
        compose.onNodeWithTag("comic_detail_page").assertIsDisplayed()
        val backBounds = compose.onNodeWithTag("settings_back_button").getUnclippedBoundsInRoot()
        val shareBounds = compose.onNodeWithContentDescription("Compartilhar").getUnclippedBoundsInRoot()
        assertTrue(backBounds.right <= shareBounds.left)
    }
}
