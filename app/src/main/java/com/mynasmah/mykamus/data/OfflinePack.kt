package com.mynasmah.mykamus.data

import android.content.Context
import com.mynasmah.mykamus.utils.Constants
import java.io.File

/** What is on the device for the offline dictionary, and how much room it takes. */
data class OfflinePackInfo(
        /** The dictionary file is on the device. */
        val installed: Boolean,
        val dictionaryBytes: Long,
        /** The "Did you mean" suggestion index (rebuilt by the app when it is missing). */
        val suggestionIndexBytes: Long,
        /** Free space left on the storage that holds the app's data. */
        val freeBytes: Long
) {
    val totalBytes: Long get() = dictionaryBytes + suggestionIndexBytes
}

/**
 * The state of the offline dictionary. The dictionary is bundled with the app and copied out of it once, so there is
 * nothing to download or to remove: this only reports what is there.
 */
object OfflinePack {

    /** Only whether the dictionary file is on the device: cheap enough to ask every few hundred milliseconds. */
    fun isInstalled(context: Context): Boolean = context.getDatabasePath(Constants.DB_NAME).isFile

    fun read(context: Context): OfflinePackInfo {

        val dictionary = context.getDatabasePath(Constants.DB_NAME)
        val index = File(context.noBackupFilesDir, "suggestion-index")

        return OfflinePackInfo(
                installed = dictionary.isFile,
                dictionaryBytes = if (dictionary.isFile) dictionary.length() else 0L,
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
