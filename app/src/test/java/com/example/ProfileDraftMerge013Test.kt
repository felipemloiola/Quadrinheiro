package com.example

import com.example.model.AppSettings
import com.example.model.ReaderProfile
import com.example.ui.screens.ProfileEditShowcase
import com.example.ui.screens.ProfileEditSubmission
import com.example.viewmodel.ProfileEditConflict
import com.example.viewmodel.mergeWith
import org.junit.Assert.*
import org.junit.Test

class ProfileDraftMerge013Test {
    private val profile = ReaderProfile(name = "Lia", bio = "Bio", handle = "@lia", avatarUrl = "existing")
    private val settings = AppSettings(profileBannerUrl = "banner", profileFavoriteComicIds = listOf("a"))
    private val initial = ProfileEditShowcase.from(settings)
    private val edit = ProfileEditSubmission(profile, profile.copy(name = "Ana"), "banner", "banner", initial, initial)

    @Test fun concurrentProgressAndPreferencesSurviveAnEdit() {
        val live = profile.copy(activeReadingComicId = "b", favoriteUniverse = "Marvel", dailyPagesGoal = 18)
        val changes = settings.copy(profileBannerUrl = "other", profileFavoriteCharacters = listOf("c"))
        val result = edit.mergeWith(live, changes, guest = false)
        assertEquals(live.copy(name = "Ana"), result.profile)
        assertEquals(changes, result.settings)
    }

    @Test fun valueChangedBySomeoneElseRequiresReview() {
        assertThrows(ProfileEditConflict::class.java) {
            edit.mergeWith(profile.copy(name = "Bia"), settings, guest = false)
        }
    }

    @Test fun maskedGuestCannotOverwriteAnIdentity() {
        val masked = profile.copy(name = "Convidado", bio = "", handle = "", avatarUrl = "")
        val request = edit.copy(baseProfile = masked, profile = masked.copy(name = "Other", yearlyGoal = 52),
            banner = "changed", showcase = initial.copy(comicIds = listOf("new")))
        val result = request.mergeWith(profile, settings, guest = true)
        assertEquals(profile.copy(yearlyGoal = 52), result.profile)
        assertEquals(settings.copy(profileFavoriteComicIds = listOf("new")), result.settings)
    }

    @Test fun changingFavoritesKeepsOtherArtAndDetectsReordering() {
        val request = edit.copy(showcase = initial.copy(comicIds = listOf("b"), details = mapOf("comic:b" to "cover")))
        val live = settings.copy(profileShowcaseDetails = mapOf("character:c" to "art"))
        assertEquals(mapOf("comic:b" to "cover", "character:c" to "art"),
            request.mergeWith(profile, live, false).settings.profileShowcaseDetails)
        assertThrows(ProfileEditConflict::class.java) {
            request.mergeWith(profile, settings.copy(profileFavoriteComicIds = listOf("d")), false)
        }
    }
}
