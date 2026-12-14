package com.example.e2e

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.CloudUserPreferences
import com.example.data.OnlineFirestorePolicy
import com.example.model.AppSettings
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MemoryCacheSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class E2eR4InvariantsTest {

    private fun locateRepoRoot(): File {
        var dir: File? = File(System.getProperty("user.dir") ?: ".").canonicalFile
        while (dir != null) {
            if (File(dir, "app/build.gradle.kts").isFile && File(dir, ".github/scripts/configure_android_release.py").isFile) {
                return dir
            }
            dir = dir.parentFile
        }
        error("Could not locate repository root from user.dir=${System.getProperty("user.dir")}")
    }

    private fun readNormalized(file: File): String =
        file.readText(Charsets.UTF_8).replace("\r\n", "\n")

    private fun countOccurrences(haystack: String, needle: String): Int {
        var idx = 0
        var count = 0
        while (true) {
            val found = haystack.indexOf(needle, idx)
            if (found < 0) break
            count++
            idx = found + needle.length
        }
        return count
    }

    // =========================================================================
    // F13 — R4 Technical Invariants & CI Anchors (5 T1 + 5 T2)
    // =========================================================================

    @Test
    fun f13_t1_appBuildGradleMaintainsMinSdk24AndCiVersionAnchors() {
        val root = locateRepoRoot()
        val gradle = readNormalized(File(root, "app/build.gradle.kts"))
        assertTrue("minSdk must remain 24", gradle.contains("minSdk = 24"))
        assertEquals(
            "CI versionCode/versionName anchor must be unique",
            1,
            countOccurrences(gradle, "providers.gradleProperty(\"releaseVersionCode\")")
        )
        assertEquals(
            "CI keystore storeFile anchor must be unique",
            1,
            countOccurrences(gradle, "      storeFile = file(keystorePath)")
        )
    }

    @Test
    fun f13_t1_mainActivityAndSettingsScreenPreserveAppUpdatesAnchors() {
        val root = locateRepoRoot()
        val mainActivity = readNormalized(File(root, "app/src/main/java/com/example/MainActivity.kt"))
        val settingsScreen = readNormalized(File(root, "app/src/main/java/com/example/ui/screens/SettingsScreen.kt"))

        assertEquals(
            "MainActivity must keep unique QuadrinheiroTheme(settings = appSettings) { anchor",
            1,
            countOccurrences(mainActivity, "    QuadrinheiroTheme(settings = appSettings) {")
        )
        val patch = readNormalized(File(root, ".github/scripts/configure_android_release.py"))
        assertTrue(mainActivity.contains("com.example.updates.AppUpdatePrompt()") ||
            patch.contains("com.example.updates.AppUpdatePrompt()"))
        assertTrue(settingsScreen.contains("com.example.updates.CheckForUpdatesButton()") ||
            (settingsScreen.contains("SETTINGS_LOGO_ADAPTIVE_V8") &&
                patch.contains("com.example.updates.CheckForUpdatesButton()")))
    }

    @Test
    fun f13_t1_configureAndroidReleaseScriptMatchesAllAnchors() {
        val root = locateRepoRoot()
        val gradle = readNormalized(File(root, "app/build.gradle.kts"))
        val mainActivity = readNormalized(File(root, "app/src/main/java/com/example/MainActivity.kt"))
        val settingsScreen = readNormalized(File(root, "app/src/main/java/com/example/ui/screens/SettingsScreen.kt"))

        // Verify each patch block in configure_android_release.py would succeed (either marker present or anchor unique)
        assertTrue(
            gradle.contains("SIGNED_RELEASE_VERSION_V1") ||
                (countOccurrences(gradle, "    versionCode = 1\n    versionName = \"1.0\"") == 1 &&
                    countOccurrences(gradle, "      storeFile = file(keystorePath)") == 1)
        )
        assertTrue(
            mainActivity.contains("APP_UPDATES_HOST_V1") ||
                countOccurrences(mainActivity, "    QuadrinheiroTheme(settings = appSettings) {") == 1
        )
        assertTrue(
            settingsScreen.contains("APP_UPDATES_SETTINGS_V1") ||
                countOccurrences(settingsScreen, "                    QuadrinheiroLogo(\n                        // SETTINGS_LOGO_ADAPTIVE_V8") == 1
        )
    }

    @Test
    fun f13_t1_onlineFirestorePolicyEnforcesMemoryCacheSettingsIdempotently() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val app = FirebaseApp.initializeApp(
            context,
            FirebaseOptions.Builder()
                .setProjectId("e2e-online-policy")
                .setApplicationId("1:999:android:e2e")
                .setApiKey("fake-test-key")
                .build(),
            "e2e-online-policy-test"
        )
        try {
            val db = FirebaseFirestore.getInstance(app)
            OnlineFirestorePolicy.configure(db)
            OnlineFirestorePolicy.configure(db)
            assertTrue(
                "OnlineFirestorePolicy must enforce MemoryCacheSettings",
                db.firestoreSettings.cacheSettings is MemoryCacheSettings
            )
        } finally {
            app.delete()
        }
    }

    @Test
    fun f13_t1_cloudUserPreferencesDeclaredFieldCountDoesNotExceed45() {
        val declaredCount = CloudUserPreferences::class.java.declaredFields.count {
            !it.isSynthetic && it.name != "Companion"
        }
        assertTrue(
            "CloudUserPreferences must declare <= 45 fields for Firestore compatibility (found $declaredCount)",
            declaredCount <= 45
        )
    }

    @Test
    fun f13_t2_cloudUserPreferencesRoundTripsAllSettingsFieldsWithoutDataLoss() {
        val original = AppSettings(
            profileBannerUrl = "https://example.org/banner.jpg",
            profileFavoriteComicIds = listOf("c1", "c2"),
            profileFavoriteCharacters = listOf("Batman", "Sandman"),
            themeId = "oceanBlue",
            colorScheme = "dark",
            glassLevel = 42,
            glassVariant = "clear",
            edgeRefraction = false,
            glassIntensity = 1.4f,
            glassBlurIntensity = 1.6f,
            enableLensRefraction = false,
            enableChromaticAberration = false,
            glassOpacity = 1.15f,
            backgroundExtension = false,
            showBottomAccessory = false,
            showReadingNowBar = true,
            showFloatingMenu = true,
            minimizeTabBarOnScroll = false,
            reduceTransparency = true,
            increaseContrast = true,
            boldText = true,
            dynamicTypeScale = 115,
            reduceMotion = true,
            onOffLabels = true,
            shelfColumns = 4,
            showProgressOnCovers = false,
            showRatingsOnGrid = false,
            spine3dEffect = false,
            defaultShelfSort = "RATING",
            shelfLayout = "list",
            defaultFormat = "Manga Tankobon",
            searchLanguage = "ALL",
            searchProvider = "BOOKS",
            hdCovers = false,
            aiRecommendationsEnabled = false,
            spoilerProtection = true,
            halfStarRatings = false,
            allowRereads = false,
            autoFillReadDate = false,
            showPagesInDiary = false,
            shareStarsMatchTheme = false,
            settingsUpdatedAt = 1_760_000_000_000L,
            launcherIconMode = "orange",
            quickReviewTags = listOf("Clássico", "Essencial")
        )
        val roundTripped = CloudUserPreferences.fromAppSettings(original).toAppSettings()
        assertEquals(original, roundTripped)
    }

    @Test
    fun f13_t2_cloudUserPreferencesBoundsFavoritesAndTruncatesOversizedValues() {
        val cloud = CloudUserPreferences.fromAppSettings(
            AppSettings(
                profileFavoriteComicIds = listOf("a", "a", "b", "c", "d", "e", "f"),
                profileFavoriteCharacters = listOf("", "Batman", "Batman", "X".repeat(120), "Magali", "Luffy", "Goku")
            )
        )
        assertEquals(listOf("a", "b", "c", "d"), cloud.profileFavoriteComicIds)
        assertEquals(4, cloud.profileFavoriteCharacters.size)
        assertTrue(cloud.profileFavoriteCharacters.all { it.length in 1..60 })
    }

    @Test
    fun f13_t2_allFirestoreRepositoriesInvokeOnlineFirestorePolicy() {
        val root = locateRepoRoot()
        val repoFiles = listOf(
            "app/src/main/java/com/example/data/QuadrinheiroCloudRepository.kt",
            "app/src/main/java/com/example/data/CommunityRepository.kt",
            "app/src/main/java/com/example/data/CurationCloudRepository.kt"
        )
        repoFiles.forEach { rel ->
            val content = readNormalized(File(root, rel))
            assertTrue(
                "$rel must configure OnlineFirestorePolicy",
                content.contains("OnlineFirestorePolicy.configure(")
            )
            assertFalse(
                "$rel must not enable persistent Firestore disk cache",
                content.contains("PersistentCacheSettings")
            )
        }
    }

    @Test
    fun f13_t2_testsRunAgainstCodexWorkspaceNotLegacyRoot() {
        val root = locateRepoRoot()
        val canonical = root.canonicalPath.replace('/', '\\')
        assertFalse(
            "Working repo root must NOT be legacy D:\\Quadrinheiro (was $canonical)",
            canonical.equals("D:\\Quadrinheiro", ignoreCase = true)
        )
        assertTrue(
            "Expected Codex workspace root (was $canonical)",
            canonical.contains("Codex", ignoreCase = true)
        )
    }

    @Test
    fun f13_t2_deviceReviewWorkflowUsesPermanentSha256AndValidVersionCode() {
        val root = locateRepoRoot()
        val workflow = readNormalized(File(root, ".github/workflows/device-review-apk.yml"))
        val shaFile = readNormalized(File(root, "docs/release-signing-sha256.txt")).trim()

        assertTrue(workflow.contains("docs/release-signing-sha256.txt"))
        assertEquals(64, shaFile.length)
        assertTrue(shaFile.all { it in '0'..'9' || it in 'a'..'f' })
        val gradle = readNormalized(File(root, "app/build.gradle.kts"))
        val override = Regex("""-PreleaseVersionCode=(\d+)""").find(workflow)
        val reviewDefault = Regex(
            """versionCode\s*=.*releaseVersionCode.*\?:\s*(\d+)"""
        ).find(gradle)
        val versionCode = (override ?: reviewDefault)?.groupValues?.get(1)?.toInt()
        assertTrue("The signed review must use version code 1094 or higher", versionCode != null && versionCode >= 1094)
    }
}
