package com.mynasmah.mykamus.ui.view.activity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mynasmah.mykamus.data.online.DictionaryApi
import com.mynasmah.mykamus.data.online.RelatedWord
import com.mynasmah.mykamus.di.IoDispatcher
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The verified related words of the one on the details screen. They come from the website only: without a connection
 * there are none to show, and the screen simply leaves the list out.
 */
@HiltViewModel
class RelatedViewModel @Inject constructor(
        private val api: DictionaryApi,
        @IoDispatcher private val io: CoroutineDispatcher
) : ViewModel() {

    private val _words = MutableStateFlow<List<RelatedWord>>(emptyList())
    val words: StateFlow<List<RelatedWord>> = _words.asStateFlow()

    private var loaded = false

    fun load(id: Int) {
        if (loaded) return
        loaded = true
        viewModelScope.launch {
            _words.value = withContext(io) {
                try {
                    api.related(id)
                } catch (e: IOException) {
                    emptyList()
                }
            }
        }
    }
}
