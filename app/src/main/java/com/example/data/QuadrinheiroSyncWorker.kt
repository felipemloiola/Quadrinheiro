package com.example.data

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * Fila de Sincronização em Background com WorkManager (`CoroutineWorker`):
 * Garante que se o usuário editar o diário cronológico ou a biblioteca offline
 * (salvando no `SafeStorage.kt` com `isDirty = true`) e fechar o aplicativo logo em seguida,
 * as alterações locais serão enviadas para o `QuadrinheiroCloudRepository` assim que houver
 * conectividade de rede (`NetworkType.CONNECTED`).
 */
class QuadrinheiroSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val storage = SafeStorage(applicationContext)
        val session = storage.loadAuthSession() ?: return@withContext Result.success()
        val uid = session.uid
        if (session.isGuest || uid.isBlank() || inputData.getString(OWNER_UID)?.let { it != uid } == true) {
            return@withContext Result.success()
        }
        val revision = storage.currentAuthRevision()
        fun sameSession() = storage.currentAuthRevision() == revision && storage.loadAuthSession()?.uid == uid
        try {
            val cloudRepo = QuadrinheiroCloudRepository(applicationContext)
            if (cloudRepo.currentAuthUser()?.uid != uid) {
                return@withContext Result.success()
            }

            val persisted = storage.loadAccountState(uid) ?: return@withContext Result.success()
            val dirtyComics = persisted.comics.filter { it.isDirty }
            val profileDirty = persisted.profile.isDirty
            val deletions = storage.pendingComicDeletes(uid)
            val clearRevision = storage.pendingLibraryClear(uid)

            if (dirtyComics.isEmpty() && deletions.isEmpty() && clearRevision == null && !profileDirty && !CommunityAutoSync.hasPending(storage,uid)) {
                return@withContext Result.success()
            }

            if (clearRevision != null) {
                cloudRepo.deleteAllUserComics(uid, canWrite = ::sameSession)
                if (!sameSession()) return@withContext Result.success()
                storage.markLibraryClearSynced(uid, clearRevision)
            }

            for ((id, deletedRevision) in deletions) {
                if (!sameSession()) return@withContext Result.success()
                if (storage.pendingComicDeletes(uid)[id] != deletedRevision) continue
                cloudRepo.deleteComic(uid, id)
                if (!sameSession()) return@withContext Result.success()
                storage.markComicDeletionSynced(uid, id, deletedRevision)
            }

            if (dirtyComics.isNotEmpty()) {
                if (!sameSession()) return@withContext Result.success()
                val currentRevisions = storage.loadAccountState(uid)?.comics.orEmpty().associate { it.id to it.updatedAt }
                val stillPending = dirtyComics.filter { currentRevisions[it.id] == it.updatedAt }
                val syncedIds = cloudRepo.syncDirtyComicsBatch(uid, stillPending)
                if (!sameSession()) return@withContext Result.success()
                if (syncedIds.isNotEmpty()) {
                    storage.markComicsSynced(stillPending.filter { it.id in syncedIds }.associate { it.id to it.updatedAt }, uid)
                }
            }

            if (profileDirty && sameSession()) {
                val latest = storage.loadAccountState(uid)
                if (latest?.profile?.isDirty == true && latest.profile.updatedAt == persisted.profile.updatedAt) {
                    cloudRepo.saveUserProfile(uid, latest.profile, latest.settings, strictHandleReservation = false)
                    if (!sameSession()) return@withContext Result.success()
                    storage.markProfileSynced(syncedAtMillis = latest.profile.updatedAt, ownerUid = uid)
                }
            }

            if (sameSession()) {
                storage.removeItem("sync_error_$uid")
                com.example.widget.QuadrinheiroWidgetStateBus.notifyExternalStateChanged()
            } else return@withContext Result.success()
            if(CommunityAutoSync.flush(applicationContext,uid,storage)) Result.success() else Result.retry()
        } catch (cancel: kotlinx.coroutines.CancellationException) {
            // WORKER_CANCELLATION_V13: cancellation is not a retryable sync failure.
            throw cancel
        } catch (error: Exception) {
            val code = (error as? com.google.firebase.firestore.FirebaseFirestoreException)?.code
            val permanent = code == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED ||
                code == com.google.firebase.firestore.FirebaseFirestoreException.Code.UNAUTHENTICATED
            if (!sameSession()) return@withContext Result.success()
            if (!permanent && runAttemptCount < 3) {
                Result.retry()
            } else {
                storage.setItem("sync_error_$uid", if (permanent) {
                    "Alterações salvas no dispositivo. Entre novamente e tente sincronizar."
                } else "Sincronização pendente. Tente novamente quando a conexão voltar.")
                com.example.widget.QuadrinheiroWidgetStateBus.notifyExternalStateChanged()
                Result.success()
            }
        }
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "quadrinheiro_dirty_cloud_sync"
        private const val OWNER_UID = "ownerUid"

        fun enqueueDirtySync(context: Context, ownerUid: String? = null) {
            val owner = ownerUid ?: SafeStorage(context).loadAuthSession()?.takeUnless { it.isGuest }?.uid ?: return
            if (owner == "guest_local" || owner == "local_default" || owner.startsWith("email_")) return
            runCatching {
                val constraints = Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()

                val syncRequest = OneTimeWorkRequestBuilder<QuadrinheiroSyncWorker>()
                    .setInputData(androidx.work.workDataOf(OWNER_UID to owner))
                    .setConstraints(constraints)
                    .setBackoffCriteria(
                        BackoffPolicy.EXPONENTIAL,
                        15L,
                        TimeUnit.SECONDS
                    )
                    .build()

                WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                    "${UNIQUE_WORK_NAME}_$owner",
                    ExistingWorkPolicy.APPEND_OR_REPLACE,
                    syncRequest
                )
            }
        }
    }
}
