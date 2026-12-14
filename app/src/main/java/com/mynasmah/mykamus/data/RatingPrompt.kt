package com.mynasmah.mykamus.data

import javax.inject.Inject
import javax.inject.Singleton

/**
 * Asks for a Play Store rating once, and only of somebody who has really used the dictionary: a number of words opened,
 * on a later day than the first. Nothing is given for a rating (Play does not allow it).
 */
@Singleton
class RatingPrompt internal constructor(private val storage: TextStorage, private val clock: () -> Long) {

    @Inject
    constructor(storage: TextStorage) : this(storage, System::currentTimeMillis)

    fun wordOpened() {
        if (storage.read(FIRST) == null) storage.write(FIRST, clock().toString())
        storage.write(OPENED, (opened() + 1).toString())
    }

    fun due(): Boolean {
        val first = storage.read(FIRST)?.toLongOrNull() ?: return false
        return storage.read(ASKED) == null && opened() >= WORDS && clock() - first >= WAIT_MILLIS
    }

    /** Whatever the answer, it is not asked again. */
    fun asked() = storage.write(ASKED, "1")

    private fun opened(): Int = storage.read(OPENED)?.toIntOrNull() ?: 0

    companion object {
        const val WORDS = 10
        const val WAIT_MILLIS = 3 * 86_400_000L
        private const val FIRST = "rating_first"
        private const val OPENED = "rating_opened"
        private const val ASKED = "rating_asked"
    }
}
