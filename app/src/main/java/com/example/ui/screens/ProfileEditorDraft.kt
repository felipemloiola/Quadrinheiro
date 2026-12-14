package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.AtomicFile
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.example.model.AppSettings
import com.example.model.ReaderProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID

internal enum class ProfileCropKind { Banner, Avatar }

internal data class ProfileDraftSnapshot(
    val baseProfile: ReaderProfile,
    val baseBanner: String,
    val baseShowcase: ProfileEditShowcase?,
    val avatar: String = baseProfile.avatarUrl,
    val banner: String = baseBanner,
    val showcase: ProfileEditShowcase? = baseShowcase,
    val pendingCrop: ProfileCropKind? = null
)

/** Only the UUID and small form values are saved through Compose. */
internal class ProfileEditorDraft private constructor(
    private val directory: File,
    private val owner: String,
    initial: ProfileDraftSnapshot
) {
    var snapshot by mutableStateOf(initial)
        private set
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var sourceBitmap by mutableStateOf<Bitmap?>(null)
        private set

    private val snapshotFile get() = File(directory, "draft.json")
    private val sourceFile get() = File(directory, "source.png")

    suspend fun restoreCrop() {
        if (sourceBitmap != null || snapshot.pendingCrop == null || busy) return
        busy = true
        try {
            sourceBitmap = withContext(Dispatchers.IO) {
                BitmapFactory.decodeFile(sourceFile.path) ?: throw IOException("Crop source unavailable")
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            error = "O recorte anterior não está disponível. Escolha outra imagem."
        } catch (_: OutOfMemoryError) {
            error = "Não foi possível abrir essa imagem. Escolha outra."
        } finally {
            busy = false
        }
    }

    suspend fun startCrop(kind: ProfileCropKind, bitmap: Bitmap) {
        if (write(snapshot.copy(pendingCrop = kind), bitmap)) sourceBitmap = bitmap
    }

    suspend fun closeCrop(result: String? = null): Boolean {
        val next = when (snapshot.pendingCrop) {
            ProfileCropKind.Banner -> snapshot.copy(banner = result ?: snapshot.banner, pendingCrop = null)
            ProfileCropKind.Avatar -> snapshot.copy(avatar = result ?: snapshot.avatar, pendingCrop = null)
            null -> return false
        }
        if (!write(next)) return false
        sourceBitmap = null
        return true
    }

    suspend fun setBanner(value: String) = write(snapshot.copy(banner = value))

    suspend fun setShowcase(value: ProfileEditShowcase) = write(snapshot.copy(showcase = value))

    private suspend fun write(next: ProfileDraftSnapshot, source: Bitmap? = null): Boolean {
        if (busy) return false
        busy = true
        error = null
        try {
            // Complete a started disk write even if rotation disposes the editor.
            withContext(Dispatchers.IO + NonCancellable) {
                synchronized(diskLock) {
                    if (source != null) {
                        writeAtomic(sourceFile) {
                            if (!source.compress(Bitmap.CompressFormat.PNG, 100, it)) {
                                throw IOException("Crop source could not be encoded")
                            }
                        }
                    }
                    persist(next)
                }
            }
            snapshot = next
            return true
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            error = "Não foi possível guardar essa alteração no rascunho. Tente novamente."
            return false
        } catch (_: OutOfMemoryError) {
            error = "Não foi possível preparar essa imagem. Escolha outra."
            return false
        } finally {
            busy = false
        }
    }

    suspend fun remove() = withContext(Dispatchers.IO + NonCancellable) {
        synchronized(diskLock) { directory.deleteRecursively() }
    }

    private fun persist(next: ProfileDraftSnapshot) {
        val record = JSONObject().apply {
            put("owner", owner)
            put("profile", next.baseProfile.toDraftJson())
            put("baseBanner", next.baseBanner)
            next.baseShowcase?.let { put("baseShowcase", it.toDraftJson()) }
            put("avatar", next.avatar)
            put("banner", next.banner)
            next.showcase?.let { put("showcase", it.toDraftJson()) }
            next.pendingCrop?.let { put("crop", it.name) }
        }
        writeAtomic(snapshotFile) { it.write(record.toString().toByteArray(Charsets.UTF_8)) }
        directory.setLastModified(System.currentTimeMillis())
    }

    companion object {
        private val diskLock = Any()
        private const val expiresAfterMs = 7L * 24 * 60 * 60 * 1_000

        fun open(context: Context, id: String, owner: String, initial: ProfileDraftSnapshot): ProfileEditorDraft {
            require(UUID.fromString(id).toString() == id)
            val root = File(context.noBackupFilesDir, "profile-drafts")
            val directory = File(root, id)
            return synchronized(diskLock) {
                val now = System.currentTimeMillis()
                root.listFiles()?.forEach { prior ->
                    if (prior != directory && now - prior.lastModified() > expiresAfterMs) prior.deleteRecursively()
                }
                if (!directory.isDirectory && !directory.mkdirs()) throw IOException("Draft directory unavailable")
                val record = try {
                    AtomicFile(File(directory, "draft.json")).openRead().bufferedReader().use { JSONObject(it.readText()) }
                } catch (_: java.io.FileNotFoundException) {
                    null
                }
                if (record == null) {
                    ProfileEditorDraft(directory, owner, initial).also { it.persist(initial) }
                } else {
                    // A stale saved instance must never open a draft owned by another account.
                    check(record.getString("owner") == owner)
                    val restored = ProfileDraftSnapshot(
                        baseProfile = record.getJSONObject("profile").toDraftProfile(),
                        baseBanner = record.getString("baseBanner"),
                        baseShowcase = record.optJSONObject("baseShowcase")?.toDraftShowcase(),
                        avatar = record.getString("avatar"),
                        banner = record.getString("banner"),
                        showcase = record.optJSONObject("showcase")?.toDraftShowcase(),
                        pendingCrop = record.optString("crop").takeIf(String::isNotEmpty)?.let(ProfileCropKind::valueOf)
                    )
                    directory.setLastModified(now)
                    ProfileEditorDraft(directory, owner, restored)
                }
            }
        }

        private inline fun writeAtomic(file: File, write: (FileOutputStream) -> Unit) {
            val target = AtomicFile(file)
            val stream = target.startWrite()
            try {
                write(stream)
                target.finishWrite(stream)
            } catch (failure: Throwable) {
                target.failWrite(stream)
                throw failure
            }
        }
    }
}

@Composable
internal fun rememberProfileEditorDraft(
    id: String,
    owner: String,
    profile: ReaderProfile,
    settings: AppSettings,
    includeFavorites: Boolean
): Result<ProfileEditorDraft>? {
    val context = LocalContext.current.applicationContext
    val result by produceState<Result<ProfileEditorDraft>?>(null, id, owner) {
        if (id.isBlank()) return@produceState
        value = try {
            val showcase = if (includeFavorites) ProfileEditShowcase.from(settings) else null
            val initial = ProfileDraftSnapshot(profile, settings.profileBannerUrl, showcase)
            Result.success(withContext(Dispatchers.IO) { ProfileEditorDraft.open(context, id, owner, initial) })
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (error: Exception) {
            Result.failure(error)
        }
    }
    return result
}

private fun ReaderProfile.toDraftJson() = JSONObject()
    .put("name", name).put("handle", handle).put("bio", bio)
    .put("universe", favoriteUniverse).put("avatar", avatarUrl).put("preset", avatarPreset)
    .put("yearly", yearlyGoal).put("daily", dailyPagesGoal).put("showGoal", showGoalOnHome)
    .put("revision", updatedAt).put("activeReading", activeReadingComicId).put("dirty", isDirty)

private fun JSONObject.toDraftProfile() = ReaderProfile(
    name = getString("name"), handle = getString("handle"), bio = getString("bio"),
    favoriteUniverse = getString("universe"), avatarUrl = getString("avatar"), avatarPreset = getString("preset"),
    yearlyGoal = getInt("yearly"), dailyPagesGoal = getInt("daily"), showGoalOnHome = getBoolean("showGoal"),
    updatedAt = getLong("revision"), activeReadingComicId = getString("activeReading"), isDirty = getBoolean("dirty")
)

private fun ProfileEditShowcase.toDraftJson() = JSONObject()
    .put("comics", JSONArray(comicIds)).put("characters", JSONArray(characters)).put("details", JSONObject(details))

private fun JSONObject.toDraftShowcase(): ProfileEditShowcase {
    fun values(key: String): List<String> = getJSONArray(key).let { array -> List(array.length(), array::getString) }
    val details = getJSONObject("details")
    return ProfileEditShowcase(values("comics"), values("characters"), details.keys().asSequence().associateWith(details::getString))
}
