package com.example.ui.screens

import java.io.Reader
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal class BackupTooLarge : IllegalArgumentException()

/** Reserve enough headroom for the JSON tree, the previous collection and the
 * encoded destination. Never trust an external content provider's file size. */
internal suspend fun readBackupText(
    reader: Reader,
    maxChars: Long = Runtime.getRuntime().maxMemory() / 12
): String {
    val buffer = CharArray(8192)
    val text = StringBuilder()
    while (true) {
        currentCoroutineContext().ensureActive()
        val count = reader.read(buffer)
        if (count < 0) break
        if (text.length.toLong() + count > maxChars) throw BackupTooLarge()
        text.append(buffer, 0, count)
    }
    require(text.isNotBlank())
    return text.toString()
}
