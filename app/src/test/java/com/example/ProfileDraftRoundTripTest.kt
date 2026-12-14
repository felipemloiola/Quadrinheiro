package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.test.core.app.ApplicationProvider
import com.example.model.ReaderProfile
import com.example.ui.components.ProfileCropFraming
import com.example.ui.screens.ProfileCropKind
import com.example.ui.screens.ProfileDraftSnapshot
import com.example.ui.screens.ProfileEditShowcase
import com.example.ui.screens.ProfileEditSubmission
import com.example.ui.screens.ProfileEditorDraft
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProfileDraftRoundTripTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun artworkAndFavoritesRestoreAgainstTheirOriginalBaseAndRejectAnotherOwner() = runBlocking {
        val id = UUID.randomUUID().toString()
        val owner = "test-reader-a"
        val favorites = ProfileEditShowcase(listOf("edition-a"), emptyList(), mapOf("comic:edition-a" to "old-cover"))
        val profile = ReaderProfile(name = "Ana", updatedAt = 10)
        val base = ProfileDraftSnapshot(profile, "original-banner", favorites)
        val editor = ProfileEditorDraft.open(context, id, owner, base)
        try {
            val artworkOnly = favorites.copy(details = mapOf("comic:edition-a" to "new-cover"))
            val changes = ProfileEditSubmission(profile, profile, base.baseBanner, base.banner, favorites, artworkOnly)
            assertTrue(changes.hasChanges)
            assertTrue(editor.setShowcase(artworkOnly))
            assertEquals(favorites, base.showcase)

            val nextSettings = base.copy(baseProfile = profile.copy(name = "Ana atual", updatedAt = 20))
            val restored = ProfileEditorDraft.open(context, id, owner, nextSettings)
            assertEquals(profile, restored.snapshot.baseProfile)
            assertEquals(favorites, restored.snapshot.baseShowcase)
            assertEquals(artworkOnly, restored.snapshot.showcase)
            assertTrue(runCatching { ProfileEditorDraft.open(context, id, "test-reader-b", nextSettings) }.isFailure)

            restored.remove()
            val reopened = ProfileEditorDraft.open(context, id, owner, base)
            assertEquals(favorites, reopened.snapshot.showcase)
            assertFalse(changes.copy(showcase = reopened.snapshot.showcase).hasChanges)
        } finally {
            editor.remove()
        }
    }

    @Test
    fun cropSourceRestoresFromPrivateStorageAndCancelPreservesAcceptedArtwork() = runBlocking {
        val id = UUID.randomUUID().toString()
        val owner = "test-local-reader"
        val base = ProfileDraftSnapshot(ReaderProfile(avatarUrl = "previous-photo"), "previous-banner", null)
        val editor = ProfileEditorDraft.open(context, id, owner, base)
        val bitmap = Bitmap.createBitmap(1600, 800, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }
        try {
            editor.startCrop(ProfileCropKind.Avatar, bitmap)
            val afterRecreation = ProfileEditorDraft.open(context, id, owner, base)
            assertEquals(ProfileCropKind.Avatar, afterRecreation.snapshot.pendingCrop)
            afterRecreation.restoreCrop()
            val restoredBitmap = afterRecreation.sourceBitmap
            assertNotNull(restoredBitmap)
            assertEquals(1600, restoredBitmap!!.width)
            assertEquals(800, restoredBitmap.height)
            assertTrue(afterRecreation.closeCrop())
            assertEquals(base.avatar, ProfileEditorDraft.open(context, id, owner, base).snapshot.avatar)

            afterRecreation.startCrop(ProfileCropKind.Banner, bitmap)
            val croppedBanner = "data:image/jpeg;base64," + "e".repeat(190_000)
            assertTrue(afterRecreation.closeCrop(croppedBanner))
            val finished = ProfileEditorDraft.open(context, id, owner, base)
            assertEquals(croppedBanner, finished.snapshot.banner)
            assertEquals(base.baseBanner, finished.snapshot.baseBanner)
            assertEquals(null, finished.snapshot.pendingCrop)
        } finally {
            bitmap.recycle()
            editor.remove()
        }
    }

    @Test
    fun cropPanScalesWithViewportSize() {
        val framing = ProfileCropFraming(2f)
        framing.move(Offset(30f, -20f), 300)
        assertEquals(60f, framing.offset(600).x, .001f)
        assertEquals(-40f, framing.offset(600).y, .001f)
        framing.reset()
        assertEquals(Offset.Zero, framing.offset(600))
        assertEquals(1f, framing.zoom, .001f)
    }
}
