package com.example

import com.example.data.QuadrinheiroCloudRepository
import com.example.model.AppSettings
import com.example.model.ComicEntry
import com.example.model.ReaderProfile
import com.example.model.ReadingStatus
import com.example.model.UsernameAvailabilityStatus
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class QuadrinheiroRepositoryRuleTest : FirestoreEmulatorTestBase() {

    private fun sampleComic(id: String = "hq-watchmen") = ComicEntry(
        id = id,
        externalId = "cat-watchmen",
        title = "Watchmen: Edição Definitiva",
        authors = "Alan Moore, Dave Gibbons",
        publisher = "DC Comics",
        genre = "DC / Vertigo",
        format = "Edição de Luxo (Capa Dura)",
        releaseYear = 1986,
        pageCount = 416,
        currentPage = 416,
        status = ReadingStatus.READ,
        rating = 5.0f,
        favorite = true,
        rereadCount = 1,
        tags = listOf("Clássico absoluto", "Roteiro impecável"),
        review = "Leitura indispensável.",
        readDate = "2026-03-15",
        addedAt = "2026-03-15T10:00:00Z",
        isbn = "9781779501127",
        coverUrl = "https://books.google.com/books/content?id=watchmen",
        synopsis = "Sinopse de Watchmen.",
        sourceLabel = "Catálogo Base",
        seriesName = "Watchmen",
        issueNumber = 1
    )

    @Test
    fun saveAndGetUserProfileSettingsAvatarAndComic_authenticatedOwner_succeeds() = runBlocking {
        val repo = QuadrinheiroCloudRepository(context, db, auth)
        val aliceUid = signInTestUser("alice@example.com")

        val customSettings = AppSettings(
            profileFavoriteComicIds = listOf("comic-one", "comic-two", "comic-three", "comic-four"),
            profileFavoriteCharacters = listOf("Batman", "Magali", "Luffy", "Tempestade"),
            profileBannerUrl = "data:image/jpeg;base64,profile-banner",
            profileShowcaseDetails = mapOf("character:Batman" to "https://example.com/batman.jpg", "comic:comic-one" to "{\"id\":\"comic-one\",\"title\":\"HQ favorita\"}"),
            profileShowcaseUpdatedAt = 123L,
            themeId = "carmineRed",
            colorScheme = "dark",
            shelfColumns = 4,
            defaultShelfSort = "RATING",
            shelfLayout = "list",
            spoilerProtection = true
        )
        val profile = ReaderProfile(
            name = "Alice Quadrinheira",
            handle = "@alicehq",
            bio = "Colecionadora de encadernados e mangás.",
            favoriteUniverse = "DC / Vertigo",
            avatarUrl = "data:image/jpeg;base64,fakeavatar123",
            avatarPreset = "crimson",
            yearlyGoal = 30,
            dailyPagesGoal = 40,
            showGoalOnHome = true,
            activeReadingComicId = "init-batman-fraction-2"
        )

        withTimeout(5000L) {
            repo.saveUserProfile(aliceUid, profile, customSettings)
        }

        val fetchedProfile = withTimeout(5000L) {
            repo.getUserProfile(aliceUid)
        }
        assertNotNull(fetchedProfile)
        assertEquals("Alice Quadrinheira", fetchedProfile?.name)
        assertEquals("@alicehq", fetchedProfile?.handle)
        assertEquals("alicehq", fetchedProfile?.normalizedHandle)
        assertEquals("data:image/jpeg;base64,fakeavatar123", fetchedProfile?.avatarUrl)
        assertEquals(30, fetchedProfile?.yearlyGoal)
        assertEquals(40, fetchedProfile?.dailyPagesGoal)
        assertEquals("init-batman-fraction-2", fetchedProfile?.activeReadingComicId)

        val restoredSettings = fetchedProfile?.toAppSettings()
        assertEquals(customSettings.profileFavoriteComicIds, restoredSettings?.profileFavoriteComicIds)
        assertEquals(customSettings.profileFavoriteCharacters, restoredSettings?.profileFavoriteCharacters)
        assertEquals(customSettings.profileBannerUrl, restoredSettings?.profileBannerUrl)
        assertEquals(customSettings.profileShowcaseDetails, restoredSettings?.profileShowcaseDetails)
        assertEquals(customSettings.profileShowcaseUpdatedAt, restoredSettings?.profileShowcaseUpdatedAt)
        auth.signOut()
        signInTestUser("alice@example.com")
        val serverProfile = db.collection("users").document(aliceUid).get(com.google.firebase.firestore.Source.SERVER).await()
        assertEquals(customSettings.profileBannerUrl, serverProfile.getString("preferences.profileBannerUrl"))
        assertEquals("carmineRed", restoredSettings?.themeId)
        assertEquals(4, restoredSettings?.shelfColumns)
        assertEquals("RATING", restoredSettings?.defaultShelfSort)
        assertEquals("list", restoredSettings?.shelfLayout)
        assertEquals(true, restoredSettings?.spoilerProtection)

        val comic = sampleComic("hq-watchmen")
        withTimeout(5000L) {
            repo.saveComic(aliceUid, comic)
        }

        val fetchedComic = withTimeout(5000L) {
            repo.getComic(aliceUid, "hq-watchmen")
        }
        assertNotNull(fetchedComic)
        assertEquals("Watchmen: Edição Definitiva", fetchedComic?.title)
        assertEquals("Watchmen", fetchedComic?.seriesName)
        assertEquals(1, fetchedComic?.issueNumber)
        assertEquals(5.0f, fetchedComic?.rating ?: 0f, 0.01f)
        assertTrue(fetchedComic?.favorite == true)
    }

    @Test
    fun duplicateUsernameReservation_rejectsSecondUserAndReturnsNegativeVerification() = runBlocking {
        val repo = QuadrinheiroCloudRepository(context, db, auth)
        val aliceUid = signInTestUser("alice@example.com")
        val uniqueHandle = "@leitor_${System.currentTimeMillis() % 1000000}"

        // Alice checks uniqueHandle -> positive (AVAILABLE_NEW)
        val initialCheck = withTimeout(5000L) {
            repo.checkUsernameAvailability(uniqueHandle, aliceUid)
        }
        assertTrue(initialCheck.isPositive)
        assertEquals(UsernameAvailabilityStatus.AVAILABLE_NEW, initialCheck.status)

        // Alice claims uniqueHandle
        withTimeout(5000L) {
            repo.saveUserProfile(
                aliceUid,
                ReaderProfile(name = "Alice", handle = uniqueHandle)
            )
        }

        // Alice checking her own handle -> positive (AVAILABLE_OWNED)
        val ownedCheck = withTimeout(5000L) {
            repo.checkUsernameAvailability(uniqueHandle, aliceUid)
        }
        assertTrue(ownedCheck.isPositive)
        assertEquals(UsernameAvailabilityStatus.AVAILABLE_OWNED, ownedCheck.status)

        // Bob signs in and checks uniqueHandle -> negative (TAKEN)
        val bobUid = signInTestUser("bob@example.com")
        val bobCheck = withTimeout(5000L) {
            repo.checkUsernameAvailability(uniqueHandle, bobUid)
        }
        assertTrue(bobCheck.isNegative)
        assertFalse(bobCheck.isPositive)
        assertEquals(UsernameAvailabilityStatus.TAKEN, bobCheck.status)

        // Bob attempts to force-save uniqueHandle -> rejected by Firestore rules with PERMISSION_DENIED
        try {
            withTimeout(5000L) {
                repo.saveUserProfile(
                    bobUid,
                    ReaderProfile(name = "Bob", handle = uniqueHandle)
                )
            }
            fail("Expected PERMISSION_DENIED when Bob tries to claim Alice's username $uniqueHandle")
        } catch (e: FirebaseFirestoreException) {
            assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, e.code)
        }
    }

    @Test
    fun saveComic_crossUserAccess_failsWithPermissionDenied() = runBlocking {
        val repo = QuadrinheiroCloudRepository(context, db, auth)
        val aliceUid = signInTestUser("alice@example.com")
        val comic = sampleComic("hq-cross-user")

        withTimeout(5000L) {
            repo.saveComic(aliceUid, comic)
        }

        signInTestUser("bob@example.com")
        try {
            withTimeout(5000L) {
                repo.saveComic(aliceUid, comic.copy(title = "Overwrite by Bob"))
            }
            fail("Expected PERMISSION_DENIED when Bob writes to Alice's collection")
        } catch (e: FirebaseFirestoreException) {
            assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, e.code)
        }
        // Exercise the emulator's own rules even when the client blocks the
        // cross-account write before dispatch.
        try {
            withTimeout(5000L) {
                db.collection("users").document(aliceUid).collection("comics")
                    .document(comic.id).update("title", "Overwrite by Bob").await()
            }
            fail("The backend must also deny the cross-account update")
        } catch (e: FirebaseFirestoreException) {
            assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, e.code)
        }
    }

    @Test
    fun observeComics_unauthenticatedUser_failsWithPermissionDenied() = runBlocking {
        auth.signOut()
        try {
            withTimeout(5000L) {
                db.collection("users").document("unauth_target_uid")
                    .collection("comics")
                    .get()
                    .await()
            }
            fail("Expected PERMISSION_DENIED when unauthenticated user observes comics")
        } catch (e: FirebaseFirestoreException) {
            assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, e.code)
        }
    }

    @Test
    fun `test strict firestore rules reject oversized diary moment note and invalid data types`() = runBlocking {
        val uid = signInTestUser("user_alpha@example.com")
        val oversizedNote = "A".repeat(2500) // > 2000 chars allowed by isValidComicMomentItem
        val invalidMomentMap = mapOf(
            "id" to "m-1",
            "page" to 12,
            "tag" to "⚡ Momento Épico",
            "note" to oversizedNote,
            "date" to "2026-10-14",
            "isSpoiler" to false
        )
        val rawDoc = mapOf(
            "ownerId" to uid,
            "externalId" to "hq-invalid-moment",
            "title" to "Watchmen",
            "titlePtBr" to "Watchmen",
            "authors" to "Alan Moore",
            "publisher" to "DC / Vertigo",
            "genre" to "DC / Vertigo",
            "format" to "Edição Definitiva",
            "releaseYear" to 1987,
            "pageCount" to 416,
            "currentPage" to 416,
            "status" to "READ",
            "rating" to 5.0,
            "favorite" to true,
            "rereadCount" to 0,
            "tags" to listOf("Clássico"),
            "review" to "Resenha válida",
            "readDate" to "2026-10-14",
            "addedAt" to "2026-10-14T10:00:00Z",
            "isbn" to "9781779501127",
            "coverUrl" to "",
            "synopsis" to "Sinopse",
            "synopsisPtBr" to "Sinopse",
            "sourceLabel" to "Catálogo Base",
            "moments" to listOf(invalidMomentMap),
            "updatedAtMillis" to 1700000000000L,
            "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
        )
        try {
            db.collection("users").document(uid)
                .collection("comics").document("hq-invalid-moment")
                .set(rawDoc).await()
            fail("Expected PERMISSION_DENIED when diary moment note exceeds 2000 characters")
        } catch (e: FirebaseFirestoreException) {
            assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, e.code)
        }
    }

    @Test
    fun `test hybrid sync conflict resolution keeps largest updatedAt and only syncs dirty items`() = runBlocking {
        val localCleanOlder = ComicEntry(
            id = "hq-1",
            externalId = "hq-1",
            title = "Batman: Ano Um",
            authors = "Frank Miller",
            publisher = "DC Comics",
            currentPage = 20,
            status = ReadingStatus.READING,
            updatedAt = 1000L,
            isDirty = false
        )
        val localDirtyNewer = ComicEntry(
            id = "hq-2",
            externalId = "hq-2",
            title = "Sandman: Prelúdios",
            authors = "Neil Gaiman",
            publisher = "DC / Vertigo",
            currentPage = 160,
            status = ReadingStatus.READ,
            rating = 5f,
            updatedAt = 5000L,
            isDirty = true
        )
        val remoteNewerForHq1 = localCleanOlder.copy(
            currentPage = 80,
            updatedAt = 3000L,
            isDirty = false
        )
        val remoteOlderForHq2 = localDirtyNewer.copy(
            currentPage = 45,
            status = ReadingStatus.READING,
            rating = 0f,
            updatedAt = 2000L,
            isDirty = false
        )

        val (merged, dirtyToPush) = QuadrinheiroCloudRepository.mergeLocalAndRemoteComics(
            localComics = listOf(localCleanOlder, localDirtyNewer),
            remoteComics = listOf(remoteNewerForHq1, remoteOlderForHq2)
        )

        assertEquals(2, merged.size)
        val resolvedHq1 = merged.first { it.id == "hq-1" }
        val resolvedHq2 = merged.first { it.id == "hq-2" }

        // hq-1: remote had larger updatedAt (3000L > 1000L), so remote wins
        assertEquals(80, resolvedHq1.currentPage)
        assertEquals(3000L, resolvedHq1.updatedAt)

        // hq-2: local was dirty and had larger updatedAt (5000L > 2000L), so local wins and is queued for cloud push
        assertEquals(160, resolvedHq2.currentPage)
        assertEquals(ReadingStatus.READ, resolvedHq2.status)
        assertEquals(1, dirtyToPush.size)
        assertEquals("hq-2", dirtyToPush.first().id)
    }
    @Test fun profileListenerSkipsPendingEchoAndDeliversMetadataOnlyAcknowledgement()=runBlocking {
        val uid=signInTestUser("pending-echo@example.com")
        val repo=QuadrinheiroCloudRepository(context,db,auth)
        repo.saveUserProfile(uid,ReaderProfile(name="Initial",handle="@pendingecho"),AppSettings())
        val ready=CompletableDeferred<Unit>()
        val committed=async(Dispatchers.Default) {
            withTimeout(10000){repo.observeUserProfile(uid).first{
                if(it?.name=="Initial")ready.complete(Unit)
                it?.name=="Pending revision"
            }}
        }
        try {
            withTimeout(5000){ready.await()}
            db.disableNetwork().await()
            val ref=db.collection("users").document(uid)
            val write=ref.update("name","Pending revision")
            withTimeout(3000){while(!ref.get(com.google.firebase.firestore.Source.CACHE).await().metadata.hasPendingWrites())delay(20)}
            delay(200)
            assertFalse("A local pending echo must not be presented as a remote revision",committed.isCompleted)
            db.enableNetwork().await()
            withTimeout(5000){write.await()}
            assertEquals("Pending revision",committed.await()?.name)
        } finally {
            committed.cancel()
            db.enableNetwork().await()
        }
    }

    @Test fun unknownPaginationRoundTripsAndCannotHavePositiveProgress()=runBlocking {
        val uid=signInTestUser("pages52@example.com")
        val repo=QuadrinheiroCloudRepository(context,db,auth)
        withTimeout(10000){repo.saveComic(uid,sampleComic("unknown52").copy(externalId="mt-9999",pageCount=0,currentPage=0,sourceLabel="Metron"))}
        assertEquals(0,withTimeout(10000){repo.getComic(uid,"unknown52")}!!.pageCount)
        val ref=db.collection("users").document(uid).collection("comics").document("unknown52")
        try{withTimeout(10000){ref.update("currentPage",1).await()};fail("Unknown pagination must not accept progress above zero")}
        catch(error:FirebaseFirestoreException){assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED,error.code)}
        try{withTimeout(10000){ref.update("pageCount",-1).await()};fail("Negative page counts must remain invalid")}
        catch(error:FirebaseFirestoreException){assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED,error.code)}
        withTimeout(10000){ref.update(mapOf("pageCount" to 144,"currentPage" to 144)).await()}
        assertEquals(144,repo.getComic(uid,"unknown52")!!.pageCount)
    }

}

