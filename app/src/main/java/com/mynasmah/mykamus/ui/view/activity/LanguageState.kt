package com.mynasmah.mykamus.ui.view.activity

import androidx.lifecycle.SavedStateHandle
import com.mynasmah.mykamus.utils.Constants
import com.mynasmah.mykamus.utils.LANGUAGE
import kotlinx.coroutines.flow.StateFlow

/**
 * The language a screen shows (arab, melayu or english), kept in this [SavedStateHandle] under [Constants.EXTRA_BAHASA]: the screen
 * is opened with it as an intent extra, the user can change it, and a rotation keeps it. A missing value, or one that is not a
 * language, is corrected to Arabic.
 */
internal fun SavedStateHandle.languageState(): StateFlow<String> {

    val current = get<String>(Constants.EXTRA_BAHASA)

    if (LANGUAGE.entries.none { it.text == current }) set(Constants.EXTRA_BAHASA, Constants.AR)

    return getStateFlow(Constants.EXTRA_BAHASA, Constants.AR)
}
