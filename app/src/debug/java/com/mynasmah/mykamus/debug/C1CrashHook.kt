package com.mynasmah.mykamus.debug

import android.os.Process
import android.util.Log
import com.mynasmah.mykamus.data.recovery.RecoveryPoint
import com.mynasmah.mykamus.data.recovery.RecoveryProbe

/**
 * DEBUG BUILDS ONLY (this file lives in `src/debug`: `qa` and `release` do not compile it).
 *
 * Simulates a REAL process death for C1-T37 (docs/architecture/SPRINT_4_PLAN.md, 6.1.8): when the recovery reaches the
 * armed point, the process is killed with SIGKILL, as the system or the user would kill it, with no exception and no
 * cleanup. It is armed only by a valid launch extra (see [C1CrashHookInitializer]); without the extra it does nothing, so
 * the normal behavior is unchanged. It keeps no state: a restarted process is not armed.
 */
object C1CrashHook : RecoveryProbe {

    /** The launch extra: `adb shell am start ... --es c1_crash_point during_copy|after_verify|after_rename`. */
    const val EXTRA = "c1_crash_point"

    private const val TAG = "C1CrashHook"

    /** Point 1 is hit once this much of the temporary file is written, so that a partial file is left behind. */
    private const val PARTIAL_BYTES = 1_048_576L

    @Volatile
    private var armed: RecoveryPoint? = null

    /** Arms the hook for a valid [value]; anything else (including no value) leaves it unarmed. */
    fun armFrom(value: String?) {
        armed = when (value) {
            "during_copy" -> RecoveryPoint.DURING_COPY
            "after_verify" -> RecoveryPoint.AFTER_VERIFY
            "after_rename" -> RecoveryPoint.AFTER_RENAME
            else -> null
        }
        armed?.let { Log.w(TAG, "armed: the process will be killed at $it") }
    }

    override fun reached(point: RecoveryPoint, detail: Long) {
        if (armed != point) return
        if (point == RecoveryPoint.DURING_COPY && detail < PARTIAL_BYTES) return

        Log.w(TAG, "KILLING the process at $point (detail=$detail)")
        Process.killProcess(Process.myPid())
        Runtime.getRuntime().halt(137)   // not reached: SIGKILL does not return
    }
}
