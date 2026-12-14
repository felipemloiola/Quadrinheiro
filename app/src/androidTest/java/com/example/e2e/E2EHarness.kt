package com.example.e2e

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.os.SystemClock
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.test.platform.app.InstrumentationRegistry
import com.example.data.CloudCacheRecovery
import com.example.data.ComicList
import com.example.data.CurationSnapshot
import com.example.data.CurationStorage
import com.example.data.ListComic
import com.example.data.PersonalizedDiscovery
import com.example.data.RecommendationFeedback
import com.example.data.RecommendationReason
import com.example.data.RecommendedComic
import com.example.data.SafeStorage
import com.example.model.AppSettings
import com.example.model.ComicEntry
import com.example.model.ComicMoment
import com.example.model.ReaderProfile
import com.example.model.ReadingStatus
import com.example.model.UserProfile
import com.example.ui.components.LiquidGlassMenuHostState
import com.example.ui.components.LiquidGlassMenuOverlayHost
import com.example.ui.components.LocalLiquidGlassBackdrop
import com.example.ui.components.LocalLiquidGlassMenuHost
import com.example.ui.theme.LocalIOS27Theme
import com.example.ui.theme.QuadrinheiroTheme
import com.example.updates.InAppUpdateDownload
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import org.junit.Assert.assertTrue
import org.junit.rules.ExternalResource
import java.io.File
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Shared E2E fixtures, deterministic offline cover PNG generator, SafeStorage seeding rule,
 * SurfaceFlinger screenshot capture, and pixel-level geometry/contrast inspection helpers.
 */
object E2EFixtures {

    fun ensureLocalCovers(context: Context): Map<String, String> {
        val dir = File(context.cacheDir, "e2e-covers").apply { mkdirs() }
        val specs = listOf(
            Triple("batman_ano_um", 0xFF141E30.toInt(), 0xFF243B55.toInt()),
            Triple("watchmen", 0xFFF7B733.toInt(), 0xFFFC4A1A.toInt()),
            Triple("sandman", 0xFF0F0C29.toInt(), 0xFF302B63.toInt()),
            Triple("marvels", 0xFF8E0E00.toInt(), 0xFF1F1C18.toInt()),
            Triple("maus", 0xFF232526.toInt(), 0xFF414345.toInt()),
            Triple("demolidor", 0xFF93291E.toInt(), 0xFFED213A.toInt()),
            Triple("superman", 0xFF0052D4.toInt(), 0xFF4364F7.toInt()),
            Triple("akira", 0xFFB24592.toInt(), 0xFFF15F79.toInt())
        )
        return specs.associate { (key, topColor, bottomColor) ->
            val file = File(dir, "$key.png")
            if (!file.exists() || file.length() == 0L) {
                val bmp = Bitmap.createBitmap(240, 360, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bmp)
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(0f, 0f, 240f, 360f, topColor, bottomColor, Shader.TileMode.CLAMP)
                }
                canvas.drawRect(0f, 0f, 240f, 360f, bgPaint)
                val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0x55FFFFFF
                    style = Paint.Style.STROKE
                    strokeWidth = 6f
                }
                canvas.drawRect(18f, 18f, 222f, 342f, accentPaint)
                val circlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0x33FFFFFF
                }
                canvas.drawCircle(120f, 155f, 56f, circlePaint)
                val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFFFFFFFF.toInt()
                    textSize = 24f
                    isFakeBoldText = true
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText(key.uppercase().take(10), 120f, 285f, textPaint)
                file.outputStream().use { out ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 95, out)
                }
                bmp.recycle()
            }
            key to file.toURI().toString()
        }
    }

    fun sampleComics(covers: Map<String, String>): List<ComicEntry> {
        val now = 1_760_000_000_000L
        return listOf(
            ComicEntry(
                id = "e2e-batman-ano-um",
                externalId = "cv-e2e-101",
                title = "Batman: Ano Um",
                titlePtBr = "Batman: Ano Um",
                authors = "Frank Miller, David Mazzucchelli",
                publisher = "DC Comics",
                genre = "Super-heróis",
                format = "Encadernado (TPB)",
                releaseYear = 1987,
                pageCount = 144,
                currentPage = 144,
                status = ReadingStatus.READ,
                rating = 5.0f,
                favorite = true,
                tags = listOf("Clássico absoluto", "Roteiro impecável"),
                review = "Obra-prima policial e origem definitiva em Gotham.",
                readDate = "2026-10-12",
                addedAt = "2026-10-01T10:00:00Z",
                coverUrl = covers["batman_ano_um"].orEmpty(),
                synopsis = "O primeiro ano de Bruce Wayne como Batman e a chegada de James Gordon a Gotham.",
                synopsisPtBr = "O primeiro ano de Bruce Wayne como Batman e a chegada de James Gordon a Gotham.",
                sourceLabel = "Comic Vine",
                editionLanguage = "pt",
                moments = listOf(
                    ComicMoment(
                        id = "m-e2e-1",
                        page = 54,
                        tag = "⚡ Momento Épico",
                        note = "Vocês comeram bem. Fizeram festa.",
                        date = "2026-10-12",
                        isSpoiler = false
                    )
                ),
                seriesName = "Batman",
                issueNumber = 1,
                updatedAt = now
            ),
            ComicEntry(
                id = "e2e-watchmen",
                externalId = "cv-e2e-102",
                title = "Watchmen",
                titlePtBr = "Watchmen",
                authors = "Alan Moore, Dave Gibbons",
                publisher = "DC Comics",
                genre = "Graphic Novel",
                format = "Capa Dura",
                releaseYear = 1986,
                pageCount = 416,
                currentPage = 210,
                status = ReadingStatus.READING,
                rating = 4.5f,
                review = "Estrutura narrativa e simetria visual insuperáveis.",
                readDate = "2026-10-15",
                addedAt = "2026-10-02T10:00:00Z",
                coverUrl = covers["watchmen"].orEmpty(),
                synopsis = "Em 1985, ex-vigilantes investigam uma conspiração.",
                synopsisPtBr = "Em 1985, ex-vigilantes investigam uma conspiração.",
                sourceLabel = "Comic Vine",
                editionLanguage = "pt",
                updatedAt = now - 10_000
            ),
            ComicEntry(
                id = "e2e-sandman",
                externalId = "cv-e2e-103",
                title = "Sandman: Prelúdios e Noturnos",
                titlePtBr = "Sandman: Prelúdios e Noturnos",
                authors = "Neil Gaiman, Sam Kieth",
                publisher = "Vertigo",
                genre = "Fantasia",
                format = "Encadernado (TPB)",
                releaseYear = 1989,
                pageCount = 240,
                currentPage = 0,
                status = ReadingStatus.WANT_TO_READ,
                rating = 0f,
                addedAt = "2026-10-03T10:00:00Z",
                coverUrl = covers["sandman"].orEmpty(),
                synopsis = "Morfeu escapa de um cativeiro secular para recuperar seus artefatos.",
                synopsisPtBr = "Morfeu escapa de um cativeiro secular para recuperar seus artefatos.",
                sourceLabel = "Comic Vine",
                editionLanguage = "pt",
                updatedAt = now - 20_000
            ),
            ComicEntry(
                id = "e2e-marvels",
                externalId = "cv-e2e-104",
                title = "Marvels",
                titlePtBr = "Marvels",
                authors = "Kurt Busiek, Alex Ross",
                publisher = "Marvel",
                genre = "Super-heróis",
                format = "Capa Dura",
                releaseYear = 1994,
                pageCount = 224,
                currentPage = 224,
                status = ReadingStatus.READ,
                rating = 4.5f,
                review = "Pintura fotorrealista sob o olhar do repórter Phil Sheldon.",
                readDate = "2026-09-20",
                addedAt = "2026-09-18T10:00:00Z",
                coverUrl = covers["marvels"].orEmpty(),
                synopsis = "A era das maravilhas pelos olhos de um fotógrafo comum.",
                synopsisPtBr = "A era das maravilhas pelos olhos de um fotógrafo comum.",
                sourceLabel = "Comic Vine",
                editionLanguage = "pt",
                updatedAt = now - 30_000
            ),
            ComicEntry(
                id = "e2e-maus",
                externalId = "cv-e2e-105",
                title = "Maus",
                titlePtBr = "Maus",
                authors = "Art Spiegelman",
                publisher = "Quadrinhos na Cia",
                genre = "Biografia",
                format = "Encadernado (TPB)",
                releaseYear = 1991,
                pageCount = 296,
                currentPage = 296,
                status = ReadingStatus.READ,
                rating = 5.0f,
                readDate = "2026-09-10",
                addedAt = "2026-09-05T10:00:00Z",
                coverUrl = covers["maus"].orEmpty(),
                sourceLabel = "Comic Vine",
                editionLanguage = "pt",
                updatedAt = now - 40_000
            ),
            ComicEntry(
                id = "e2e-demolidor",
                externalId = "cv-e2e-106",
                title = "Demolidor: A Queda de Murdock",
                titlePtBr = "Demolidor: A Queda de Murdock",
                authors = "Frank Miller, David Mazzucchelli",
                publisher = "Marvel",
                genre = "Super-heróis",
                format = "Encadernado (TPB)",
                releaseYear = 1986,
                pageCount = 224,
                currentPage = 224,
                status = ReadingStatus.READ,
                rating = 5.0f,
                readDate = "2026-08-25",
                addedAt = "2026-08-20T10:00:00Z",
                coverUrl = covers["demolidor"].orEmpty(),
                sourceLabel = "Comic Vine",
                editionLanguage = "pt",
                updatedAt = now - 50_000
            )
        ) + (1..8).map { idx ->
            val coverKeys = listOf("superman", "akira", "batman_ano_um", "watchmen", "sandman", "marvels", "maus", "demolidor")
            ComicEntry(
                id = "e2e-extra-$idx",
                externalId = "cv-e2e-20$idx",
                title = "Coleção Clássica Vol. $idx",
                titlePtBr = "Coleção Clássica Vol. $idx",
                authors = "Autor Exemplo $idx",
                publisher = if (idx % 2 == 0) "DC Comics" else "Marvel",
                genre = "Graphic Novel",
                format = "Encadernado (TPB)",
                releaseYear = 2015 + idx,
                pageCount = 160 + idx * 12,
                currentPage = 160 + idx * 12,
                status = ReadingStatus.READ,
                rating = 4.0f,
                readDate = "2026-08-0$idx",
                addedAt = "2026-08-0${idx}T09:00:00Z",
                coverUrl = covers[coverKeys[idx - 1]].orEmpty(),
                sourceLabel = "Comic Vine",
                editionLanguage = "pt",
                updatedAt = now - 60_000L - idx * 1000L
            )
        }
    }

    fun sampleRecommendations(covers: Map<String, String>): List<RecommendedComic> {
        val coverKeys = listOf("superman", "akira", "sandman", "marvels", "demolidor", "watchmen")
        return (1..12).map { idx ->
            val key = coverKeys[(idx - 1) % coverKeys.size]
            val comic = ComicEntry(
                id = "rec-e2e-$idx",
                externalId = "cv-rec-90$idx",
                title = "Sugestão Essencial $idx",
                titlePtBr = "Sugestão Essencial $idx",
                authors = "Frank Miller",
                publisher = if (idx % 2 == 0) "DC Comics" else "Vertigo",
                genre = "Graphic Novel",
                format = "Encadernado (TPB)",
                releaseYear = 2010 + idx,
                pageCount = 180,
                status = ReadingStatus.WANT_TO_READ,
                coverUrl = covers[key].orEmpty(),
                synopsis = "Uma recomendação curada em português para testes visuais.",
                synopsisPtBr = "Uma recomendação curada em português para testes visuais.",
                sourceLabel = "Comic Vine",
                editionLanguage = "pt"
            )
            RecommendedComic(
                comic = comic,
                reasonLabel = "Porque você leu Batman: Ano Um",
                score = 95 - idx,
                signalSource = "library",
                explanation = RecommendationReason(
                    kind = "author",
                    reference = "Batman: Ano Um",
                    detail = "Mesmo roteirista e clima urbano de investigação."
                )
            )
        }
    }

    fun sampleLists(comics: List<ComicEntry>): List<ComicList> {
        val items = comics.take(4).map { ListComic.from(it) }
        return listOf(
            ComicList(
                id = "11111111-1111-4111-8111-111111111111",
                name = "Clássicos Essenciais",
                description = "Seleção curada para releitura em 2026.",
                ranked = true,
                items = items,
                revision = 1L,
                coverKey = items.firstOrNull()?.key.orEmpty(),
                featuredAt = 100L
            ),
            ComicList(
                id = "22222222-2222-4222-8222-222222222222",
                name = "Leituras de Fim de Semana",
                description = "Encadernados curtos e fechados.",
                ranked = false,
                items = items.take(2),
                revision = 1L,
                coverKey = items.firstOrNull()?.key.orEmpty(),
                featuredAt = 0L
            )
        )
    }

    fun defaultProfile(): ReaderProfile = ReaderProfile(
        name = "Felipe Leitor",
        handle = "@felipe_e2e",
        bio = "Colecionador de graphic novels e encadernados clássicos.",
        favoriteUniverse = "DC / Vertigo",
        yearlyGoal = 24,
        dailyPagesGoal = 30,
        showGoalOnHome = true,
        activeReadingComicId = "e2e-watchmen"
    )

    fun defaultSettings(
        darkTheme: Boolean = true,
        reduceMotion: Boolean = false,
        reduceTransparency: Boolean = false
    ): AppSettings = AppSettings(
        themeId = "SYSTEM_MONO",
        colorScheme = if (darkTheme) "dark" else "light",
        reduceMotion = reduceMotion,
        reduceTransparency = reduceTransparency,
        profileFavoriteComicIds = emptyList(),
        profileFavoriteCharacters = emptyList()
    )
}

class E2ESeedRule(
    private val darkTheme: Boolean = true,
    private val completedWelcomeIntro: Boolean = true,
    private val guestMode: Boolean = true,
    private val authenticatedUid: String? = null,
    private val reduceMotion: Boolean = false,
    private val reduceTransparency: Boolean = false,
    private val seedLists: Boolean = true,
    private val seedRecommendations: Boolean = true,
    private val triggerCloudRecovery: Boolean = false,
    private val prepareSuggestions: ((Context, List<RecommendedComic>) -> List<RecommendedComic>)? = null
) : ExternalResource() {

    lateinit var covers: Map<String, String>
        private set
    lateinit var seededComics: List<ComicEntry>
        private set
    lateinit var seededProfile: ReaderProfile
        private set
    lateinit var seededSettings: AppSettings
        private set
    lateinit var seededRecommendations: List<RecommendedComic>
        private set
    private var recoveryFixture: File? = null

    override fun before() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        CloudCacheRecovery.resetForTests()
        InAppUpdateDownload.load(context)?.let { InAppUpdateDownload.cancel(context, it) }

        covers = E2EFixtures.ensureLocalCovers(context)
        seededComics = E2EFixtures.sampleComics(covers)
        seededProfile = E2EFixtures.defaultProfile()
        seededSettings = E2EFixtures.defaultSettings(
            darkTheme = darkTheme,
            reduceMotion = reduceMotion,
            reduceTransparency = reduceTransparency
        )
        val suggested = E2EFixtures.sampleRecommendations(covers)
        seededRecommendations = prepareSuggestions?.invoke(context, suggested) ?: suggested

        val storage = SafeStorage(context)
        storage.clearAuthSession()
        storage.removeItem("profile_showcase_guest_local")
        storage.setCompletedWelcomeIntro(completedWelcomeIntro)

        val ownerUid = when {
            authenticatedUid != null -> {
                storage.saveAuthSession(
                    UserProfile(
                        uid = authenticatedUid,
                        displayName = seededProfile.name,
                        email = "e2e@quadrinheiro.test",
                        isGuest = false,
                        provider = "email"
                    )
                )
                authenticatedUid
            }
            guestMode -> {
                storage.setGuestMode(true)
                "guest_local"
            }
            else -> "guest_local"
        }

        storage.saveState(seededComics, seededProfile, seededSettings, ownerUid = ownerUid)

        if (seedLists) {
            CurationStorage(context).save(
                ownerUid,
                CurationSnapshot(
                    lists = E2EFixtures.sampleLists(seededComics),
                    feedback = RecommendationFeedback()
                )
            )
        }

        if (seedRecommendations) {
            val fingerprint = PersonalizedDiscovery.computeCanonicalTasteFingerprint(
                library = seededComics,
                settings = seededSettings,
                favoriteUniverse = seededProfile.favoriteUniverse,
                feedback = RecommendationFeedback()
            )
            storage.saveAccountRecommendationsSnapshot(
                ownerUid = ownerUid,
                tasteFingerprint = fingerprint,
                items = seededRecommendations,
                libraryCount = seededComics.size,
                favoriteUniverse = seededProfile.favoriteUniverse
            )
        }

        if (triggerCloudRecovery) {
            val dbName = "firestore.e2e-recovery." + context.getString(com.example.R.string.firestore_database_id)
            val f = context.getDatabasePath(dbName)
            f.parentFile?.mkdirs()
            java.io.RandomAccessFile(f, "rw").use {
                it.setLength(CloudCacheRecovery.reviewThresholdBytes(Runtime.getRuntime().maxMemory()) + 1L)
            }
            recoveryFixture = f
        }
    }

    override fun after() {
        recoveryFixture?.delete()
        CloudCacheRecovery.resetForTests()
    }
}

/** Test-only hosts use ComponentActivity, so they lack MainActivity's
 * first-draw callback. Restore its previous value between suites. */
class IsolatedBackdropFrameRule : org.junit.rules.ExternalResource() {
    private var previous = false
    override fun before() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val gate = com.kyant.backdrop.BackdropFirstFrameGate
            previous = gate.firstFrameReady
            gate.firstFrameReady = true
        }
    }
    override fun after() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            com.kyant.backdrop.BackdropFirstFrameGate.firstFrameReady = previous
        }
    }
}

object ScreenshotCapture {
    fun outputDir(context: Context): File =
        (context.getExternalFilesDir("e2e-screenshots") ?: File(context.filesDir, "e2e-screenshots")).apply { mkdirs() }

    fun capture(compose: ComposeTestRule, name: String, settleMs: Long = 500L): File {
        compose.waitForIdle()
        if (settleMs > 0L) SystemClock.sleep(settleMs)
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val bitmap = checkNotNull(instrumentation.uiAutomation.takeScreenshot()) {
            "uiAutomation.takeScreenshot() returned null for $name"
        }
        val cleanName = name.removeSuffix(".png")
        val outFile = File(outputDir(instrumentation.targetContext), "$cleanName.png")
        try {
            outFile.outputStream().use { stream ->
                assertTrue("Failed to compress screenshot $cleanName", bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream))
            }
        } finally {
            bitmap.recycle()
        }
        Log.i("E2EScreenshot", "E2E_SCREENSHOT=${outFile.absolutePath}")
        return outFile
    }

    fun takeBitmap(compose: ComposeTestRule, settleMs: Long = 350L): Bitmap {
        compose.waitForIdle()
        if (settleMs > 0L) SystemClock.sleep(settleMs)
        return checkNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()) {
            "uiAutomation.takeScreenshot() returned null"
        }
    }

    /** Saves the display only when a painted route marker agrees with its Compose window in two frames. */
    fun captureVerified(
        compose: ComposeTestRule,
        name: String,
        root: SemanticsNodeInteraction,
        marker: SemanticsNodeInteraction,
        theme: String? = null
    ): File {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val automation = instrumentation.uiAutomation
        val context = instrumentation.targetContext
        val directory = File(outputDir(context), InstrumentationRegistry.getArguments().getString("captureRun", "verified"))
            .apply { mkdirs() }
        var previous: IntArray? = null
        var display: Bitmap? = null
        var window: Bitmap? = null
        var captureFailure: Throwable? = null
        var comparison = "No screen frame available"
        fun captureRegion(region: SemanticsNodeInteraction): ImageBitmap? {
            return try {
                region.captureToImage()
            } catch (timeout: ComposeTimeoutException) {
                captureFailure = timeout
                null
            } catch (failure: AssertionError) {
                if (failure.message != "Failed waiting for PixelCopy!") throw failure
                captureFailure = failure
                null
            }
        }
        val deadline = SystemClock.uptimeMillis() + 8_000L
        while (SystemClock.uptimeMillis() < deadline) {
            compose.waitForIdle()
            val node = marker.assertIsDisplayed().fetchSemanticsNode()
            val origin = compose.runOnIdle {
                val coordinates = node.layoutInfo.coordinates
                node.boundsInWindow.topLeft + coordinates.localToScreen(Offset.Zero) - coordinates.localToWindow(Offset.Zero)
            }
            val markerImage = captureRegion(marker)
            if (markerImage == null) {
                previous = null
                continue
            }
            val local = markerImage.toPixelMap()
            val candidate = automation.takeScreenshot() ?: continue
            val left = origin.x.roundToInt()
            val top = origin.y.roundToInt()
            val active = automation.rootInActiveWindow
            val windowPackage = active?.packageName?.toString()
            active?.recycle()
            comparison = "window=$windowPackage marker=($left,$top)"
            if (windowPackage == context.packageName && left >= 0 && top >= 0 &&
                left + local.width <= candidate.width && top + local.height <= candidate.height
            ) {
                val points = IntArray(32 * 12)
                var matching = 0
                var lo = 1f
                var hi = 0f
                for (row in 0 until 12) for (column in 0 until 32) {
                    val x = ((column + .5f) * local.width / 32).toInt()
                    val y = ((row + .5f) * local.height / 12).toInt()
                    val expected = local[x, y]
                    val luma = expected.luminance()
                    lo = minOf(lo, luma)
                    hi = maxOf(hi, luma)
                    val pixel = candidate.getPixel(left + x, top + y)
                    points[row * 32 + column] = pixel
                    if (rgbNear(pixel, expected)) matching++
                }
                comparison += " matched=$matching/384 contrast=" + (hi - lo)
                if (hi - lo >= .18f && matching >= points.size * .90f) {
                    if (previous?.contentEquals(points) == true) {
                        val capturedWindow = captureRegion(root)
                        if (capturedWindow != null) {
                            window = capturedWindow.asAndroidBitmap()
                            display = candidate
                            break
                        }
                    }
                    previous = points
                } else previous = null
            } else previous = null
            candidate.recycle()
            SystemClock.sleep(120)
        }
        val verified = display ?: run {
            automation.takeScreenshot()?.let { screen ->
                File(directory, "$name-unverified-display.png").outputStream().use {
                    screen.compress(Bitmap.CompressFormat.PNG, 100, it)
                }
                screen.recycle()
            }
            captureRegion(root)?.let { region ->
                File(directory, "$name-unverified-window.png").outputStream().use {
                    region.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
                }
            }
            throw IllegalStateException("Display and Compose route marker did not stabilize for $name ($comparison)", captureFailure)
        }
        val windowImage = checkNotNull(window)
        val file = File(directory, "$name.png")
        try {
            file.outputStream().use { check(verified.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            File(directory, "$name-window.png").outputStream().use {
                check(windowImage.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
            val ime = automation.executeShellCommand("dumpsys input_method").let { fd ->
                android.os.ParcelFileDescriptor.AutoCloseInputStream(fd).bufferedReader().useLines { lines ->
                    lines.firstOrNull { it.contains("mInputShown=") }?.substringAfter("mInputShown=")?.substringBefore(' ')
                }
            }
            File(directory, "$name.txt").writeText(
                "route=$name\npackage=${context.packageName}\ntheme=${theme ?: "fixture"}\n" +
                    "display=${verified.width}x${verified.height}\nwindow=${windowImage.width}x${windowImage.height}\n" +
                    "fontScale=${context.resources.configuration.fontScale}\ndensity=${context.resources.displayMetrics.densityDpi}\nime=$ime\n"
            )
            Log.i("E2EScreenshot", "E2E_SCREENSHOT=${file.absolutePath}")
            return file
        } finally {
            verified.recycle()
            windowImage.recycle()
        }
    }

    private fun rgbNear(argb: Int, other: Color): Boolean =
        abs(android.graphics.Color.red(argb) - other.red * 255) < 16 &&
            abs(android.graphics.Color.green(argb) - other.green * 255) < 16 &&
            abs(android.graphics.Color.blue(argb) - other.blue * 255) < 16
}

internal fun SemanticsNodeInteraction.assertCompleteLabel(singleLine: Boolean = false) {
    performSemanticsAction(SemanticsActions.GetTextLayoutResult) { getLayout ->
        val results = mutableListOf<TextLayoutResult>()
        check(getLayout(results) && results.isNotEmpty()) { "Text layout not available" }
        for (layout in results) {
            val label = layout.layoutInput.text.text.trimEnd()
            val end = layout.getLineEnd(layout.lineCount - 1, visibleEnd = true)
            assertTrue("Label '$label', visible through $end, ${layout.lineCount} lines, ${layout.size}",
                end >= label.length && (0 until layout.lineCount).none(layout::isLineEllipsized) &&
                    (!singleLine || layout.lineCount == 1))
        }
    }
}

data class InkBounds(
    val minX: Int,
    val minY: Int,
    val maxX: Int,
    val maxY: Int,
    val inkCount: Int,
    val width: Int,
    val height: Int,
    val centerX: Float,
    val centerY: Float,
    val containerWidth: Int,
    val containerHeight: Int,
    val inkMassCenterY: Float = centerY
) {
    val containerCenterX: Float get() = (containerWidth - 1) / 2f
    val containerCenterY: Float get() = (containerHeight - 1) / 2f
}

object PixelInspector {
    /** Capture the displayed window for dialog actions. A forced redraw of a
     * dormant compose layer can time out on a software-rendered emulator. */
    fun displayedIconInk(compose: ComposeTestRule, node: SemanticsNodeInteraction): InkBounds {
        compose.waitForIdle()
        val target = node.assertIsDisplayed().fetchSemanticsNode()
        val screenBounds = compose.runOnIdle {
            val coords = target.layoutInfo.coordinates
            check(coords.isAttached)
            target.boundsInWindow.translate(coords.localToScreen(Offset.Zero) - coords.localToWindow(Offset.Zero))
        }
        val display = ScreenshotCapture.takeBitmap(compose)
        try {
            check(screenBounds.width > 0 && screenBounds.height > 0 &&
                screenBounds.left >= 0 && screenBounds.top >= 0 &&
                screenBounds.right <= display.width && screenBounds.bottom <= display.height)
            return analyzeWindowCropInk(display, screenBounds)
        } finally {
            display.recycle()
        }
    }

    fun analyzeCircularIconInk(node: SemanticsNodeInteraction): InkBounds {
        val image = node.captureToImage()
        val map = image.toPixelMap()
        val w = map.width
        val h = map.height
        val cx = (w - 1) / 2f
        val cy = (h - 1) / 2f
        val minDim = min(w, h).toFloat()

        // Sample the inner ring clear of the outer circular bezel/highlight and inner icon.
        val ringRMin = minDim * 0.35f
        val ringRMax = minDim * 0.42f
        val bgRs = mutableListOf<Float>()
        val bgGs = mutableListOf<Float>()
        val bgBs = mutableListOf<Float>()
        for (y in 0 until h) {
            for (x in 0 until w) {
                val dist = hypot((x - cx).toDouble(), (y - cy).toDouble()).toFloat()
                if (dist in ringRMin..ringRMax) {
                    val c = map[x, y]
                    bgRs += c.red
                    bgGs += c.green
                    bgBs += c.blue
                }
            }
        }
        bgRs.sort(); bgGs.sort(); bgBs.sort()
        val bgR = if (bgRs.isNotEmpty()) bgRs[bgRs.size / 2] else 0f
        val bgG = if (bgGs.isNotEmpty()) bgGs[bgGs.size / 2] else 0f
        val bgB = if (bgBs.isNotEmpty()) bgBs[bgBs.size / 2] else 0f

        // Scan inner glyph zone only (radius <= 0.31 * minDim)
        val glyphRMax = minDim * 0.31f
        var minX = w
        var minY = h
        var maxX = -1
        var maxY = -1
        var mass = 0.0
        var momentY = 0.0
        var count = 0
        for (y in 0 until h) {
            for (x in 0 until w) {
                val dist = hypot((x - cx).toDouble(), (y - cy).toDouble()).toFloat()
                if (dist <= glyphRMax) {
                    val c = map[x, y]
                    val dr = c.red - bgR
                    val dg = c.green - bgG
                    val db = c.blue - bgB
                    val delta = sqrt((dr * dr + dg * dg + db * db).toDouble()).toFloat()
                    if (delta > 0.16f) {
                        count++
                        mass += delta
                        momentY += y * delta.toDouble()
                        if (x < minX) minX = x
                        if (x > maxX) maxX = x
                        if (y < minY) minY = y
                        if (y > maxY) maxY = y
                    }
                }
            }
        }
        val boxW = if (maxX >= minX) maxX - minX + 1 else 0
        val boxH = if (maxY >= minY) maxY - minY + 1 else 0
        val inkCenterX = if (maxX >= minX) (minX + maxX) / 2f else cx
        val inkCenterY = if (maxY >= minY) (minY + maxY) / 2f else cy
        return InkBounds(minX, minY, maxX, maxY, count, boxW, boxH, inkCenterX, inkCenterY, w, h,
            if (mass > 0) (momentY / mass).toFloat() else cy)
    }

    fun analyzeWindowCropInk(screenshot: Bitmap, boundsInWindow: Rect): InkBounds {
        val left = boundsInWindow.left.roundToInt().coerceIn(0, screenshot.width - 1)
        val top = boundsInWindow.top.roundToInt().coerceIn(0, screenshot.height - 1)
        val right = boundsInWindow.right.roundToInt().coerceIn(left + 1, screenshot.width)
        val bottom = boundsInWindow.bottom.roundToInt().coerceIn(top + 1, screenshot.height)
        val w = right - left
        val h = bottom - top
        val cx = (w - 1) / 2f
        val cy = (h - 1) / 2f
        val minDim = min(w, h).toFloat()
        val ringRMin = minDim * 0.35f
        val ringRMax = minDim * 0.42f
        val bgRs = mutableListOf<Int>()
        val bgGs = mutableListOf<Int>()
        val bgBs = mutableListOf<Int>()
        for (y in 0 until h) {
            for (x in 0 until w) {
                val dist = hypot((x - cx).toDouble(), (y - cy).toDouble()).toFloat()
                if (dist in ringRMin..ringRMax) {
                    val p = screenshot.getPixel(left + x, top + y)
                    bgRs += android.graphics.Color.red(p)
                    bgGs += android.graphics.Color.green(p)
                    bgBs += android.graphics.Color.blue(p)
                }
            }
        }
        bgRs.sort(); bgGs.sort(); bgBs.sort()
        val bgR = if (bgRs.isNotEmpty()) bgRs[bgRs.size / 2] else 0
        val bgG = if (bgGs.isNotEmpty()) bgGs[bgGs.size / 2] else 0
        val bgB = if (bgBs.isNotEmpty()) bgBs[bgBs.size / 2] else 0

        val glyphRMax = minDim * 0.31f
        var minX = w
        var minY = h
        var maxX = -1
        var maxY = -1
        var count = 0
        for (y in 0 until h) {
            for (x in 0 until w) {
                val dist = hypot((x - cx).toDouble(), (y - cy).toDouble()).toFloat()
                if (dist <= glyphRMax) {
                    val p = screenshot.getPixel(left + x, top + y)
                    val dr = (android.graphics.Color.red(p) - bgR) / 255f
                    val dg = (android.graphics.Color.green(p) - bgG) / 255f
                    val db = (android.graphics.Color.blue(p) - bgB) / 255f
                    val delta = sqrt((dr * dr + dg * dg + db * db).toDouble()).toFloat()
                    if (delta > 0.16f) {
                        count++
                        if (x < minX) minX = x
                        if (x > maxX) maxX = x
                        if (y < minY) minY = y
                        if (y > maxY) maxY = y
                    }
                }
            }
        }
        val boxW = if (maxX >= minX) maxX - minX + 1 else 0
        val boxH = if (maxY >= minY) maxY - minY + 1 else 0
        val inkCenterX = if (maxX >= minX) (minX + maxX) / 2f else cx
        val inkCenterY = if (maxY >= minY) (minY + maxY) / 2f else cy
        return InkBounds(minX, minY, maxX, maxY, count, boxW, boxH, inkCenterX, inkCenterY, w, h)
    }

    fun pixelLuminance(argb: Int): Float = Color(argb).luminance()

    fun contrastRatio(a: Color, b: Color): Float {
        val la = a.luminance()
        val lb = b.luminance()
        return (max(la, lb) + 0.05f) / (min(la, lb) + 0.05f)
    }

    fun assertNoDarkScrimOutsideBounds(
        compose: ComposeTestRule,
        menuBoundsInRoot: Rect,
        minOutsideLuminance: Float = 0.90f
    ) {
        val pixels = compose.onAllNodes(androidx.compose.ui.test.isRoot())[0].captureToImage().toPixelMap()
        val probePoints = listOf(
            (menuBoundsInRoot.left - 24f).roundToInt() to (menuBoundsInRoot.top - 24f).roundToInt(),
            20 to 20,
            (pixels.width - 24) to 24,
            20 to (pixels.height - 24)
        ).filter { (x, y) ->
            x in 0 until pixels.width &&
                y in 0 until pixels.height &&
                (x < menuBoundsInRoot.left || x > menuBoundsInRoot.right || y < menuBoundsInRoot.top || y > menuBoundsInRoot.bottom)
        }
        assertTrue("Expected at least one outside probe point", probePoints.isNotEmpty())
        for ((px, py) in probePoints) {
            val lum = pixels[px, py].luminance()
            assertTrue(
                "Expected no dark scrim at ($px,$py) outside menu bounds; luminance=$lum < $minOutsideLuminance",
                lum >= minOutsideLuminance
            )
        }
    }

    fun horizontalDotPeaksCount(node: SemanticsNodeInteraction): Int {
        val image = node.captureToImage()
        val map = image.toPixelMap()
        val w = map.width
        val h = map.height
        val cx = (w - 1) / 2f
        val cy = (h - 1) / 2f
        val minDim = min(w, h).toFloat()
        val ringRMin = minDim * 0.35f
        val ringRMax = minDim * 0.42f
        val bgRs = mutableListOf<Float>()
        val bgGs = mutableListOf<Float>()
        val bgBs = mutableListOf<Float>()
        for (y in 0 until h) {
            for (x in 0 until w) {
                val dist = hypot((x - cx).toDouble(), (y - cy).toDouble()).toFloat()
                if (dist in ringRMin..ringRMax) {
                    val c = map[x, y]
                    bgRs += c.red; bgGs += c.green; bgBs += c.blue
                }
            }
        }
        bgRs.sort(); bgGs.sort(); bgBs.sort()
        val bgR = if (bgRs.isNotEmpty()) bgRs[bgRs.size / 2] else 0f
        val bgG = if (bgGs.isNotEmpty()) bgGs[bgGs.size / 2] else 0f
        val bgB = if (bgBs.isNotEmpty()) bgBs[bgBs.size / 2] else 0f

        val glyphRMax = minDim * 0.31f
        val activeColumns = BooleanArray(w)
        for (x in 0 until w) {
            for (y in 0 until h) {
                val dist = hypot((x - cx).toDouble(), (y - cy).toDouble()).toFloat()
                if (dist <= glyphRMax) {
                    val c = map[x, y]
                    val dr = c.red - bgR
                    val dg = c.green - bgG
                    val db = c.blue - bgB
                    if (sqrt((dr * dr + dg * dg + db * db).toDouble()) > 0.16) {
                        activeColumns[x] = true
                        break
                    }
                }
            }
        }
        var transitions = 0
        var inSegment = false
        for (x in 0 until w) {
            if (activeColumns[x] && !inSegment) {
                transitions++
                inSegment = true
            } else if (!activeColumns[x]) {
                inSegment = false
            }
        }
        return transitions
    }
}

@Composable
internal fun LiquidGlassTestShell(
    appSettings: AppSettings = AppSettings(colorScheme = "dark"),
    backdropColor: Color? = null,
    provideMenuHost: Boolean = true,
    captureContent: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    QuadrinheiroTheme(settings = appSettings) {
        val theme = LocalIOS27Theme.current
        val backdrop = rememberLayerBackdrop()
        val menuHost = remember { LiquidGlassMenuHostState() }
        val bg = backdropColor ?: theme.bgPrimary
        val body: @Composable () -> Unit = {
            Box(Modifier.fillMaxSize()) {
                val recordedBackground = Modifier.fillMaxSize().background(bg)
                    .layerBackdrop(backdrop, reuseRecordedContent = true, freezeSnapshot = menuHost.currentRequest != null)
                if (captureContent) {
                    Box(recordedBackground, content = content)
                } else {
                    // A control that samples this backdrop must be outside its recorded subtree.
                    Box(recordedBackground)
                    Box(Modifier.fillMaxSize(), content = content)
                }
                if (provideMenuHost) {
                    LiquidGlassMenuOverlayHost(menuHost, backdrop, Modifier.matchParentSize())
                }
            }
        }
        if (provideMenuHost) {
            CompositionLocalProvider(
                LocalLiquidGlassBackdrop provides backdrop,
                LocalLiquidGlassMenuHost provides menuHost
            ) {
                body()
            }
        } else {
            CompositionLocalProvider(
                LocalLiquidGlassBackdrop provides backdrop
            ) {
                body()
            }
        }
    }
}
