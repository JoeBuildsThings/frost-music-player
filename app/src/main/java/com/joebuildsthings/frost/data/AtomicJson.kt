package com.joebuildsthings.frost.data

import androidx.core.util.AtomicFile
import java.io.File

/**
 * AtomicFile deletes a half written side file when it opens one for reading. The app and
 * PlaybackService use the same files at the same time, so without this a read could lose a save.
 */
private val fileLock = Any()

/**
 * Crash safe text storage. AtomicFile writes to a side file, fsyncs it, then renames it over
 * the original, and keeps a backup it can roll back to if the process dies mid write.
 */
internal fun File.readTextAtomically(): String? {
    val atomic = AtomicFile(this)
    val bytes = try {
        synchronized(fileLock) { atomic.readFully() }
    } catch (e: java.io.FileNotFoundException) {
        return null
    }
    return String(bytes, Charsets.UTF_8)
}

internal fun File.writeTextAtomically(text: String) {
    val bytes = text.toByteArray(Charsets.UTF_8)
    synchronized(fileLock) {
        parentFile?.mkdirs()
        val atomic = AtomicFile(this)
        val out = atomic.startWrite()
        try {
            out.write(bytes)
            atomic.finishWrite(out)
        } catch (e: Exception) {
            atomic.failWrite(out)
            throw e
        }
    }
}
