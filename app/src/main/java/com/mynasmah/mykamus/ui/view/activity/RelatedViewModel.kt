package com.mynasmah.mykamus.ui.view.activity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mynasmah.mykamus.data.online.DictionaryApi
import com.mynasmah.mykamus.data.online.Related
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
 * The verified related words of the one on the details screen, and where to suggest a correction. They come from the
 * website only: without a connection there is neither, and the screen simply leaves them out.
 */
@HiltViewModel
class RelatedViewModel @Inject constructor(
        private val api: DictionaryApi,
        @IoDispatcher private val io: CoroutineDispatcher
) : ViewModel() {

    private val _related = MutableStateFlow(Related())
    val related: StateFlow<Related> = _related.asStateFlow()

    private var loaded = false

    fun load(id: Int) {
        if (loaded) return
        loaded = true
        viewModelScope.launch {
            _related.value = withContext(io) {
                try {
                    api.related(id)
                } catch (e: IOException) {
                    Related()
                }
            }
        }
    }
}
