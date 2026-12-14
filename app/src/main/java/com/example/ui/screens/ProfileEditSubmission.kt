package com.example.ui.screens

import com.example.model.AppSettings
import com.example.model.ReaderProfile

data class ProfileEditShowcase(
    val comicIds: List<String>,
    val characters: List<String>,
    val details: Map<String, String>
) {
    internal fun applyTo(settings: AppSettings): AppSettings = settings.copy(
        profileFavoriteComicIds = comicIds,
        profileFavoriteCharacters = characters,
        profileShowcaseDetails = details
    )

    companion object {
        internal fun from(settings: AppSettings) = ProfileEditShowcase(
            settings.profileFavoriteComicIds, settings.profileFavoriteCharacters, settings.profileShowcaseDetails
        )
    }
}

data class ProfileEditSubmission(
    val baseProfile: ReaderProfile,
    val profile: ReaderProfile,
    val baseBanner: String,
    val banner: String,
    val baseShowcase: ProfileEditShowcase?,
    val showcase: ProfileEditShowcase?
) {
    internal val hasChanges: Boolean
        get() = baseProfile != profile || baseBanner != banner || baseShowcase != showcase
}
