package com.example.viewmodel

import com.example.model.AppSettings
import com.example.model.ReaderProfile
import com.example.ui.screens.ProfileEditShowcase
import com.example.ui.screens.ProfileEditSubmission

internal class ProfileEditConflict : IllegalStateException()
internal data class MergedProfileEdit(val profile: ReaderProfile, val settings: AppSettings)

// Compare to what the editor actually displayed. A masked guest field and a value
// that changed elsewhere while editing must never be written back as a stale copy.
internal fun ProfileEditSubmission.mergeWith(
    current: ReaderProfile,
    settings: AppSettings,
    guest: Boolean
): MergedProfileEdit {
    fun <T> merge(old: T, edited: T, live: T): T = when {
        old == edited -> live
        old == live || edited == live -> edited
        else -> throw ProfileEditConflict()
    }
    val old = baseProfile
    val edit = profile
    val identity = if (guest) current else current.copy(
        name = merge(old.name, edit.name, current.name),
        handle = merge(old.handle, edit.handle, current.handle),
        bio = merge(old.bio, edit.bio, current.bio),
        avatarUrl = merge(old.avatarUrl, edit.avatarUrl, current.avatarUrl),
        avatarPreset = merge(old.avatarPreset, edit.avatarPreset, current.avatarPreset)
    )
    val merged = identity.copy(
        favoriteUniverse = merge(old.favoriteUniverse, edit.favoriteUniverse, current.favoriteUniverse),
        yearlyGoal = merge(old.yearlyGoal, edit.yearlyGoal, current.yearlyGoal),
        dailyPagesGoal = merge(old.dailyPagesGoal, edit.dailyPagesGoal, current.dailyPagesGoal),
        showGoalOnHome = merge(old.showGoalOnHome, edit.showGoalOnHome, current.showGoalOnHome)
    )
    val newBanner = if (guest) settings.profileBannerUrl else merge(baseBanner, banner, settings.profileBannerUrl)
    val next = if (baseShowcase != null && showcase != null && baseShowcase != showcase) {
        // Each group is atomic so removal/reordering can't move artwork to another slot.
        val live = ProfileEditShowcase.from(settings)
        val details = live.details.toMutableMap()
        for (key in baseShowcase.details.keys + showcase.details.keys) {
            val value = merge(baseShowcase.details[key], showcase.details[key], live.details[key])
            if (value == null) details.remove(key) else details[key] = value
        }
        ProfileEditShowcase(
            merge(baseShowcase.comicIds, showcase.comicIds, live.comicIds),
            merge(baseShowcase.characters, showcase.characters, live.characters),
            details
        ).applyTo(settings)
    } else settings
    return MergedProfileEdit(merged, next.copy(profileBannerUrl = newBanner))
}
