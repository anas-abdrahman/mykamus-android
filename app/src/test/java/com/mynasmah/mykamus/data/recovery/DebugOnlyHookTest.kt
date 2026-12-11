package com.mynasmah.mykamus.data.recovery

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The crash-point hook of C1-T37 exists only in the `debug` source set (docs/architecture/SPRINT_4_PLAN.md, 6.1.8). `qa`
 * and `release` do not compile that source set, so they cannot contain it; this test guards the sources: nothing in
 * `src/main`, `src/qa` or `src/release` may name the hook, its extra or the call that kills the process. (The APK of each
 * build type is checked separately in the report.)
 */
class DebugOnlyHookTest {

    private val forbidden = listOf("c1_crash_point", "C1CrashHook", "killProcess", "armFrom")

    private fun sourcesUnder(dir: String): List<File> =
            File(dir).walkTopDown().filter { it.isFile && (it.extension == "kt" || it.extension == "java" || it.extension == "xml") }.toList()

    @Test
    fun theHookExistsInTheDebugSourceSetOnly() {
        val debug = sourcesUnder("src/debug")
        assertTrue("the hook must exist in src/debug (otherwise this test guards nothing)", debug.any { it.readText().contains("c1_crash_point") })

        for (dir in listOf("src/main", "src/qa", "src/release")) {
            for (file in sourcesUnder(dir)) {
                val text = file.readText()
                for (word in forbidden) assertFalse("${file.path} must not contain '$word'", text.contains(word))
            }
        }
    }

    @Test
    fun theMainSourceSetOnlyKnowsTheNoOpProbe() {
        val mentioning = sourcesUnder("src/main").filter { it.readText().contains("RecoveryProbe") }.map { it.name }.sorted()
        // The interface and its no-op default, the Hilt optional binding, and the two classes that use it.
        assertEquals(listOf("DatabaseHelper.kt", "DictionaryRecovery.kt", "RecoveryModule.kt", "RecoveryProbe.kt"), mentioning)
    }
}
