package com.mynasmah.mykamus.utils.searchView

import android.os.SystemClock
import android.view.ContextThemeWrapper
import android.view.KeyEvent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mynasmah.mykamus.utils.searchView.util.view.SearchInputView
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The real search input with the key events of one Enter press, in the shapes seen on a device: the keyboard's search
 * button (DOWN then UP), a key that lost its DOWN in the input method (UP only), and a key that lost its UP. In each,
 * the press must start exactly one search. See `SearchKeyPresses` for why.
 */
@RunWith(AndroidJUnit4::class)
class SearchInputViewKeyInstrumentedTest {

    private fun searchesFor(block: (SearchInputView, (Int, Long, Long) -> KeyEvent) -> Unit): Int {
        var searches = 0
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val context = ContextThemeWrapper(InstrumentationRegistry.getInstrumentation().targetContext, androidx.appcompat.R.style.Theme_AppCompat)
            val input = SearchInputView(context)
            input.setOnSearchKeyListener { searches++ }

            fun key(action: Int, downTime: Long, eventTime: Long) =
                    KeyEvent(downTime, eventTime, action, KeyEvent.KEYCODE_ENTER, 0)

            block(input, ::key)
        }
        return searches
    }

    @Test
    fun aDownAndAnUpOfOnePressSearchOnce() {
        val now = SystemClock.uptimeMillis()
        assertEquals(1, searchesFor { input, key ->
            input.dispatchKeyEvent(key(KeyEvent.ACTION_DOWN, now, now))
            input.dispatchKeyEvent(key(KeyEvent.ACTION_UP, now, now + 40))
        })
    }

    @Test
    fun anUpWhoseDownWasLostStillSearches() {
        val now = SystemClock.uptimeMillis()
        assertEquals(1, searchesFor { input, key -> input.dispatchKeyEvent(key(KeyEvent.ACTION_UP, now, now + 40)) })
    }

    @Test
    fun aDownWhoseUpWasLostStillSearches() {
        val now = SystemClock.uptimeMillis()
        assertEquals(1, searchesFor { input, key -> input.dispatchKeyEvent(key(KeyEvent.ACTION_DOWN, now, now)) })
    }

    @Test
    fun twoPressesSearchTwice() {
        val first = SystemClock.uptimeMillis()
        val second = first + 500
        assertEquals(2, searchesFor { input, key ->
            input.dispatchKeyEvent(key(KeyEvent.ACTION_DOWN, first, first))
            input.dispatchKeyEvent(key(KeyEvent.ACTION_UP, first, first + 40))
            input.dispatchKeyEvent(key(KeyEvent.ACTION_UP, second, second + 40))
        })
    }

    @Test
    fun theEventsAreConsumedSoNothingElseReactsToEnter() {
        var consumed = false
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val context = ContextThemeWrapper(InstrumentationRegistry.getInstrumentation().targetContext, androidx.appcompat.R.style.Theme_AppCompat)
            val input = SearchInputView(context)
            input.setOnSearchKeyListener { }
            val now = SystemClock.uptimeMillis()
            consumed = input.dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER, 0))
        }
        assertEquals(true, consumed)
    }
}
