package com.example.e2e

import androidx.test.platform.app.InstrumentationRegistry
import com.example.data.SafeStorage
import com.example.model.AppSettings
import com.example.model.ReaderProfile
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class E2EBackupSafety013Test {
    @Test fun malformedOrNewerBackupCannotReplaceCollection() {
        val storage = SafeStorage(InstrumentationRegistry.getInstrumentation().targetContext)
        val profile = ReaderProfile(name = "Leitor de teste")
        val settings = AppSettings()
        val title = """{"id":"a","title":"Exemplo"}"""
        fun decode(source: String) = storage.decodeBackup(JSONObject(source), profile, settings)
        val before = storage.loadState()
        for (invalid in listOf(
            """{"comics":[null]}""", """{"comics":[{},$title]}""", """{"comics":[$title,$title]}""",
            """{"catalogEpoch":999999,"comics":[]}""", """{"comics":[],"profile":true}"""
        )) assertTrue(runCatching { decode(invalid) }.isFailure)
        val backup = decode("""{"comics":[$title]}""")
        assertEquals("a", backup.comics.single().id)
        assertEquals(profile, backup.profile)
        assertEquals(before, storage.loadState())
    }
}
