package com.mynasmah.mykamus.ui

import android.content.Context
import android.content.Intent
import android.view.KeyEvent
import android.view.View
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.PerformException
import androidx.test.espresso.UiController
import androidx.test.espresso.ViewAction
import androidx.test.espresso.ViewAssertion
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.closeSoftKeyboard
import androidx.test.espresso.action.ViewActions.pressImeActionButton
import androidx.test.espresso.action.ViewActions.pressKey
import androidx.test.espresso.action.ViewActions.replaceText
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.hasFocus
import androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom
import androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.isSelected
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mynasmah.mykamus.R
import com.mynasmah.mykamus.data.DatabaseHelper
import com.mynasmah.mykamus.ui.view.activity.MainActivity
import com.mynasmah.mykamus.utils.AdConsent
import com.mynasmah.mykamus.utils.Constants
import org.hamcrest.Matcher
import org.hamcrest.Matchers.allOf
import org.hamcrest.Matchers.containsString
import org.hamcrest.Matchers.equalToIgnoringCase
import org.hamcrest.Matchers.not
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestName
import org.junit.runner.RunWith

/**
 * The first UI tests of the project: the real search screen, driven with real touch and key events.
 * They exist because screen regressions (for example the dead star buttons of an earlier release) were
 * invisible to every other test.
 *
 * What they need: the dictionary already copied (done in [prepare], so the first-run intro does not
 * start), a device with the app's debug build, and no network (ads and consent may fail quietly).
 * Singletons of the app live for the whole run, so a test must leave the saved bookmarks as it found them.
 */
@RunWith(AndroidJUnit4::class)
class SearchScreenSmokeTest {

    private val target = InstrumentationRegistry.getInstrumentation().targetContext

    @get:Rule
    val testName = TestName()

    /**
     * A screenshot of the screen as it is when a wait times out, saved where `adb pull` can still reach it after
     * the app is removed: `adb pull /data/local/tmp/ui_<test name>.png`. (A rule cannot do this: it runs after
     * the activity has been closed.)
     */
    private fun screenshot(label: String = "") {
        try {
            val file = "/data/local/tmp/ui_${testName.methodName}${label}.png"
            val output = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand("screencap -p $file")
            ParcelFileDescriptor.AutoCloseInputStream(output).use { it.readBytes() }   // wait until the command ends
            Log.i("SPRINT3-UI", "screenshot of the failure: $file")
        } catch (ignored: Exception) {
            Log.w("SPRINT3-UI", "could not take a screenshot", ignored)
        }
    }

    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun prepare() {
        DatabaseHelper(target).ensureDatabase()
        // Ads off: an ad's WebView can block the main thread for seconds on an emulator (see AdConsent.NO_ADS).
        val intent = Intent(target, MainActivity::class.java).putExtra(AdConsent.EXTRA_DEBUG, AdConsent.NO_ADS)
        scenario = ActivityScenario.launch(intent)
    }

    @After
    fun close() {
        scenario?.close()
    }

    // ------------------------------------------------------------------------------- helpers

    private fun <T> eventually(timeoutMs: Long = 45_000, takeScreenshot: Boolean = true, block: () -> T): T {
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
        if (takeScreenshot) screenshot()
        throw AssertionError("Condition not met within $timeoutMs ms", last)
    }

    private fun showPage(title: String) {
        // the label in the language selector (the word also appears on the start page, as a label and on recent searches)
        val tab = allOf(withText(equalToIgnoringCase(title)), isDescendantOfA(withId(R.id.tabs)), isDisplayed())
        onView(tab).perform(click())

        // The pager settles after the tap; searching before that would search (and then be reset by) the old page.
        eventually { onView(allOf(tab, isSelected())).check(matches(isDisplayed())) }
        Thread.sleep(500)
    }

    /**
     * Types [query] and presses the search key, once. (An earlier version pressed it again when nothing started:
     * that hid a real bug, see [anEnterWhoseKeyDownWasSwallowedByTheKeyboardStillSearches].)
     */
    private fun search(query: String) {
        onView(withId(R.id.search_bar_text)).perform(click(), replaceText(query))
        onView(withId(R.id.search_bar_text)).perform(pressKey(KeyEvent.KEYCODE_ENTER))

        val started = searchStarted(10_000)
        // a picture of what was on screen when nothing started (pulled from the device by hand)
        if (!started) screenshot("_nosearch")
        assertTrue("the search key started no search for '$query'", started)
        onView(withId(R.id.search_bar_text)).perform(closeSoftKeyboard())
    }

    /** True once a result, the no-result page or the progress indicator is on screen. */
    private fun searchStarted(timeoutMs: Long): Boolean = try {
        eventually(timeoutMs, takeScreenshot = false) {
            val shown = listOf(R.id.layout_result, R.id.layout_no_result, R.id.progressBar).any { id ->
                runCatching { onView(visible(id)).check(matches(isDisplayed())) }.isSuccess
            }
            if (!shown) throw AssertionError("nothing started")
        }
        true
    } catch (e: AssertionError) {
        false
    }

    private fun visible(id: Int): Matcher<View> = allOf(withId(id), isDisplayed())

    private fun itemCountOfResults(): Int {
        var count = -1
        onView(visible(R.id.list_result)).check(ViewAssertion { view, _ -> count = (view as RecyclerView).adapter?.itemCount ?: 0 })
        return count
    }

    /** A real tap on a child of one row of a RecyclerView (the touch is injected at the child's centre). */
    private fun tapInRow(position: Int, childId: Int?): ViewAction = object : ViewAction {

        override fun getConstraints(): Matcher<View> = allOf(isAssignableFrom(RecyclerView::class.java), isDisplayed())

        override fun getDescription() = "tap ${childId ?: "the row"} of item $position"

        override fun perform(uiController: UiController, view: View) {

            val list = view as RecyclerView
            list.scrollToPosition(position)
            uiController.loopMainThreadUntilIdle()

            val row = list.findViewHolderForAdapterPosition(position)?.itemView
                    ?: throw PerformException.Builder().withActionDescription(description).withViewDescription(view.toString())
                            .withCause(IllegalStateException("No row at $position")).build()

            val child = if (childId == null) row else row.findViewById(childId)

            click().perform(uiController, child)
        }
    }

    private fun savedBookmarks(): String =
            target.getSharedPreferences(Constants.PREF_NAME, Context.MODE_PRIVATE).getString(Constants.PREF_FAVORITES, null).orEmpty()

    // ------------------------------------------------------------------------------- tests

    @Test
    fun anEnglishSearchShowsItsResults() {
        showPage("english")
        search("water")

        eventually {
            onView(visible(R.id.layout_result)).check(matches(isDisplayed()))
            onView(visible(R.id.txt_result)).check(matches(withText(containsString("water"))))
            assertTrue("the result list is empty", itemCountOfResults() > 0)
        }
    }

    @Test
    fun aVocalizedArabicSearchShowsResultsThroughTheFallback() {
        // The Arabic page is the first one. "اَرْسَلَ" matched nothing before the Sprint 2 fallback.
        search("اَرْسَلَ")

        eventually {
            onView(visible(R.id.layout_result)).check(matches(isDisplayed()))
            assertTrue("the result list is empty", itemCountOfResults() > 0)
        }
    }

    @Test
    fun aLateAutocompleteListDoesNotCoverTheResults() {
        showPage("english")
        // Search is pressed straight after the text is set, before the autocomplete's pause in typing is over.
        search("water")

        eventually { assertTrue(itemCountOfResults() > 0) }

        // Wait longer than the pause: a list that was still pending must not appear over the results.
        Thread.sleep(1_500)

        onView(withId(R.id.suggestions_list)).check(matches(not(isDisplayed())))
        onView(visible(R.id.list_result)).check(matches(isDisplayed()))
    }

    @Test
    fun theSearchButtonOfTheSoftKeyboardStartsASearch() {
        showPage("english")
        onView(withId(R.id.search_bar_text)).perform(click(), replaceText("water"))

        // What the keyboard's search button does: performEditorAction(IME_ACTION_SEARCH).
        onView(withId(R.id.search_bar_text)).perform(pressImeActionButton())

        assertTrue("the keyboard's search button started no search", searchStarted(10_000))
        eventually { assertTrue(itemCountOfResults() > 0) }
    }

    /**
     * The bug behind the "Enter sometimes does nothing" report: a key that goes through the input method can lose its
     * DOWN there (Gboard consumes it while it is still starting after the search bar was tapped), so the search bar
     * sees only the UP. The key event stream is replayed here as the search bar saw it, without the keyboard.
     */
    @Test
    fun anEnterWhoseKeyDownWasSwallowedByTheKeyboardStillSearches() {
        showPage("english")
        onView(withId(R.id.search_bar_text)).perform(click(), replaceText("water"))
        eventually { onView(withId(R.id.search_bar_text)).check(matches(hasFocus())) }

        scenario!!.onActivity { activity ->
            val now = android.os.SystemClock.uptimeMillis()
            activity.dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER, 0))
        }

        assertTrue("an Enter that arrived as an UP only started no search", searchStarted(10_000))
        eventually { assertTrue(itemCountOfResults() > 0) }
    }

    @Test
    fun aSearchWithNoMatchShowsTheNoResultPage() {
        showPage("english")
        search("zzqxjk")

        eventually { onView(visible(R.id.layout_no_result)).check(matches(isDisplayed())) }
    }

    @Test
    fun tappingTheStarOfAResultBookmarksItAndTappingAgainRemovesIt() {
        showPage("english")
        search("water")
        eventually { assertTrue(itemCountOfResults() > 0) }

        val before = savedBookmarks()

        onView(visible(R.id.list_result)).perform(tapInRow(0, R.id.btn_fav))
        eventually { assertTrue("the bookmark was not saved", savedBookmarks() != before) }

        // leave the saved data as it was found
        onView(visible(R.id.list_result)).perform(tapInRow(0, R.id.btn_fav))
        eventually { assertTrue("the bookmark was not removed again", savedBookmarks() == before || !savedBookmarks().contains("water", ignoreCase = true)) }
    }

    @Test
    fun tappingAResultOpensItsDetailsAndBackReturns() {
        showPage("english")
        search("water")
        eventually { assertTrue(itemCountOfResults() > 0) }

        onView(visible(R.id.list_result)).perform(tapInRow(0, null))

        eventually { onView(visible(R.id.erti_1)).check(matches(isDisplayed())) }

        pressBack()

        eventually { onView(visible(R.id.list_result)).check(matches(isDisplayed())) }
    }

    @Test
    fun theSearchBarKeepsWhatWasSearchedAfterReturningFromDetails() {
        showPage("english")
        search("book")
        eventually { assertTrue(itemCountOfResults() > 0) }

        onView(visible(R.id.list_result)).perform(tapInRow(0, null))
        eventually { onView(visible(R.id.erti_1)).check(matches(isDisplayed())) }
        pressBack()

        eventually {
            onView(visible(R.id.txt_result)).check(matches(withText(containsString("book"))))
            assertFalse("the result list is empty", itemCountOfResults() == 0)
        }
    }
}
