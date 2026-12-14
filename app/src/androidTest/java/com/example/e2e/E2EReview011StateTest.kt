package com.example.e2e

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToKey
import com.example.data.EditorialPageResult
import com.example.data.EditorialShelfStatus
import com.example.data.ExploreEditorialSource
import com.example.data.StorageUsage
import com.example.model.AppSettings
import com.example.model.ComicEntry
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.StorageSettingsCard
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class E2EReview011StateTest {
    @get:Rule(order = 0) val seed = E2ESeedRule(seedRecommendations = false)
    @get:Rule(order = 1) val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun cachedEditorialStaysVisibleAndLeavingCollectionCancelsPagination() {
        val alphaComic = seed.seededComics[0]
        val betaComic = seed.seededComics[1]
        val source = ControlledEditorial().apply {
            shelves.value = mapOf(titles[0] to listOf(alphaComic), titles[1] to listOf(betaComic))
        }
        compose.setContent {
            LiquidGlassTestShell(AppSettings(reduceMotion = true), captureContent = false) {
                ExploreScreen(emptyList(), rememberLazyListState(), {}, {}, editorialSource = source)
            }
        }
        val page = compose.onNodeWithTag("explore_page")
        page.performScrollToKey(source.titles[0])
        compose.onNodeWithTag("explore_loading_${source.titles[0]}").assertDoesNotExist()
        val alphaCover = hasContentDescription(alphaComic.displayTitle) and
            hasAnyAncestor(hasTestTag("explore_poster"))
        compose.onNode(alphaCover, useUnmergedTree = true).assertExists()

        compose.onNodeWithText(source.titles[0]).performClick()
        val grid = compose.onNodeWithTag("explore_collection")
        grid.performScrollToKey("selected_load_more")
        compose.onNodeWithText("Carregar mais edições").performClick()
        compose.waitUntil(5_000) { source.calls.get() == 1 }
        compose.onNodeWithContentDescription("Voltar para Explorar").performClick()
        compose.waitUntil(5_000) { source.cancelledCalls.get() == 1 }

        page.performScrollToKey(source.titles[1])
        compose.onNodeWithText(source.titles[1]).performClick()
        source.firstPage.complete(EditorialPageResult.Retry)
        grid.performScrollToKey(betaComic.id)
        val betaCover = hasContentDescription(betaComic.displayTitle) and
            hasAnyAncestor(hasTestTag("explore_poster"))
        compose.onNode(betaCover, useUnmergedTree = true).assertExists()
        compose.onNode(alphaCover, useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText("Tentar carregar mais edições").assertDoesNotExist()
    }

    @Test fun editorialShelfLoadsIndependentlyAndRetriesTheSamePage() {
        val source = ControlledEditorial()
        compose.setContent {
            LiquidGlassTestShell(AppSettings(reduceMotion = true), captureContent = false) {
                ExploreScreen(emptyList(), rememberLazyListState(), {}, {}, editorialSource = source)
            }
        }
        compose.onNodeWithTag("explore_page").performScrollToKey(source.titles[0])
        compose.onNodeWithTag("explore_loading_${source.titles[0]}").assertIsDisplayed()
        ScreenshotCapture.capture(compose, "explore-prateleira-carregando")
        compose.runOnIdle {
            source.shelves.value = mapOf(source.titles[0] to listOf(seed.seededComics.first()))
            source.shelfStatuses.value = mapOf(source.titles[0] to EditorialShelfStatus.Ready,
                source.titles[1] to EditorialShelfStatus.Loading)
        }
        // BookCover's image exists only on the real-cover path, not in HomeSkeletonBlock.
        // Inspect the unmerged tree: ExplorePoster merges its descendants for accessibility.
        val cover = hasContentDescription(seed.seededComics.first().displayTitle) and
            hasAnyAncestor(hasTestTag("explore_poster"))
        compose.onNode(cover, useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("explore_page").performScrollToKey(source.titles[1])
        compose.onNodeWithTag("explore_loading_${source.titles[1]}").assertIsDisplayed()
        compose.runOnIdle {
            source.shelfStatuses.value = source.shelfStatuses.value + (source.titles[1] to EditorialShelfStatus.Failed)
        }
        compose.onNodeWithText("Tentar novamente").assertIsDisplayed().performClick()
        compose.waitUntil(5_000) { source.retries.get() == 1 }
        compose.onNodeWithText("Nenhuma edição disponível nesta seleção.").assertIsDisplayed()
        compose.onNodeWithTag("explore_page").performScrollToKey(source.titles[0])
        compose.onNodeWithText(source.titles[0]).performClick()
        val grid = compose.onNodeWithTag("explore_collection")
        grid.performScrollToKey("selected_load_more")
        compose.onNodeWithText("Carregar mais edições").performClick()
        compose.waitUntil(5_000) { source.calls.get() == 1 }
        grid.performScrollToKey("selected_paging_placeholders")
        ScreenshotCapture.capture(compose, "explore-paginacao-carregando")
        grid.performScrollToKey(seed.seededComics.first().id)
        compose.onNode(cover, useUnmergedTree = true).assertExists()
        source.firstPage.complete(EditorialPageResult.Retry)
        val retry = compose.onNodeWithText("Tentar carregar mais edições")
        compose.waitUntil(5_000) { retry.isDisplayed() }
        retry.performClick()
        compose.waitUntil(5_000) { source.calls.get() == 2 }
        compose.waitUntil(5_000) { !retry.isDisplayed() }
        compose.runOnIdle { assertEquals(listOf(0, 0), source.pages.toList()) }
    }

    @Test fun storageDetailsExpandAndClipboardFailureCanBeRetried() {
        val measures = AtomicInteger()
        val reports = AtomicInteger()
        val clipboard = mutableListOf<String>()
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            LiquidGlassTestShell(AppSettings(reduceMotion = true), captureContent = false) {
                Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).testTag("storage_fixture")) {
                    StorageSettingsCard(
                        measureStorage = {
                            if (measures.incrementAndGet() == 1) throw IOException("simulated")
                            StorageUsage(1024, 2048, mapOf("Capas locais" to 2048L))
                        },
                        buildDiagnostic = { _, _ ->
                            if (reports.incrementAndGet() == 1) throw IOException("simulated")
                            "Diagnóstico de teste"
                        },
                        copyDiagnostic = { clipboard += it }
                    )
                }
            }
        }
        val measureAgain = compose.onNodeWithText("Tentar medir novamente")
        compose.waitUntil(5_000) { measureAgain.isDisplayed() }
        compose.onNodeWithText("Calculando uso do armazenamento…").assertDoesNotExist()
        measureAgain.performClick()
        val details = compose.onNodeWithTag("storage_details")
        compose.waitUntil(5_000) { details.isDisplayed() }
        details.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Recolhido"))
        details.performClick()
        details.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Expandido"))
        compose.onNodeWithText("Capas locais").assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, reports.get()) }
        ScreenshotCapture.capture(compose, "armazenamento-expandido")
        val copy = compose.onNodeWithTag("copy_storage_diagnostic")
        copy.performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onNodeWithText("Não foi possível copiar o diagnóstico. Tente novamente.").isDisplayed() }
        compose.runOnIdle { assertEquals(emptyList<String>(), clipboard) }
        copy.performClick()
        compose.waitUntil(5_000) { compose.onNodeWithText("Diagnóstico copiado (sem dados pessoais)").isDisplayed() }
        compose.runOnIdle { assertEquals(listOf("Diagnóstico de teste"), clipboard) }
        restoration.emulateSavedInstanceStateRestore()
        compose.waitUntil(5_000) { details.isDisplayed() }
        details.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Expandido"))
        details.performScrollTo().performClick()
        compose.onNodeWithText("Capas locais").assertDoesNotExist()
    }

    @Test fun leavingStorageWhileDiagnosticIsPreparedDoesNotCopyIt() {
        val visible = mutableStateOf(true)
        val preparing = CountDownLatch(1)
        val finish = CountDownLatch(1)
        val finished = CountDownLatch(1)
        val copies = AtomicInteger()
        compose.setContent {
            LiquidGlassTestShell(AppSettings(reduceMotion = true), captureContent = false) {
                if (visible.value) {
                    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                        StorageSettingsCard(
                            measureStorage = { StorageUsage(1024, 2048, emptyMap()) },
                            buildDiagnostic = { _, _ ->
                                preparing.countDown()
                                try {
                                    check(finish.await(5, TimeUnit.SECONDS))
                                    "Diagnóstico de teste"
                                } finally {
                                    finished.countDown()
                                }
                            },
                            copyDiagnostic = { copies.incrementAndGet() }
                        )
                    }
                }
            }
        }
        val copy = compose.onNodeWithTag("copy_storage_diagnostic")
        try {
            compose.waitUntil(5_000) {
                compose.onAllNodes(hasTestTag("storage_details")).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("storage_details").performScrollTo().performClick()
            compose.waitUntil(5_000) {
                compose.onAllNodes(hasTestTag("copy_storage_diagnostic")).fetchSemanticsNodes().isNotEmpty()
            }
            copy.performScrollTo().performClick()
            check(preparing.await(5, TimeUnit.SECONDS))
            compose.runOnIdle { visible.value = false }
            copy.assertDoesNotExist()
        } finally {
            finish.countDown()
        }
        check(finished.await(5, TimeUnit.SECONDS))
        compose.runOnIdle { assertEquals(0, copies.get()) }
    }

    private class ControlledEditorial : ExploreEditorialSource {
        override val titles = listOf("Seleção Alfa", "Seleção Beta")
        override val shelves = MutableStateFlow<Map<String, List<ComicEntry>>>(emptyMap())
        override val shelfStatuses = MutableStateFlow(titles.associateWith { EditorialShelfStatus.Loading })
        val firstPage = CompletableDeferred<EditorialPageResult>()
        val calls = AtomicInteger()
        val cancelledCalls = AtomicInteger()
        val retries = AtomicInteger()
        val pages = java.util.concurrent.CopyOnWriteArrayList<Int>()

        override suspend fun load(context: Context, retryShelf: String?) {
            if (retryShelf == null) return
            assertEquals(titles[1], retryShelf)
            shelfStatuses.value = shelfStatuses.value + (retryShelf to EditorialShelfStatus.Empty)
            retries.incrementAndGet()
        }

        override suspend fun loadMoreForShelf(context: Context, shelfTitle: String, page: Int): EditorialPageResult {
            assertEquals(titles.first(), shelfTitle)
            pages += page
            if (calls.incrementAndGet() != 1) return EditorialPageResult.Exhausted
            try {
                return firstPage.await()
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                cancelledCalls.incrementAndGet()
                throw cancelled
            }
        }
    }
}
