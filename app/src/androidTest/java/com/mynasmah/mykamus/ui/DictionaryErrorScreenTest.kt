package com.mynasmah.mykamus.ui

import android.content.Intent
import android.system.Os
import android.util.Log
import android.view.KeyEvent
import android.view.View
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.ViewAssertion
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.closeSoftKeyboard
import androidx.test.espresso.action.ViewActions.pressKey
import androidx.test.espresso.action.ViewActions.replaceText
import androidx.test.espresso.assertion.ViewAssertions.doesNotExist
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.isSelected
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mynasmah.mykamus.R
import com.mynasmah.mykamus.data.DatabaseHelper
import com.mynasmah.mykamus.data.recovery.DictionaryIntegrity
import com.mynasmah.mykamus.ui.view.activity.MainActivity
import com.mynasmah.mykamus.utils.AdConsent
import com.mynasmah.mykamus.utils.Constants
import org.hamcrest.Matcher
import org.hamcrest.Matchers.allOf
import org.hamcrest.Matchers.equalToIgnoringCase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

/**
 * C1-T26: a dictionary that cannot be repaired is an ERROR STATE on the search screen, not an empty result page; the
 * Retry button is a new search and works once the cause is gone (docs/architecture/SPRINT_4_PLAN.md, 6.1.3 and 6.1.6).
 *
 * The damage here is "damaged file in a directory the app cannot write": the diagnosis says READ-ONLY, nothing is
 * replaced, and the screen must say why. It is made on the app's own copy of the dictionary and always undone.
 *
 * Run it in its OWN instrumentation call (`-e class com.mynasmah.mykamus.ui.DictionaryErrorScreenTest`): the app's
 * single DatabaseHelper keeps its connection for the life of the process, and an earlier test that replaced or
 * deleted the file in the same process leaves that connection on an old file that the damage below cannot reach.
 */
@RunWith(AndroidJUnit4::class)
class DictionaryErrorScreenTest {

    private val target = InstrumentationRegistry.getInstrumentation().targetContext
    private val dictionary: File = target.getDatabasePath(Constants.DB_NAME)
    private val dir: File = dictionary.parentFile!!
    private val dirMode = Os.stat(dir.path).st_mode and "7777".toInt(8)

    private var scenario: ActivityScenario<MainActivity>? = null

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    @Before
    fun prepare() {
        DatabaseHelper(target).ensureDatabase()
        assertEquals("the dictionary the test starts from is the original", DictionaryIntegrity.EXPECTED_SHA256, sha256(dictionary))
        val intent = Intent(target, MainActivity::class.java).putExtra(AdConsent.EXTRA_DEBUG, AdConsent.NO_ADS)
        scenario = ActivityScenario.launch(intent)
    }

    @After
    fun finish() {
        try {
            Os.chmod(dir.path, dirMode)
        } catch (ignored: Exception) {
        }
        scenario?.close()
        // leave the app's copy as it was found, whatever happened
        if (dictionary.exists() && sha256(dictionary) != DictionaryIntegrity.EXPECTED_SHA256) dictionary.delete()
        DatabaseHelper(target).ensureDatabase()
    }

    private fun <T> eventually(timeoutMs: Long = 45_000, block: () -> T): T {
        val deadline = System.currentTimeMillis() + timeoutMs
        var last: Throwable? = null
        while (System.currentTimeMillis() < deadline) {
            try {
                return block()
            } catch (e: Throwable) {
                last = e
                Thread.sleep(150)
            }
        }
        throw AssertionError("Condition not met within $timeoutMs ms", last)
    }

    private fun visible(id: Int): Matcher<View> = allOf(withId(id), isDisplayed())

    private fun itemCountOfResults(): Int {
        var count = -1
        onView(visible(R.id.list_result)).check(ViewAssertion { view, _ -> count = (view as RecyclerView).adapter?.itemCount ?: 0 })
        return count
    }

    @Test
    fun aDictionaryThatCannotBeRepairedShowsAnErrorAndRetryWorksOnceTheCauseIsGone() {

        // the English page
        // the label in the language selector (the word also appears on the start page, as a label and on recent searches)
        val tab = allOf(withText(equalToIgnoringCase("english")), isDescendantOfA(withId(R.id.tabs)), isDisplayed())
        onView(tab).perform(click())
        eventually { onView(allOf(tab, isSelected())).check(matches(isDisplayed())) }
        Thread.sleep(500)

        // damage the file in place, and take away the right to write in its directory
        FileOutputStream(dictionary, false).use { it.write(ByteArray(8192) { 9 }) }
        Os.chmod(dir.path, "555".toInt(8))

        onView(withId(R.id.search_bar_text)).perform(click(), replaceText("water"))
        onView(withId(R.id.search_bar_text)).perform(pressKey(KeyEvent.KEYCODE_ENTER))

        eventually {
            onView(visible(R.id.layout_error)).check(matches(isDisplayed()))
            onView(visible(R.id.txt_error_message)).check(matches(withText(R.string.error_read_only)))
            onView(visible(R.id.txt_retry)).check(matches(isDisplayed()))
        }
        // it is not the empty result page, and no result list is shown
        // (every page of the pager has the same ids, so "hidden" means: no DISPLAYED view has the id)
        onView(visible(R.id.layout_no_result)).check(doesNotExist())
        onView(visible(R.id.layout_result)).check(doesNotExist())
        Log.i("C1T26", "error state shown: layout_error visible, message=\"${target.getString(R.string.error_read_only)}\", no-result page and result list hidden")

        onView(withId(R.id.search_bar_text)).perform(closeSoftKeyboard())

        // the cause is gone: Retry is a new search, and it repairs the dictionary once
        Os.chmod(dir.path, dirMode)
        onView(visible(R.id.txt_retry)).perform(click())

        eventually {
            onView(visible(R.id.layout_result)).check(matches(isDisplayed()))
            assertTrue("the result list is empty", itemCountOfResults() > 0)
        }
        onView(visible(R.id.layout_error)).check(doesNotExist())
        assertEquals("Retry replaced the damaged file with the original dictionary", DictionaryIntegrity.EXPECTED_SHA256, sha256(dictionary))
        Log.i("C1T26", "Retry after the cause was gone: results shown, error hidden, dictionary SHA-256 is the original")
    }
}
