package com.mynasmah.mykamus.ui.view.activity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mynasmah.mykamus.data.online.DictionaryApi
import com.mynasmah.mykamus.di.IoDispatcher
import com.mynasmah.mykamus.ui.details.ReportStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Sends "something is wrong with this word" to the website, where it is reviewed. */
@HiltViewModel
class ReportViewModel @Inject constructor(
        private val api: DictionaryApi,
        @IoDispatcher private val io: CoroutineDispatcher
) : ViewModel() {

    private val _status = MutableStateFlow(ReportStatus.IDLE)
    val status: StateFlow<ReportStatus> = _status.asStateFlow()

    fun send(wordId: Int, message: String) {
        val text = message.trim()
        if (text.isEmpty() || _status.value == ReportStatus.SENDING) return

        _status.value = ReportStatus.SENDING
        viewModelScope.launch {
            _status.value = try {
                withContext(io) { api.report(wordId, text) }
                ReportStatus.SENT
            } catch (e: IOException) {
                ReportStatus.FAILED
            }
        }
    }
}
