package com.example

import com.example.ui.screens.BackupTooLarge
import com.example.ui.screens.readBackupText
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class BackupReader013Test {
    @Test fun limitsWithoutTruncationOrInvalidEmptyImports() {
        val exact = "HQ ç".repeat(3000)
        assertEquals(exact, runBlocking { readBackupText(exact.reader(), exact.length.toLong()) })
        assertThrows(BackupTooLarge::class.java) {
            runBlocking { readBackupText(exact.reader(), exact.length.toLong() - 1) }
        }
        assertThrows(IllegalArgumentException::class.java) { runBlocking { readBackupText("    ".reader()) } }
    }
}
