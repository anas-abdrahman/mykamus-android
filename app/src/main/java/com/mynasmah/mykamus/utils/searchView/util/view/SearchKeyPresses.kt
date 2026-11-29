package com.mynasmah.mykamus.utils.searchView.util.view

import android.view.KeyEvent

/**
 * Decides which key events of the Enter key start a search, so that one press searches exactly once.
 *
 * A press is a DOWN followed by an UP, both carrying the same `downTime`. Which of the two reaches the search
 * bar is not up to the app:
 *
 *  - The keyboard's own search button arrives as a DOWN and an UP (`TextView.onEditorAction`), so searching on
 *    both ran every search twice.
 *  - A key that goes through the input method first (a hardware keyboard, an injected key) is offered to the
 *    keyboard app, which may consume the DOWN: Gboard does so while it is still starting up, right after the
 *    search bar was tapped. The search bar then sees only the UP. Searching on the DOWN alone made such a
 *    press do nothing.
 *
 * So the first event of a press that arrives starts the search; the other event of the same press does not.
 * Holding the key down (repeats) does not search again.
 */
class SearchKeyPresses {

    private var lastDownTime = NONE

    /** True when this Enter event should start a search. */
    fun shouldSearch(action: Int, repeatCount: Int, downTime: Long): Boolean {
        when (action) {
            KeyEvent.ACTION_DOWN -> {
                if (repeatCount > 0) return false
                lastDownTime = downTime
                return true
            }
            KeyEvent.ACTION_UP -> {
                if (downTime == lastDownTime) return false   // its DOWN already searched
                lastDownTime = downTime
                return true
            }
        }
        return false
    }

    private companion object {
        const val NONE = Long.MIN_VALUE
    }
}
