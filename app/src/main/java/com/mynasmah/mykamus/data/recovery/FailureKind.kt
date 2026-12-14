package com.mynasmah.mykamus.data.recovery

/** Why the dictionary cannot be used, as the screens show it. A failure is never reported as "no result". */
enum class FailureKind {
    PERMISSION,
    IO,
    STORAGE_FULL,
    READ_ONLY,
    OPEN_FAILED,
    NOT_A_FILE,

    /** It was damaged or missing, one recovery was tried, and the dictionary still cannot be read. */
    DAMAGED_UNRECOVERED,

    /** The dictionary bundled with the app failed its verification (size, SHA-256 or readability). */
    SOURCE_REJECTED,

    /** The website could not be reached (online search, download or update). */
    NO_CONNECTION,
    UNKNOWN;

    companion object {

        /** The kind of a failed copy or replacement (first run, or a recovery). */
        fun of(e: Throwable): FailureKind = when (e) {
            is ReplaceFailure -> when (e.reason) {
                FailureCause.STORAGE_FULL -> STORAGE_FULL
                FailureCause.PERMISSION -> PERMISSION
                FailureCause.READ_ONLY -> READ_ONLY
                FailureCause.IO -> IO
                FailureCause.UNKNOWN -> UNKNOWN
            }
            is SourceRejected -> SOURCE_REJECTED
            else -> UNKNOWN
        }
    }
}
