package com.mynasmah.mykamus.data.recovery

/** The points of the recovery that a test can stop at (docs/architecture/SPRINT_4_PLAN.md, 6.1.8: crash points 1, 2 and 4). */
enum class RecoveryPoint {
    /** While the temporary file is being written; `detail` is the number of bytes written so far. */
    DURING_COPY,

    /** The temporary file is written, verified and checked; the rename has not happened yet. */
    AFTER_VERIFY,

    /** The rename has succeeded; the stale sidecar files have not been deleted yet. */
    AFTER_RENAME
}

/**
 * Told when the recovery reaches a [RecoveryPoint]. In production nothing implements it (the binding is absent and
 * [NoRecoveryProbe] is used), so it does nothing. Only the debug build provides an implementation (`src/debug`), to
 * simulate a process death at a chosen point; `qa` and `release` do not contain it.
 */
interface RecoveryProbe {
    fun reached(point: RecoveryPoint, detail: Long)
}

/** The probe of every build that does not provide one. */
object NoRecoveryProbe : RecoveryProbe {
    override fun reached(point: RecoveryPoint, detail: Long) = Unit
}
