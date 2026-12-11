package com.mynasmah.mykamus.ui.view.activity

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mynasmah.mykamus.data.BookmarkRepository
import com.mynasmah.mykamus.data.model.Kamus
import com.mynasmah.mykamus.utils.Constants
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * The details screen of one word. The word arrives as the activity's intent extras, which the
 * [SavedStateHandle] hands over, and the font size lives in it too, so a rotation keeps both.
 */
@HiltViewModel
class DetailsViewModel @Inject constructor(
        private val savedStateHandle: SavedStateHandle,
        private val bookmarks: BookmarkRepository
) : ViewModel() {

    /** The language page the word came from (arab, melayu or english). */
    val language: String = savedStateHandle[Constants.EXTRA_BAHASA] ?: ""

    val kamus: Kamus = Kamus().apply {
        id = savedStateHandle[Constants.EXTRA_ERTI_0] ?: 0
        arab_1 = savedStateHandle[Constants.EXTRA_ERTI_1]
        arab_2 = savedStateHandle[Constants.EXTRA_ERTI_2]
        melayu = savedStateHandle[Constants.EXTRA_ERTI_3]
        english = savedStateHandle[Constants.EXTRA_ERTI_4]
    }

    /** Whether the word is a favorite of the language it was opened from (the same word can be one in another language). */
    val isBookmarked: StateFlow<Boolean> = bookmarks.ids
            .map { kamus.id in it[language].orEmpty() }
            .stateIn(viewModelScope, SharingStarted.Eagerly, bookmarks.isBookmarked(kamus, language))

    /** Applies the star the user just set and returns whether the word is now bookmarked. */
    fun setBookmarked(bookmarked: Boolean): Boolean {
        bookmarks.set(kamus, language, bookmarked)
        return bookmarks.isBookmarked(kamus, language)
    }

    /** Text size in sp of the word text; the Arabic line is drawn 4 larger. */
    val fontSize: StateFlow<Float> = savedStateHandle.getStateFlow(FONT_SIZE, DEFAULT_FONT_SIZE)

    /** The text size chosen in Appearance, used when the screen is first opened (a rotation keeps the user's changes). */
    fun setFontSize(sp: Float) {
        savedStateHandle[FONT_SIZE] = sp.coerceIn(MIN_FONT_SIZE, MAX_FONT_SIZE)
    }

    fun biggerFont() {
        savedStateHandle[FONT_SIZE] = (fontSize.value + 1f).coerceAtMost(MAX_FONT_SIZE)
    }

    fun smallerFont() {
        savedStateHandle[FONT_SIZE] = (fontSize.value - 1f).coerceAtLeast(MIN_FONT_SIZE)
    }

    companion object {
        const val DEFAULT_FONT_SIZE = 14f
        const val MIN_FONT_SIZE = 10f
        const val MAX_FONT_SIZE = 22f

        private const val FONT_SIZE = "font_size"
    }
}
