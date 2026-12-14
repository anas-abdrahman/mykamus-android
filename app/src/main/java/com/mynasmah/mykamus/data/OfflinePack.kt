package com.mynasmah.mykamus.data

import android.content.Context
import com.mynasmah.mykamus.utils.Constants
import java.io.BufferedInputStream
import java.io.File
import java.io.InputStream
import java.util.zip.GZIPInputStream

/** What is on the device for the offline dictionary, and how much room it takes. */
data class OfflinePackInfo(
        /** The dictionary file is on the device. */
        val installed: Boolean,
        /** The dictionary file and the download it was installed from. */
        val dictionaryBytes: Long,
        /** The "Did you mean" suggestion index (rebuilt by the app when it is missing). */
        val suggestionIndexBytes: Long,
        /** Free space left on the storage that holds the app's data. */
        val freeBytes: Long
) {
    val totalBytes: Long get() = dictionaryBytes + suggestionIndexBytes
}

/** The files of the offline dictionary. */
object OfflinePack {

    /** Where the website keeps the dictionary file, compressed. */
    const val DOWNLOAD_PATH = "downloads/${Constants.DB_NAME}.gz"

    /** The downloaded file, kept (about 3 MB) so that a damaged dictionary can be installed again without internet. */
    fun file(context: Context): File = File(context.noBackupFilesDir, "offline/${Constants.DB_NAME}.gz")

    /** The dictionary inside [file]. A server or proxy may already have decompressed it on the way. */
    fun open(context: Context): InputStream {
        val input = BufferedInputStream(file(context).inputStream())
        input.mark(2)
        val compressed = input.read() == 0x1f && input.read() == 0x8b
        input.reset()
        return if (compressed) GZIPInputStream(input) else input
    }

    fun read(context: Context): OfflinePackInfo {

        val dictionary = context.getDatabasePath(Constants.DB_NAME)
        val index = File(context.noBackupFilesDir, "suggestion-index")

        return OfflinePackInfo(
                installed = dictionary.isFile,
                dictionaryBytes = sizeOf(dictionary) + sizeOf(file(context)),
                suggestionIndexBytes = sizeOf(index),
                freeBytes = context.filesDir.usableSpace
        )
    }

    private fun sizeOf(file: File): Long = when {
        file.isFile -> file.length()
        file.isDirectory -> file.listFiles()?.sumOf { sizeOf(it) } ?: 0L
        else -> 0L
    }
}
