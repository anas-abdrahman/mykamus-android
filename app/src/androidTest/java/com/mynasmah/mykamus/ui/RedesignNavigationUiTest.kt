package com.mynasmah.mykamus.ui

import android.content.Context
import android.content.Intent
import android.view.KeyEvent
import android.view.View
import android.widget.Checkable
import android.widget.TextView
import androidx.preference.PreferenceManager
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.PerformException
import androidx.test.espresso.UiController
import androidx.test.espresso.ViewAction
import androidx.test.espresso.ViewAssertion
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.closeSoftKeyboard
import androidx.test.espresso.action.ViewActions.pressKey
import androidx.test.espresso.action.ViewActions.replaceText
import androidx.test.espresso.action.ViewActions.scrollTo
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.assertion.ViewAssertions.doesNotExist
import androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.hasFocus
import androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.isSelected
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.hamcrest.TypeSafeMatcher
import com.mynasmah.mykamus.R
import com.mynasmah.mykamus.data.DatabaseHelper
import com.mynasmah.mykamus.ui.view.activity.MainActivity
import com.mynasmah.mykamus.utils.AdConsent
import com.mynasmah.mykamus.utils.Constants
import com.mynasmah.mykamus.utils.ThemeMode
import org.hamcrest.Description
import org.hamcrest.Matcher
import org.hamcrest.Matchers.allOf
import org.hamcrest.Matchers.containsString
import org.hamcrest.Matchers.equalToIgnoringCase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The MyKamus redesign, driven with real touch events: the bottom navigation, the shortcuts of the home screen, the
 * settings screens (appearance, language, offline pack, about), the favorites and the history. What each test changes in
 * the app's data, it puts back (theme, text size, favorites); the history is cleared by the test that clears it.
 */
@RunWith(AndroidJUnit4::class)
class RedesignNavigationUiTest {

    private val target = InstrumentationRegistry.getInstrumentation().targetContext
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
        // leave the theme and the text size as they were found by default
        val preferences = PreferenceManager.getDefaultSharedPreferences(target)
        preferences.edit().putString(Constants.PREF_THEME, "light").putString(Constants.PREF_FONT_SIZE, "14").apply()
        try {
            // Changing the day/night mode recreates the screen that is open: that must happen on the main thread.
            InstrumentationRegistry.getInstrumentation().runOnMainSync { ThemeMode.apply("light") }
        } finally {
            // the screen is closed whatever happened above, so a failure here cannot leave it open under the next test
            scenario?.close()
        }
    }

    // ------------------------------------------------------------------------------- helpers

    // 60 s: a slow or busy machine (an emulator under load) can take half a minute to open a screen
    private fun <T> eventually(timeoutMs: Long = 60_000, block: () -> T): T {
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

    private fun clickVisible(id: Int) = eventually { onView(visible(id)).perform(click()) }

    /** The title of a secondary screen (the header of every screen has the same id). */
    private fun assertTitleContains(text: String) =
            eventually { onView(visible(R.id.screen_title)).check(matches(withText(containsString(text)))) }

    /** The settings button at the end of the app bar of the home screen. */
    private fun openMoreSettings() {
        clickVisible(R.id.btn_settings)
        assertTitleContains(target.getString(R.string.settings_title))
    }

    /** An item of the drawer of the home screen, by its text. */
    private fun openFromDrawer(text: Int) {
        clickVisible(R.id.btn_menu)
        eventually { onView(allOf(withText(text), isDescendantOfA(withId(R.id.nav_view)), isDisplayed())).perform(click()) }
    }

    /** The back arrow in the header of a screen: back to the home screen. */
    private fun backToHome() {
        clickVisible(R.id.iv_back)
        eventually { onView(visible(R.id.tabs)).check(matches(isDisplayed())) }
    }

    /** The language chosen in the selector of the favorites or history screen. */
    private fun chooseLanguageHere(name: String) {
        val tab = allOf(withText(equalToIgnoringCase(name)), isDescendantOfA(withId(R.id.language_selector)), isDisplayed())
        eventually { onView(tab).perform(click()) }
        eventually { onView(allOf(tab, isSelected())).check(matches(isDisplayed())) }
    }

    /** The "English" of the language selector (the word also appears on the start page, as a label and on recent searches). */
    private fun englishTab(): Matcher<View> = allOf(withText(equalToIgnoringCase("english")), isDescendantOfA(withId(R.id.tabs)), isDisplayed())

    private fun showEnglishPage() {
        onView(englishTab()).perform(click())
        eventually { onView(allOf(englishTab(), isSelected())).check(matches(isDisplayed())) }
        Thread.sleep(500)
    }

    /**
     * A view of the language page that is showing. The three pages hold the same ids; the other two are off screen to the side.
     * (Not "displayed": a card further down the start page is not on screen until it is scrolled to.)
     */
    private fun onThePageShowing(id: Int): Matcher<View> = object : TypeSafeMatcher<View>() {

        override fun describeTo(description: Description) {
            description.appendText("view $id of the language page showing")
        }

        override fun matchesSafely(view: View): Boolean {
            if (view.id != id || !view.isShown) return false
            val at = IntArray(2)
            view.getLocationOnScreen(at)
            return at[0] >= 0 && at[0] < view.resources.displayMetrics.widthPixels
        }
    }

    private fun searchWater() {
        showEnglishPage()
        onView(withId(R.id.search_bar_text)).perform(click(), replaceText("water"))
        onView(withId(R.id.search_bar_text)).perform(pressKey(KeyEvent.KEYCODE_ENTER))
        eventually { onView(visible(R.id.layout_result)).check(matches(isDisplayed())) }
        onView(withId(R.id.search_bar_text)).perform(closeSoftKeyboard())
    }

    private fun itemCount(listId: Int): Int {
        var count = -1
        onView(visible(listId)).check(ViewAssertion { view, _ -> count = (view as RecyclerView).adapter?.itemCount ?: 0 })
        return count
    }

    /** A real tap on a child of one row of a RecyclerView. */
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

            click().perform(uiController, if (childId == null) row else row.findViewById(childId))
        }
    }

    private fun preferences() = PreferenceManager.getDefaultSharedPreferences(target)

    // ------------------------------------------------------------------------------- tests

    @Test
    fun theDrawerAndTheAppBarReachEveryScreenAndTheBackArrowGoesHome() {
        eventually { onView(visible(R.id.btn_settings)).check(matches(isDisplayed())) }
        eventually { onView(visible(R.id.txt_brand)).check(matches(withText(R.string.brand_title))) }

        // There is no bottom navigation: Home is the hub, and every screen leaves with its back arrow.
        openFromDrawer(R.string.bookmarks)
        assertTitleContains(target.getString(R.string.favorites_title))
        backToHome()

        openFromDrawer(R.string.history)
        assertTitleContains(target.getString(R.string.history_title))
        backToHome()

        openMoreSettings()
        backToHome()
    }

    @Test
    fun theShortcutsOfTheHomeScreenOpenTheirScreens() {
        clickVisible(R.id.card_favorites)
        assertTitleContains(target.getString(R.string.favorites_title))
        backToHome()

        // the dictionary shortcut puts the cursor in the search field
        eventually { onView(onThePageShowing(R.id.card_dictionary)).perform(click()) }
        eventually { onView(withId(R.id.search_bar_text)).check(matches(hasFocus())) }
        onView(withId(R.id.search_bar_text)).perform(closeSoftKeyboard())
    }

    @Test
    fun theOfflinePackIsInSettingsNotOnTheHomeScreen() {
        // the pack is reached from Settings (More), where it says the dictionary is on the device
        openMoreSettings()
        clickVisible(R.id.row_offline)
        assertTitleContains(target.getString(R.string.offline_title))
        eventually { onView(visible(R.id.txt_pack_status)).check(matches(withText(R.string.offline_status_installed))) }
        pressBack()
    }

    @Test
    fun theRecentSearchesOnTheHomeScreenAreTheRealHistoryAndSeeAllOpensIt() {
        searchWater()

        // The start page again (the cross of the result bar): it lists the search just made
        clickVisible(R.id.txt_result)
        eventually {
            onView(allOf(onThePageShowing(R.id.txt_recent_word), withText("water"))).check(matches(isDisplayed()))
            onView(onThePageShowing(R.id.txt_recent_see_all)).check(matches(isDisplayed()))
        }

        eventually { onView(onThePageShowing(R.id.txt_recent_see_all)).perform(click()) }
        assertTitleContains(target.getString(R.string.history_title))
        eventually { assertTrue("the search is in the history", itemCount(R.id.list_history) >= 1) }
    }

    @Test
    fun theRecentSearchesOfAPageAreOfItsLanguageOnly() {
        searchWater()                                   // an English search
        clickVisible(R.id.txt_result)
        eventually { onView(allOf(onThePageShowing(R.id.txt_recent_word), withText("water"))).check(matches(isDisplayed())) }

        // The Arabic page does not list it.
        val arab = allOf(withText(equalToIgnoringCase("arab")), isDescendantOfA(withId(R.id.tabs)), isDisplayed())
        onView(arab).perform(click())
        eventually { onView(allOf(arab, isSelected())).check(matches(isDisplayed())) }
        Thread.sleep(500)
        onView(allOf(onThePageShowing(R.id.txt_recent_word), withText("water"))).check(doesNotExist())
    }

    @Test
    fun aBlankSearchIsNotASearchAndIsNotRecorded() {
        showEnglishPage()

        openFromDrawer(R.string.history)
        val before = eventually { if (hasList(R.id.list_history)) itemCount(R.id.list_history) else 0 }
        backToHome()

        onView(withId(R.id.search_bar_text)).perform(click(), replaceText("   "))
        onView(withId(R.id.search_bar_text)).perform(pressKey(KeyEvent.KEYCODE_ENTER))
        Thread.sleep(1500)

        // nothing was looked up: the page still shows its start page, not a list of every word
        onView(withId(R.id.search_bar_text)).perform(closeSoftKeyboard())
        eventually { onView(onThePageShowing(R.id.card_dictionary)).check(matches(isDisplayed())) }

        openFromDrawer(R.string.history)
        val after = eventually { if (hasList(R.id.list_history)) itemCount(R.id.list_history) else 0 }
        assertEquals("a blank search was recorded", before, after)
    }

    @Test
    fun discoverAWordIsInTheDrawerAndShowsOneRealEntryOfTheDictionary() {
        openFromDrawer(R.string.home_discover_title)

        var arabic = ""
        var english = ""
        eventually {
            onView(withId(R.id.txt_discover_arabic)).inRoot(isDialog()).check(ViewAssertion { view, error ->
                if (view == null) throw error!!
                arabic = (view as TextView).text.toString()
            })
            onView(withId(R.id.txt_discover_english)).inRoot(isDialog()).check(ViewAssertion { view, error ->
                if (view == null) throw error!!
                english = (view as TextView).text.toString()
            })
            assertTrue("Arabic of the entry is empty", arabic.isNotBlank())
            assertTrue("English of the entry is empty", english.isNotBlank())
        }

        // "View details" opens the details of that same entry
        onView(withText(R.string.discover_open)).inRoot(isDialog()).perform(click())
        eventually { onView(visible(R.id.erti_1)).check(matches(withText(arabic))) }
        eventually { onView(withText(english)).check(matches(isDisplayed())) }
    }

    @Test
    fun anArabicWordWithVowelMarksIsTypedCentredAndClearOfTheIconsAndTheBorder() {
        // The Arabic page is the first one. A word with its vowel marks (harakat) is the tallest thing the field has to hold.
        val word = "\u0645\u064F\u0633\u0652\u062A\u064E\u0634\u0652\u0641\u064E\u0649 \u0627\u0644\u0652\u0645\u064F\u0639\u064E\u0631\u0651\u0650\u0628"
        onView(withId(R.id.search_bar_text)).perform(click(), replaceText(word))
        Thread.sleep(600)

        onView(withId(R.id.search_bar_text)).check(ViewAssertion { view, error ->
            if (view == null) throw error!!
            val input = view as android.widget.EditText
            val layout = input.layout
            val density = input.resources.displayMetrics.density

            // The text fits in the room the field leaves it. (Where it sits in that room, centred, is the field's gravity, which the
            // language-selector test checks; the picture saved below shows it.)
            val room = (input.width - input.compoundPaddingLeft - input.compoundPaddingRight).toFloat()
            assertTrue("the text is wider than the room it has", layout.getLineWidth(0) <= room + 1f)

            // the vowel marks are not cut off: the field is as tall as its text and its vertical padding
            assertTrue("the field is shorter than its text", input.height >= layout.height + input.paddingTop + input.paddingBottom)

            // The room for the text is at least 16dp from the field's border on both sides, and clear of both icons: the search
            // icon at the start and the clear button at the end.
            val at = IntArray(2)
            input.getLocationOnScreen(at)
            val roomLeft = at[0] + input.compoundPaddingLeft
            val roomRight = at[0] + input.width - input.compoundPaddingRight

            val card = input.rootView.findViewById<View>(R.id.search_query_section)
            val cardAt = IntArray(2)
            card.getLocationOnScreen(cardAt)
            assertTrue("less than 16dp from the left border", roomLeft - cardAt[0] >= 16 * density)
            assertTrue("less than 16dp from the right border", cardAt[0] + card.width - roomRight >= 16 * density)

            val icon = input.rootView.findViewById<View>(R.id.left_action)
            val iconAt = IntArray(2)
            icon.getLocationOnScreen(iconAt)
            assertTrue("the text can run under the search icon", roomLeft >= iconAt[0] + icon.width)

            val clear = input.rootView.findViewById<View>(R.id.clear_btn)
            val clearAt = IntArray(2)
            clear.getLocationOnScreen(clearAt)
            assertTrue("the text can run under the clear button", roomRight <= clearAt[0])
        })

        // a picture for looking at (pulled from the device by hand)
        try {
            val output = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand("screencap -p /data/local/tmp/ui_arabic_field.png")
            android.os.ParcelFileDescriptor.AutoCloseInputStream(output).use { it.readBytes() }
        } catch (ignored: Exception) {
        }

        onView(withId(R.id.search_bar_text)).perform(closeSoftKeyboard())
    }

    @Test
    fun theLanguageSelectorSwitchesTheLanguageAndTheSearchFieldFollowsIt() {
        // each language is a selected pill in turn. The hint is in the middle of the field in every language; what is typed stays in the
        // middle in Arabic (right to left) and goes to the start in Malay and English.
        for (name in listOf("melayu", "english", "arab")) {
            val tab = allOf(withText(equalToIgnoringCase(name)), isDescendantOfA(withId(R.id.tabs)), isDisplayed())
            onView(tab).perform(click())
            eventually { onView(allOf(tab, isSelected())).check(matches(isDisplayed())) }

            eventually {
                onView(withId(R.id.search_bar_text)).check(ViewAssertion { view, error ->
                    if (view == null) throw error!!
                    val input = view as android.widget.EditText
                    assertEquals("the hint is in the middle (language $name, text '${input.text}')", android.view.Gravity.CENTER, input.gravity)
                    assertEquals(if (name == "arab") View.TEXT_DIRECTION_RTL else View.TEXT_DIRECTION_LTR, input.textDirection)
                    // the text never runs under the clear button: room at the end (the other edge is checked by the Arabic test, with the icon)
                    val minimum = 16 * view.resources.displayMetrics.density
                    assertTrue("padding at the end ${input.paddingRight} (language $name, minimum $minimum)", input.paddingRight >= minimum)
                })
            }

            // typed text: in the middle for Arabic, at the start for the others
            onView(withId(R.id.search_bar_text)).perform(click(), replaceText(if (name == "arab") "\u0643\u062A\u0627\u0628" else "air"))
            eventually {
                onView(withId(R.id.search_bar_text)).check(ViewAssertion { view, error ->
                    if (view == null) throw error!!
                    val expected = if (name == "arab") android.view.Gravity.CENTER else android.view.Gravity.START or android.view.Gravity.CENTER_VERTICAL
                    assertEquals(expected, (view as android.widget.EditText).gravity)
                })
            }
            onView(withId(R.id.search_bar_text)).perform(replaceText(""), closeSoftKeyboard())
        }
    }

    @Test
    fun theSettingsRowsOpenTheirScreens() {
        openMoreSettings()

        clickVisible(R.id.row_appearance)
        assertTitleContains(target.getString(R.string.appearance_title))
        pressBack()

        clickVisible(R.id.row_language)
        assertTitleContains(target.getString(R.string.language_title))
        // nothing was chosen yet: the device's language is the chosen one, and the languages offered are listed
        eventually {
            onView(withId(R.id.row_lang_system)).check(matches(isSelected()))
            onView(withId(R.id.row_lang_en)).check(matches(isDisplayed()))
            onView(withId(R.id.row_lang_ms)).check(matches(isDisplayed()))
        }
        pressBack()

        clickVisible(R.id.row_offline)
        assertTitleContains(target.getString(R.string.offline_title))
        pressBack()

        // the About row is below the fold on a small screen: scroll to it, then tap
        eventually { onView(withId(R.id.row_about)).perform(scrollTo(), click()) }
        assertTitleContains(target.getString(R.string.about_title))
        eventually {
            onView(visible(R.id.img_logo)).check(matches(isDisplayed()))
            onView(visible(R.id.txt_version)).check(matches(withText(containsString("Version"))))
        }
    }

    @Test
    fun theThemeAndTheTextSizeChosenInAppearanceAreSaved() {
        openMoreSettings()
        clickVisible(R.id.row_appearance)
        assertTitleContains(target.getString(R.string.appearance_title))

        // light is the default
        eventually { onView(visible(R.id.row_theme_light)).check(matches(isSelected())) }

        clickVisible(R.id.row_theme_dark)
        eventually { assertEquals("dark", preferences().getString(Constants.PREF_THEME, null)) }
        // choosing a theme recreates the screen in it; the choice is still the checked one
        eventually { onView(visible(R.id.row_theme_dark)).check(matches(isSelected())) }

        clickVisible(R.id.row_theme_light)
        eventually { assertEquals("light", preferences().getString(Constants.PREF_THEME, null)) }

        clickVisible(R.id.row_size_large)
        eventually { assertEquals("16", preferences().getString(Constants.PREF_FONT_SIZE, null)) }
        eventually { onView(visible(R.id.row_size_large)).check(matches(isSelected())) }

        clickVisible(R.id.row_size_medium)
        eventually { assertEquals("14", preferences().getString(Constants.PREF_FONT_SIZE, null)) }
    }

    @Test
    fun aWordCanBeAddedToTheFavoritesSearchedThereAndRemoved() {
        searchWater()

        // The first result may already be a favorite on this device: start from "not a favorite", and put it back at the end.
        val wasFavorite = firstResultIsFavorite()
        if (wasFavorite) onView(visible(R.id.list_result)).perform(tapInRow(0, R.id.btn_fav))
        eventually { assertTrue(!firstResultIsFavorite()) }

        openFromDrawer(R.string.bookmarks)
        assertTitleContains(target.getString(R.string.favorites_title))
        val before = eventually { if (hasList(R.id.list_fav)) itemCount(R.id.list_fav) else 0 }
        pressBack()
        eventually { onView(visible(R.id.list_result)).check(matches(isDisplayed())) }

        onView(visible(R.id.list_result)).perform(tapInRow(0, R.id.btn_fav))

        openFromDrawer(R.string.bookmarks)
        eventually { assertEquals(before + 1, itemCount(R.id.list_fav)) }

        // a search that matches nothing says so; clearing it brings the list back
        onView(visible(R.id.edit_search_fav)).perform(click(), replaceText("zzzzqq"))
        eventually { onView(visible(R.id.no_match)).check(matches(isDisplayed())) }
        onView(visible(R.id.edit_search_fav)).perform(replaceText("water"), closeSoftKeyboard())
        eventually { assertTrue(itemCount(R.id.list_fav) >= 1) }
        onView(visible(R.id.edit_search_fav)).perform(replaceText(""), closeSoftKeyboard())
        eventually { assertEquals(before + 1, itemCount(R.id.list_fav)) }

        // the newest favorite is the first row: turning its star off removes it
        onView(visible(R.id.list_fav)).perform(tapInRow(0, R.id.btn_fav))
        eventually { assertEquals(before, if (hasList(R.id.list_fav)) itemCount(R.id.list_fav) else 0) }

        if (wasFavorite) {
            // back to how the device was
            pressBack()
            eventually { onView(visible(R.id.list_result)).check(matches(isDisplayed())) }
            onView(visible(R.id.list_result)).perform(tapInRow(0, R.id.btn_fav))
            eventually { assertTrue(firstResultIsFavorite()) }
        }
    }

    @Test
    fun aFavoriteBelongsToTheLanguageItWasStarredIn() {
        searchWater()                                   // the English page

        val wasFavorite = firstResultIsFavorite()
        if (wasFavorite) onView(visible(R.id.list_result)).perform(tapInRow(0, R.id.btn_fav))
        eventually { assertTrue(!firstResultIsFavorite()) }

        // how many favorites Malay has before
        openFromDrawer(R.string.bookmarks)
        chooseLanguageHere("melayu")
        val malayBefore = eventually { if (hasList(R.id.list_fav)) itemCount(R.id.list_fav) else 0 }
        pressBack()
        eventually { onView(visible(R.id.list_result)).check(matches(isDisplayed())) }

        // star the word on the English page
        onView(visible(R.id.list_result)).perform(tapInRow(0, R.id.btn_fav))
        openFromDrawer(R.string.bookmarks)
        val englishNow = eventually { itemCount(R.id.list_fav) }
        assertTrue("the favorite is in the English list", englishNow >= 1)

        // the Malay list did not change
        chooseLanguageHere("melayu")
        val malayAfter = eventually { if (hasList(R.id.list_fav)) itemCount(R.id.list_fav) else 0 }
        assertEquals("a favorite of the English page is not in the Malay list", malayBefore, malayAfter)

        // put it back
        chooseLanguageHere("english")
        eventually { assertEquals(englishNow, itemCount(R.id.list_fav)) }
        onView(visible(R.id.list_fav)).perform(tapInRow(0, R.id.btn_fav))
        if (wasFavorite) {
            pressBack()
            eventually { onView(visible(R.id.list_result)).check(matches(isDisplayed())) }
            onView(visible(R.id.list_result)).perform(tapInRow(0, R.id.btn_fav))
        }
    }

    /** Whether the heart of the first result is on. */
    private fun firstResultIsFavorite(): Boolean {
        var checked = false
        onView(visible(R.id.list_result)).check(ViewAssertion { view, error ->
            if (view == null) throw error!!
            val row = (view as RecyclerView).findViewHolderForAdapterPosition(0)?.itemView
                    ?: throw AssertionError("The first result is not on screen")
            checked = (row.findViewById<View>(R.id.btn_fav) as Checkable).isChecked
        })
        return checked
    }

    @Test
    fun aSearchIsRecordedInTheHistoryAndClearAllEmptiesIt() {
        searchWater()

        openFromDrawer(R.string.history)
        assertTitleContains(target.getString(R.string.history_title))
        eventually { assertTrue("the search is in the history", itemCount(R.id.list_history) >= 1) }

        // "Clear all" clears the language shown (English: the search was made there)
        clickVisible(R.id.txt_remove_all)
        eventually { onView(visible(R.id.no_history)).check(matches(isDisplayed())) }
    }

    private fun hasList(id: Int): Boolean = runCatching { onView(visible(id)).check(matches(isDisplayed())) }.isSuccess
}
