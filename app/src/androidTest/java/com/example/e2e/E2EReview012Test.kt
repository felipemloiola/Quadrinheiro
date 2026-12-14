package com.example.e2e

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.MainActivity
import com.example.data.SafeStorage
import com.example.ui.screens.ProfileEditShowcase
import com.example.ui.screens.ProfileEditSubmission
import com.example.viewmodel.QuadrinheiroViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class E2EReview012Test {
    @get:Rule(order = 0) val seed = org.junit.rules.TestRule { base, description ->
        if (description.methodName == "handleVerificationAndDiscardDoNotChangeTheProfile") {
            E2ESeedRule(darkTheme = true, guestMode = false, authenticatedUid = "email_013").apply(base, description)
        } else E2ESeedRule(darkTheme = true).apply(base, description)
    }
    @get:Rule(order = 1) val compose = createAndroidComposeRule<MainActivity>()

    @Test fun guestProfileAndShowcaseAreReadableAsSoonAsSaveReturns() {
        val vm = ViewModelProvider(compose.activity)[QuadrinheiroViewModel::class.java]
        compose.runOnIdle { vm.switchMainTab("profile") }
        compose.onNodeWithTag("reader_profile").assertIsDisplayed()
        val original = vm.profile.value
        val settings = vm.appSettings.value
        val showcase = ProfileEditShowcase.from(settings)
        val favorite = vm.comics.value.first().id
        val owner = vm.profileEditorKey()
        val edit = ProfileEditSubmission(
            original, original.copy(dailyPagesGoal = original.dailyPagesGoal + 1),
            settings.profileBannerUrl, settings.profileBannerUrl, showcase,
            showcase.copy(comicIds = listOf(favorite))
        )
        val storage = SafeStorage(compose.activity.applicationContext)
        runBlocking {
            assertEquals(false, vm.commitProfileChanges("other-session", edit))
            assertEquals(original.dailyPagesGoal, vm.profile.value.dailyPagesGoal)
            compose.runOnIdle { vm.updateSettings { it.copy(showRatingsOnGrid = !settings.showRatingsOnGrid) } }
            assertEquals(true, vm.commitProfileChanges(owner, edit))
        }
        val saved = storage.loadGuestState()
        assertEquals(original.dailyPagesGoal + 1, saved.profile.dailyPagesGoal)
        assertEquals(listOf(favorite), saved.settings.profileFavoriteComicIds)
        assertEquals(!settings.showRatingsOnGrid, saved.settings.showRatingsOnGrid)
        assertEquals(original.handle, saved.profile.handle)
    }

    @Test fun handleVerificationAndDiscardDoNotChangeTheProfile() {
        val vm = ViewModelProvider(compose.activity)[QuadrinheiroViewModel::class.java]
        val original = compose.runOnIdle { vm.switchMainTab("profile"); vm.profile.value.handle }
        compose.onNodeWithText("Editar perfil").performClick()
        compose.onNodeWithTag("profile_editor").performScrollToNode(hasTestTag("profile_username_field"))
        val field = compose.onNodeWithTag("profile_username_field")
        field.performTextReplacement("@rascunho012")
        compose.mainClock.advanceTimeBy(2_000)
        compose.runOnIdle { assertEquals(original, vm.profile.value.handle) }
        compose.onNodeWithTag("settings_back_button").performClick()
        compose.onNodeWithText("Continuar editando").performClick()
        field.assertTextContains("rascunho012", substring = true)
        compose.onNodeWithTag("settings_back_button").performClick()
        compose.onNodeWithText("Descartar alterações").performClick()
        compose.onNodeWithTag("reader_profile").assertIsDisplayed()
        compose.runOnIdle { assertEquals(original, vm.profile.value.handle) }
    }

    @Test fun storageTitlePrecedesDetailsAndGuestIdentityFits() {
        val vm = ViewModelProvider(compose.activity)[QuadrinheiroViewModel::class.java]
        compose.runOnIdle { vm.switchMainTab("settings"); vm.openSettingsCategory("backupConfig") }
        val details = compose.onNodeWithTag("storage_details")
        // The disclosure row appears only after the asynchronous disk scan.
        compose.waitUntil(15_000) { details.isDisplayed() }
        val title = compose.onNodeWithText("Armazenamento").assertIsDisplayed()
        org.junit.Assert.assertTrue(title.getUnclippedBoundsInRoot().bottom <= details.getUnclippedBoundsInRoot().top)
        compose.onNodeWithText("Salvo neste aparelho").assertExists()
        ScreenshotCapture.capture(compose, "storage-013", settleMs = 200)
        details.performClick()
        title.assertIsDisplayed()
        details.assert(SemanticsMatcher.expectValue(
            androidx.compose.ui.semantics.SemanticsProperties.StateDescription, "Expandido"
        ))
    }

    @Test fun freshSettingsVisitStartsAtTopAfterReturningFromChild() {
        val vm = ViewModelProvider(compose.activity)[QuadrinheiroViewModel::class.java]
        compose.runOnIdle { vm.switchMainTab("settings") }
        val list = compose.onNodeWithTag("settings_list")
        val heading = compose.onNodeWithText("Ajustes")
        val start = heading.assertIsDisplayed().getUnclippedBoundsInRoot().top
        list.performTouchInput { swipeUp() }
        compose.waitForIdle()
        val offset = compose.runOnIdle { vm.scrollMemory["settings:root"] }
        compose.runOnIdle { vm.openSettingsCategory("accessibility") }
        compose.onNodeWithTag("settings_back_button").performClick()
        compose.waitForIdle()
        compose.runOnIdle { assertEquals(offset, vm.scrollMemory["settings:root"]) }
        compose.onNodeWithTag("settings_back_button").performClick()
        compose.onNodeWithTag("reader_profile").assertIsDisplayed()
        compose.runOnIdle { vm.switchMainTab("settings") }
        assertEquals(start, heading.assertIsDisplayed().getUnclippedBoundsInRoot().top)
    }
}
