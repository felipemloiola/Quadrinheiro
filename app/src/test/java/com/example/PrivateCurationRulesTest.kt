package com.example

import com.example.data.*
import com.google.firebase.firestore.FieldValue
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import org.junit.Assert.*
import org.junit.Test

class PrivateCurationRulesTest : FirestoreEmulatorTestBase() {
    @Test fun publicationStripsNotesAndWithdrawalRemovesAnonymousAccess() = runBlocking {
        val uid=signInTestUser();val repo=CurationCloudRepository(context,db,auth)
        val item=ListComic.from(com.example.model.ComicEntry("public-fixture","","HQ",authors="",publisher="")).copy(note="Nota privada")
        val list=ComicList(name="Lista pública",items=listOf(item),isPublic=true)
        repo.saveList(uid,list)
        val published=db.document("publicLists/${uid}_${list.id}")
        auth.signOut()
        val snapshot=published.get().await()
        assertTrue(CurationCodec.list(snapshot.getString("payload")!!).items.single().note.isEmpty())
        assertEquals(1,db.collection("publicLists").whereEqualTo("published",true).limit(20).get().await().size())
        assertTrue(runCatching {db.collection("publicLists").get().await()}.isFailure)
        assertTrue(runCatching {db.document("users/$uid/lists/${list.id}").get().await()}.isFailure)
        signInTestUser()
        repo.saveList(uid,list.copy(revision=1,isPublic=false))
        auth.signOut()
        assertTrue(runCatching {published.get().await()}.isFailure)
        assertEquals(0,db.collection("publicLists").whereEqualTo("published",true).limit(20).get().await().size())
    }
    @Test fun forgedAndUnpairedPublicationCannotBeWritten() = runBlocking {
        val uid=signInTestUser();val id="12345678-1234-1234-1234-123456789abc"
        val token = requireNotNull(auth.currentUser!!.getIdToken(false).await().token)
        // A denied write must return PERMISSION_DENIED. Avoid queued SDK writes across sign-out.
        fun assertDenied(owner: String, bearer: String?) {
            val root = "http://$EMULATOR_HOST:$FIRESTORE_PORT/v1/projects/$PROJECT_ID/databases/$databaseId"
            val name = "projects/$PROJECT_ID/databases/$databaseId/documents/publicLists/${uid}_$id"
            val body = """{"writes":[{"update":{"name":"$name","fields":{
                "ownerId":{"stringValue":"$owner"},"listId":{"stringValue":"$id"},
                "revision":{"integerValue":"1"},"published":{"booleanValue":true},"payload":{"stringValue":"{}"}
            }},"updateTransforms":[{"fieldPath":"updatedAt","setToServerValue":"REQUEST_TIME"}]}]}"""
            val conn = java.net.URL("$root/documents:commit").openConnection() as java.net.HttpURLConnection
            try {
                conn.connectTimeout = 5000
                conn.readTimeout = 10000
                conn.requestMethod = "POST"
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                if (bearer != null) conn.setRequestProperty("Authorization", "Bearer $bearer")
                conn.outputStream.use { it.write(body.toByteArray()) }
                assertEquals(403, conn.responseCode)
                assertTrue(conn.errorStream.bufferedReader().use { it.readText() }.contains("PERMISSION_DENIED"))
            } finally {
                conn.disconnect()
            }
        }
        assertDenied(uid, token)
        assertDenied("other", token)
        assertDenied(uid, null)
    }
    @Test fun malformedPublicEntryCannotBreakTheWholeFeed() = runBlocking {
        val uid=signInTestUser();val id="12345678-1234-1234-1234-123456789abc"
        db.document("users/$uid/lists/$id").set(envelope(uid)).await()
        db.document("publicLists/${uid}_$id").set(mapOf("ownerId" to uid,"listId" to id,"revision" to 1L,
            "published" to true,"payload" to "{}","updatedAt" to FieldValue.serverTimestamp())).await()
        auth.signOut()
        assertTrue(PublicListsRepository(context,db).load().isEmpty())
    }
    private fun envelope(uid: String, revision: Long=1, deleted: Boolean=false, payload: String="{}") =
        mapOf("ownerId" to uid,"revision" to revision,"deleted" to deleted,"payload" to payload,"updatedAt" to FieldValue.serverTimestamp())
    @Test fun ownerCanSaveQueryAndUpdateButCannotReplayResurrectOrBypassSchema() = runBlocking {
        val uid=signInTestUser(); val path="users/$uid/lists/12345678-1234-1234-1234-123456789abc";val ref=db.document(path)
        ref.set(envelope(uid)).await()
        assertEquals(1,db.collection("users/$uid/lists").limit(101).get().await().size())
        assertTrue(runCatching {ref.set(envelope(uid)).await()}.isFailure)
        assertTrue(runCatching {ref.set(envelope("other",2)).await()}.isFailure)
        assertTrue(runCatching {ref.set(envelope(uid,2,payload="x".repeat(262145))).await()}.isFailure)
        assertTrue(runCatching {ref.set(envelope(uid,2)+("admin" to true)).await()}.isFailure)
        assertTrue(runCatching {ref.set(envelope(uid,2)-"payload").await()}.isFailure)
        assertTrue(runCatching {ref.set(envelope(uid,2)+("deleted" to "false")).await()}.isFailure)
        ref.set(envelope(uid,2,deleted=true)).await()
        assertTrue(runCatching {ref.set(envelope(uid,3)).await()}.isFailure)
        assertTrue(runCatching {ref.delete().await()}.isFailure)
    }
    @Test fun privateListsAndFeedbackRejectOtherUsersAndUnauthenticatedQueries() = runBlocking {
        val alice=signInTestUser(); val ref=db.document("users/$alice/lists/12345678-1234-1234-1234-123456789abc")
        ref.set(envelope(alice)).await()
        val pref=db.document("users/$alice/recommendationPreferences/state");pref.set(envelope(alice)).await()
        assertTrue(runCatching {db.document("users/$alice/recommendationPreferences/other").set(envelope(alice)).await()}.isFailure)
        auth.signOut();val bob=signInTestUser("bob@example.com")
        assertTrue(runCatching {ref.get().await()}.isFailure)
        assertTrue(runCatching {pref.get().await()}.isFailure)
        assertTrue(runCatching {ref.set(envelope(bob,2)).await()}.isFailure)
        assertTrue(runCatching {db.collection("users/$alice/lists").get().await()}.isFailure)
        assertTrue(runCatching {db.document("users/$bob/lists/12345678-1234-1234-1234-123456789abc").set(envelope(alice)).await()}.isFailure)
        auth.signOut()
        assertTrue(runCatching {ref.get().await()}.isFailure)
        assertTrue(runCatching {db.collection("users/$alice/lists").get().await()}.isFailure)
    }
    @Test fun repositoryRevisionsProtectConcurrentEditsAndTombstones() = runBlocking {
        val uid=signInTestUser();val repo=CurationCloudRepository(context,db,auth)
        val list=ComicList(name="Privada")
        repo.saveList(uid,list)
        assertEquals(list.name,repo.load(uid).lists.single().name)
        assertTrue(runCatching {repo.saveList(uid,list.copy(name="Edição antiga"))}.isFailure)
        repo.saveList(uid,list.copy(revision=1,deleted=true))
        assertTrue(repo.load(uid).lists.isEmpty())
        assertEquals(true,db.document("users/$uid/lists/${list.id}").get().await().getBoolean("deleted"))
        assertTrue(runCatching {repo.saveList(uid,list.copy(revision=2))}.isFailure)
    }
}
