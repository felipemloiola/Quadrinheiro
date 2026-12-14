package com.example.e2e

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.view.View
import android.view.inspector.WindowInspector
import androidx.activity.BackEventCompat
import androidx.activity.OnBackPressedDispatcher
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import com.example.data.ComicList
import com.example.data.CurationController
import com.example.data.CurationStorage
import com.example.data.EditorialDiscovery
import com.example.data.ListComic
import com.example.data.PersonalizedDiscovery
import com.example.data.RecommendationReason
import com.example.data.RecommendedComic
import com.example.data.SafeStorage
import org.json.JSONObject
import com.example.model.AppSettings
import com.example.model.ComicEntry
import com.example.model.ComicMoment
import com.example.model.ReaderProfile
import com.example.model.ReadingStatus
import com.example.model.UserProfile
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.example.ui.components.LiquidGlassMenuHostState
import com.example.ui.components.LiquidGlassMenuOverlayHost
import com.example.ui.components.LocalLiquidGlassBackdrop
import com.example.ui.components.LocalLiquidGlassMenuHost
import com.example.ui.screens.ExploreShowcaseBuilder
import com.example.ui.theme.LocalIOS27Theme
import com.example.ui.theme.QuadrinheiroTheme
import com.example.updates.InAppUpdateDownload
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.CoroutineScope
import org.robolectric.Shadows
import org.robolectric.shadows.ShadowNetworkCapabilities
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

internal object E2eTestHarness {

    fun resetAllAppStorage(context: Context) {
        ensureFirebaseInitialized(context)
        val prefs = context.getSharedPreferences(SafeStorage.STORAGE_KEY, Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        SafeStorage(context).apply {
            removeItem(SafeStorage.STORAGE_KEY)
            removeItem(SafeStorage.GUEST_STATE_KEY)
            removeItem(SafeStorage.AUTH_SESSION_KEY)
            removeItem(SafeStorage.GUEST_MODE_KEY)
            removeItem(SafeStorage.AUTH_ONBOARDING_KEY)
            removeItem(SafeStorage.WELCOME_INTRO_KEY)
            removeItem(SafeStorage.TRANSLATION_CACHE_KEY)
            removeItem(SafeStorage.MODERN_CATALOG_SNAPSHOT_KEY)
            removeItem("profile_showcase_guest_local")
            removeItem("community_shared_posts_v1")
        }
        InAppUpdateDownload.load(context)?.let { InAppUpdateDownload.cancel(context, it) }
        File(context.filesDir, "curation_guest_local.json").delete()
        File(context.filesDir, "curation_drafts_guest_local.json").delete()
        File(context.filesDir, "discovery-editorial-v3.json").delete()
        ExploreShowcaseBuilder.resetMemoForTests()
    }

    fun seedExploreRecommendationsAndShelves(
        context: Context,
        comics: List<ComicEntry> = fixtureComicsList(14),
        profile: ReaderProfile = fixtureProfile(),
        settings: AppSettings = AppSettings(reduceMotion = true)
    ) {
        val recPool = (0 until 15).map { idx ->
            val c = fixtureComic(
                id = "rec-seed-$idx",
                title = "Recomendada E2E #$idx",
                status = ReadingStatus.WANT_TO_READ
            )
            RecommendedComic(
                comic = c,
                reasonLabel = "Baseado em ${comics.firstOrNull()?.displayTitle ?: "Batman"}",
                score = 95 - idx,
                signalSource = "FAVORITE_UNIVERSE",
                explanation = RecommendationReason(
                    kind = "FAVORITE_UNIVERSE",
                    reference = profile.favoriteUniverse,
                    detail = "Selecionada para testes E2E determinísticos."
                )
            )
        }
        val fingerprint = PersonalizedDiscovery.computeCanonicalTasteFingerprint(
            library = comics,
            settings = settings,
            favoriteUniverse = profile.favoriteUniverse
        )
        SafeStorage(context).saveAccountRecommendationsSnapshot(
            ownerUid = "guest_local",
            tasteFingerprint = fingerprint,
            items = recPool,
            libraryCount = comics.size
        )
        val editorialJson = JSONObject()
        val shelfItems = (0 until 15).map { idx ->
            RecommendedComic(
                comic = fixtureComic(
                    id = "ed-seed-$idx",
                    title = "Clássico Editorial #$idx",
                    status = ReadingStatus.WANT_TO_READ
                ),
                reasonLabel = "Seleção editorial",
                score = 1,
                signalSource = "EDITORIAL"
            )
        }
        val encoded = PersonalizedDiscovery.encodeRecommendationsWithByteBudget(
            shelfItems,
            maxItems = 24,
            maxBytesUtf8 = 56 * 1024
        )
        EditorialDiscovery.selections.keys.forEach { shelfTitle ->
            editorialJson.put(shelfTitle, encoded)
        }
        File(context.filesDir, "discovery-editorial-v3.json").writeText(editorialJson.toString())
    }

    fun ensureFirebaseInitialized(context: Context) {
        if (FirebaseApp.getApps(context).isEmpty()) {
            runCatching {
                FirebaseApp.initializeApp(
                    context,
                    FirebaseOptions.Builder()
                        .setProjectId("quadrinheiro-e2e-test")
                        .setApplicationId("1:1234567890:android:e2etest")
                        .setApiKey("fake-e2e-api-key")
                        .build()
                )
            }
        }
    }

    fun seedLocalEmailSession(
        context: Context,
        uid: String = "e2e-local-account",
        comics: List<ComicEntry> = fixtureComicsList(14),
        profile: ReaderProfile = fixtureProfile(),
        settings: AppSettings = AppSettings(reduceMotion = true)
    ) {
        resetAllAppStorage(context)
        SafeStorage(context).apply {
            setCompletedWelcomeIntro(true)
            setGuestMode(false)
            saveAuthSession(
                UserProfile(
                    uid = uid,
                    displayName = profile.name,
                    email = "e2e@quadrinheiro.test",
                    isGuest = false,
                    provider = "email"
                )
            )
            saveState(comics, profile, settings, ownerUid = uid)
        }
    }

    fun seedGuestStorage(
        context: Context,
        comics: List<ComicEntry> = fixtureComicsList(14),
        profile: ReaderProfile = fixtureProfile(),
        settings: AppSettings = AppSettings(reduceMotion = true),
        completedWelcomeIntro: Boolean = true,
        guestMode: Boolean = true
    ) {
        resetAllAppStorage(context)
        SafeStorage(context).apply {
            setCompletedWelcomeIntro(completedWelcomeIntro)
            setGuestMode(guestMode)
            saveState(comics, profile, settings, ownerUid = "guest_local")
        }
    }

    fun setNetworkOnline(context: Context, online: Boolean) {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return
        val shadowCm = Shadows.shadowOf(cm)
        if (!online) {
            shadowCm.clearAllNetworks()
            shadowCm.setDefaultNetworkActive(false)
            return
        }
        val activeNetwork = cm.activeNetwork
        if (activeNetwork != null) {
            val caps = ShadowNetworkCapabilities.newInstance()
            val shadowCaps = Shadows.shadowOf(caps)
            shadowCaps.addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            shadowCaps.addCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            shadowCaps.addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            shadowCm.setNetworkCapabilities(activeNetwork, caps)
        }
        shadowCm.setDefaultNetworkActive(true)
    }

    fun createGuestCurationController(
        context: Context,
        scope: CoroutineScope,
        initialLists: List<ComicList> = emptyList()
    ): CurationController {
        if (initialLists.isNotEmpty()) {
            val storage = CurationStorage(context)
            val existing = storage.load("guest_local")
            storage.save("guest_local", existing.copy(lists = initialLists))
        }
        val controller = CurationController(
            context = context,
            scope = scope,
            currentOwner = { "guest_local" },
            onFeedbackChanged = {},
            isLocalOwner = { true }
        )
        controller.activate()
        controller.load()
        return controller
    }

    fun fixtureComic(
        id: String = "e2e-comic-1",
        title: String = "Batman: Ano Um",
        authors: String = "Frank Miller, David Mazzucchelli",
        publisher: String = "DC Comics",
        status: ReadingStatus = ReadingStatus.READ,
        pageCount: Int = 144,
        currentPage: Int = if (status == ReadingStatus.READ) 144 else if (status == ReadingStatus.READING) 48 else 0,
        rating: Float = if (status == ReadingStatus.READ) 4.5f else 0f,
        review: String = "",
        moments: List<ComicMoment> = emptyList(),
        seriesName: String = "Batman",
        issueNumber: Int = 1
    ): ComicEntry = ComicEntry(
        id = id,
        externalId = id,
        title = title,
        titlePtBr = title,
        authors = authors,
        publisher = publisher,
        genre = "Super-Heróis",
        format = "Encadernado (TPB)",
        releaseYear = 1987,
        pageCount = pageCount,
        currentPage = currentPage,
        status = status,
        rating = rating,
        review = review,
        readDate = if (status == ReadingStatus.READ) "2026-10-15" else "",
        synopsis = "Origem definitiva de Bruce Wayne e James Gordon em Gotham City.",
        synopsisPtBr = "Origem definitiva de Bruce Wayne e James Gordon em Gotham City.",
        sourceLabel = "Catálogo Base",
        moments = moments,
        seriesName = seriesName,
        issueNumber = issueNumber,
        updatedAt = 1_760_000_000_000L
    )

    fun fixtureComicsList(count: Int = 14): List<ComicEntry> {
        val seeds = listOf(
            "Batman: Ano Um" to "DC Comics",
            "Watchmen" to "DC Comics",
            "Sandman: Prelúdios e Noturnos" to "Vertigo",
            "Demolidor: A Queda de Murdock" to "Marvel",
            "Homem-Aranha: A Última Caçada de Kraven" to "Marvel",
            "Maus" to "Companhia das Letras",
            "Akira Vol. 1" to "JBC",
            "Vagabond Vol. 1" to "Panini",
            "Monstro do Pântano Vol. 1" to "Vertigo",
            "Reino do Amanhã" to "DC Comics",
            "Persépolis" to "Quadrinhos na Cia",
            "Turma da Mônica: Laços" to "Panini",
            "Daytripper" to "Vertigo",
            "Batman: O Longo Dia das Bruxas" to "DC Comics",
            "Planetary Vol. 1" to "WildStorm",
            "All-Star Superman" to "DC Comics"
        )
        return (0 until count).map { idx ->
            val (title, pub) = seeds[idx % seeds.size]
            val suffix = if (idx >= seeds.size) " #${idx + 1}" else ""
            val status = when (idx % 3) {
                0 -> ReadingStatus.READ
                1 -> ReadingStatus.READING
                else -> ReadingStatus.WANT_TO_READ
            }
            fixtureComic(
                id = "e2e-comic-$idx",
                title = "$title$suffix",
                publisher = pub,
                status = status,
                pageCount = 120 + (idx * 12),
                currentPage = when (status) {
                    ReadingStatus.READ -> 120 + (idx * 12)
                    ReadingStatus.READING -> 40 + idx * 3
                    ReadingStatus.WANT_TO_READ -> 0
                },
                rating = if (status == ReadingStatus.READ) 4.5f else 0f,
                review = if (idx == 0) "Roteiro e arte atemporais." else "",
                moments = if (idx == 0) {
                    listOf(
                        ComicMoment(
                            id = "moment-1",
                            page = 52,
                            tag = "⚡ Momento Épico",
                            note = "Vocês comeram a riqueza de Gotham.",
                            date = "2026-10-15",
                            isSpoiler = false
                        )
                    )
                } else emptyList()
            )
        }
    }

    fun fixtureProfile(): ReaderProfile = ReaderProfile(
        name = "Leitor E2E",
        handle = "@leitor_e2e",
        bio = "Testando fluxos Liquid Glass e curadoria.",
        favoriteUniverse = "DC / Vertigo",
        avatarPreset = "indigo",
        yearlyGoal = 24,
        dailyPagesGoal = 30,
        showGoalOnHome = true
    )

    fun fixtureRecommendation(
        comic: ComicEntry = fixtureComic(id = "rec-comic-1", title = "Batman: O Cavaleiro das Trevas", status = ReadingStatus.WANT_TO_READ)
    ): RecommendedComic = RecommendedComic(
        comic = comic,
        reasonLabel = "Porque você leu Batman: Ano Um",
        score = 92,
        signalSource = "FAVORITE_UNIVERSE",
        explanation = RecommendationReason(
            kind = "FAVORITE_UNIVERSE",
            reference = "DC / Vertigo",
            detail = "Selecionada por afinidade de autores, editora e histórico recente de leitura."
        )
    )

    fun fixtureComicList(
        id: String = "11111111-1111-4111-8111-111111111111",
        name: String = "Clássicos Essenciais",
        comics: List<ComicEntry> = fixtureComicsList(3),
        isPublic: Boolean = false
    ): ComicList = ComicList(
        id = id,
        name = name,
        description = "Seleção curada para testes E2E.",
        ranked = true,
        items = comics.map { ListComic.from(it) },
        isPublic = isPublic
    )

    fun createTestBitmap(width: Int = 160, height: Int = 160): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(AndroidColor.rgb(32, 64, 128))
        val paint = android.graphics.Paint().apply { color = AndroidColor.rgb(220, 180, 90) }
        canvas.drawCircle(width / 2f, height / 2f, min(width, height) / 3f, paint)
        return bmp
    }

    /**
     * Dispatches AndroidX Predictive Back events to an [OnBackPressedDispatcher].
     */
    fun dispatchPredictiveBack(
        dispatcher: OnBackPressedDispatcher,
        progressSteps: List<Float> = listOf(0.25f, 0.55f, 0.75f),
        cancel: Boolean = false
    ) {
        dispatcher.dispatchOnBackStarted(
            BackEventCompat(0f, 0f, 0f, BackEventCompat.EDGE_LEFT)
        )
        progressSteps.forEach { p ->
            dispatcher.dispatchOnBackProgressed(
                BackEventCompat(p * 120f, 0f, p.coerceIn(0f, 1f), BackEventCompat.EDGE_LEFT)
            )
        }
        if (cancel) {
            dispatcher.dispatchOnBackCancelled()
        } else {
            dispatcher.onBackPressed()
        }
    }

    /**
     * Software View.draw(Canvas) rasterizer for Robolectric Compose UI nodes (supports both main
     * window views and Dialog windows via WindowInspector).
     */
    fun rasterizeNode(
        node: SemanticsNodeInteraction,
        hostRootView: View? = null
    ): Bitmap {
        val semNode = node.fetchSemanticsNode()
        val bounds = semNode.boundsInRoot
        val candidates = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                runCatching { WindowInspector.getGlobalWindowViews() }
                    .getOrNull()
                    ?.asReversed()
                    ?.forEach { add(it) }
            }
            if (hostRootView != null && hostRootView !in this) {
                add(hostRootView)
            }
        }
        val targetView = candidates.firstOrNull { view ->
            view.width > 0 && view.height > 0 &&
                bounds.right <= view.width + 2f && bounds.bottom <= view.height + 2f
        } ?: hostRootView ?: candidates.firstOrNull()
        requireNotNull(targetView) { "No laid-out View available to rasterize SemanticsNode" }
        require(targetView.width > 0 && targetView.height > 0) {
            "Target view has zero size: ${targetView.width}x${targetView.height}"
        }
        val full = Bitmap.createBitmap(targetView.width, targetView.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(full)
        targetView.draw(canvas)

        val left = bounds.left.roundToInt().coerceIn(0, full.width - 1)
        val top = bounds.top.roundToInt().coerceIn(0, full.height - 1)
        val right = bounds.right.roundToInt().coerceIn(left + 1, full.width)
        val bottom = bounds.bottom.roundToInt().coerceIn(top + 1, full.height)
        return Bitmap.createBitmap(full, left, top, right - left, bottom - top)
    }

    data class IconInkMetrics(
        val inkPixelCount: Int,
        val boxWidthPx: Int,
        val boxHeightPx: Int,
        val inkLeftPx: Int,
        val inkTopPx: Int,
        val inkRightPx: Int,
        val inkBottomPx: Int,
        val inkBoxCenterXPx: Float,
        val inkBoxCenterYPx: Float,
        val inkMassCenterXPx: Float,
        val inkMassCenterYPx: Float,
        val horizontalPeakCount: Int
    ) {
        val inkWidthPx: Int get() = if (inkPixelCount == 0) 0 else (inkRightPx - inkLeftPx + 1)
        val inkHeightPx: Int get() = if (inkPixelCount == 0) 0 else (inkBottomPx - inkTopPx + 1)
        val buttonCenterXPx: Float get() = boxWidthPx / 2f
        val buttonCenterYPx: Float get() = boxHeightPx / 2f
    }

    /**
     * Analyzes foreground icon ink inside a rasterized button bitmap.
     * Excludes a small outer border margin so capsule strokes/shadows do not count as glyph ink.
     */
    fun analyzeIconInk(
        bitmap: Bitmap,
        density: Density,
        edgeInsetDp: Float = 6f,
        colorDeltaThreshold: Double = 36.0,
        circular: Boolean = false
    ): IconInkMetrics {
        val w = bitmap.width
        val h = bitmap.height
        val inset = with(density) { edgeInsetDp.dp.roundToPx() }.coerceIn(2, min(w, h) / 4)
        val diameter = min(w, h)
        val cx = (w - 1) / 2.0
        val cy = (h - 1) / 2.0
        fun radius(x: Int, y: Int) = kotlin.math.hypot(x - cx, y - cy) / diameter
        // A 42 dp disc inside a 48 dp target does not fill the corners.
        // Use the same interior sampling ring as Android's PixelInspector.
        val bgSamples = if (circular) buildList {
            for (y in 0 until h) for (x in 0 until w) {
                if (radius(x, y) in 0.35..0.42) add(bitmap.getPixel(x, y))
            }
        } else listOf(
            bitmap.getPixel(inset, inset),
            bitmap.getPixel(w - 1 - inset, inset),
            bitmap.getPixel(inset, h - 1 - inset),
            bitmap.getPixel(w - 1 - inset, h - 1 - inset)
        )
        val bgR = bgSamples.map { AndroidColor.red(it) }.average()
        val bgG = bgSamples.map { AndroidColor.green(it) }.average()
        val bgB = bgSamples.map { AndroidColor.blue(it) }.average()

        var minX = w
        var minY = h
        var maxX = -1
        var maxY = -1
        var count = 0
        var sumX = 0.0
        var sumY = 0.0
        var totalWeight = 0.0
        val colHasInk = BooleanArray(w)

        for (y in inset until (h - inset)) {
            for (x in inset until (w - inset)) {
                if (circular && radius(x, y) > 0.31) continue
                val px = bitmap.getPixel(x, y)
                val dr = AndroidColor.red(px) - bgR
                val dg = AndroidColor.green(px) - bgG
                val db = AndroidColor.blue(px) - bgB
                val dist = sqrt(dr * dr + dg * dg + db * db)
                if (dist >= colorDeltaThreshold) {
                    count++
                    colHasInk[x] = true
                    if (x < minX) minX = x
                    if (y < minY) minY = y
                    if (x > maxX) maxX = x
                    if (y > maxY) maxY = y
                    val weight = dist
                    sumX += (x + 0.5) * weight
                    sumY += (y + 0.5) * weight
                    totalWeight += weight
                }
            }
        }

        var peaks = 0
        var inPeak = false
        for (x in inset until (w - inset)) {
            if (colHasInk[x]) {
                if (!inPeak) {
                    peaks++
                    inPeak = true
                }
            } else {
                inPeak = false
            }
        }

        val boxCenterX = if (count == 0) w / 2f else (minX + maxX + 1) / 2f
        val boxCenterY = if (count == 0) h / 2f else (minY + maxY + 1) / 2f
        val massX = if (totalWeight <= 0.0) boxCenterX else (sumX / totalWeight).toFloat()
        val massY = if (totalWeight <= 0.0) boxCenterY else (sumY / totalWeight).toFloat()

        return IconInkMetrics(
            inkPixelCount = count,
            boxWidthPx = w,
            boxHeightPx = h,
            inkLeftPx = minX,
            inkTopPx = minY,
            inkRightPx = maxX,
            inkBottomPx = maxY,
            inkBoxCenterXPx = boxCenterX,
            inkBoxCenterYPx = boxCenterY,
            inkMassCenterXPx = massX,
            inkMassCenterYPx = massY,
            horizontalPeakCount = peaks
        )
    }

    fun relativeLuminance(argb: Int): Double {
        fun channel(v: Int): Double {
            val s = v / 255.0
            return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
        }
        val r = channel(AndroidColor.red(argb))
        val g = channel(AndroidColor.green(argb))
        val b = channel(AndroidColor.blue(argb))
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    fun contrastRatio(argbA: Int, argbB: Int): Double {
        val l1 = relativeLuminance(argbA)
        val l2 = relativeLuminance(argbB)
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    fun isWithinBounds(bounds: DpRect, minWidthDp: Float, minHeightDp: Float): Boolean =
        bounds.width.value >= minWidthDp && bounds.height.value >= minHeightDp

    /**
     * Asserts that no Material 3 ModalBottomSheet (identified via PaneTitle "Bottom Sheet" / pt-BR)
     * is currently mounted in the semantics tree.
     */
    fun assertNoMaterialBottomSheet(compose: ComposeTestRule) {
        val paneNodes = compose.onAllNodes(
            SemanticsMatcher.keyIsDefined(SemanticsProperties.PaneTitle),
            useUnmergedTree = true
        ).fetchSemanticsNodes()
        val hasMaterialBottomSheet = paneNodes.any { node ->
            val title = node.config.getOrNull(SemanticsProperties.PaneTitle).orEmpty()
            title.contains("Bottom Sheet", ignoreCase = true) ||
                title.contains("Página inferior", ignoreCase = true) ||
                title.contains("Folha inferior", ignoreCase = true)
        }
        org.junit.Assert.assertFalse(
            "Expected Liquid Glass sheet/menu instead of Material3 ModalBottomSheet",
            hasMaterialBottomSheet
        )
    }

    fun clickFavoriteComicSlot(compose: ComposeTestRule, slot: Int = 0) {
        compose.onNode(
            (hasTestTag("favorite-comic-$slot") or hasAnyAncestor(hasTestTag("favorite-comic-$slot"))) and hasClickAction()
        ).performClick()
    }
}

/**
 * Shared opaque-box E2E Compose host providing [QuadrinheiroTheme], [LocalLiquidGlassBackdrop],
 * and optionally [LocalLiquidGlassMenuHost] + [LiquidGlassMenuOverlayHost].
 */
@Composable
internal fun E2eThemeHost(
    settings: AppSettings = AppSettings(),
    includeMenuOverlay: Boolean = true,
    backdropBackground: Color? = null,
    onHostViewReady: ((View) -> Unit)? = null,
    content: @Composable () -> Unit
) {
    QuadrinheiroTheme(settings = settings) {
        val hostView = LocalView.current
        onHostViewReady?.invoke(hostView)
        val backdrop = rememberLayerBackdrop()
        val menuHost = remember { LiquidGlassMenuHostState() }
        val resolvedBg = backdropBackground ?: LocalIOS27Theme.current.bgPrimary
        val providers = if (includeMenuOverlay) {
            arrayOf(
                LocalLiquidGlassBackdrop provides backdrop,
                LocalLiquidGlassMenuHost provides menuHost
            )
        } else {
            arrayOf(
                LocalLiquidGlassBackdrop provides backdrop
            )
        }
        CompositionLocalProvider(*providers) {
            Box(Modifier.fillMaxSize()) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(resolvedBg)
                        .layerBackdrop(backdrop)
                ) {
                    content()
                }
                if (includeMenuOverlay) {
                    LiquidGlassMenuOverlayHost(menuHost, backdrop, Modifier.fillMaxSize())
                }
            }
        }
    }
}
