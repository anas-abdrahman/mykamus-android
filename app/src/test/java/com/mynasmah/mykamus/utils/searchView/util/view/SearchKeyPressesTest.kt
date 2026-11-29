package com.mynasmah.mykamus.utils.searchView.util.view

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * One press of Enter must start exactly one search, whichever of its DOWN and UP events reach the search bar.
 * The sequences below are the ones seen on a device (Sprint 3 integration review): the keyboard's search
 * button sends a DOWN and an UP, and a key that passes through the input method can lose its DOWN there.
 */
class SearchKeyPressesTest {

    private val down = KeyEvent.ACTION_DOWN
    private val up = KeyEvent.ACTION_UP

    /** How many searches the events start, each given as (action, repeatCount, downTime). */
    private fun searches(vararg events: Triple<Int, Int, Long>): Int {
        val presses = SearchKeyPresses()
        return events.count { (action, repeat, downTime) -> presses.shouldSearch(action, repeat, downTime) }
    }

    @Test
    fun aNormalPressSearchesOnce() {
        assertEquals(1, searches(Triple(down, 0, 1_000L), Triple(up, 0, 1_000L)))
    }

    @Test
    fun aPressWhoseDownWasSwallowedByTheKeyboardStillSearches() {
        // The failure seen on the emulator: the view received the UP only.
        assertEquals(1, searches(Triple(up, 0, 1_000L)))
    }

    @Test
    fun aPressWhoseUpNeverArrivesSearches() {
        assertEquals(1, searches(Triple(down, 0, 1_000L)))
    }

    @Test
    fun twoPressesSearchTwice() {
        assertEquals(2, searches(Triple(down, 0, 1_000L), Triple(up, 0, 1_000L), Triple(down, 0, 2_000L), Triple(up, 0, 2_000L)))
    }

    @Test
    fun aLonePressAfterANormalOneSearchesAgain() {
        assertEquals(2, searches(Triple(down, 0, 1_000L), Triple(up, 0, 1_000L), Triple(up, 0, 2_000L)))
    }

    @Test
    fun holdingTheKeyDoesNotSearchAgain() {
        assertEquals(1, searches(Triple(down, 0, 1_000L), Triple(down, 1, 1_000L), Triple(down, 2, 1_000L), Triple(up, 0, 1_000L)))
    }

    @Test
    fun aDownAfterADownWithTheSameTimeStillSearches() {
        // Some injectors leave the time at 0 for every event: each DOWN is a new press.
        assertEquals(2, searches(Triple(down, 0, 0L), Triple(up, 0, 0L), Triple(down, 0, 0L), Triple(up, 0, 0L)))
    }

    @Test
    fun otherActionsNeverSearch() {
        val presses = SearchKeyPresses()
        assertFalse(presses.shouldSearch(KeyEvent.ACTION_MULTIPLE, 0, 1_000L))
        assertTrue(presses.shouldSearch(down, 0, 1_000L))
    }
}
