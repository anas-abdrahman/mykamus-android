package com.mynasmah.mykamus.ui.view.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mynasmah.mykamus.data.Dictionary
import com.mynasmah.mykamus.data.model.Kamus
import com.mynasmah.mykamus.di.IoDispatcher
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.TimeZone
import javax.inject.Inject
import kotlin.random.Random

/**
 * "Discover a word" on the start page: one REAL entry of the dictionary, read from the database. Nothing is made up: when
 * the dictionary cannot give an entry, [entry] stays null and the card is not shown.
 *
 * The first entry is the entry of the day (the same all day, another tomorrow); [another] draws a different one. It is shared
 * by the three language pages (it belongs to the home screen), so they show the same word, and it survives a rotation.
 */
@HiltViewModel
class DiscoverViewModel @Inject constructor(
        private val dictionary: Dictionary,
        @IoDispatcher private val io: CoroutineDispatcher
) : ViewModel() {

    private val _entry = MutableStateFlow<Kamus?>(null)

    /** The entry to show, or null until there is one (and for good when the dictionary cannot give any). */
    val entry: StateFlow<Kamus?> = _entry.asStateFlow()

    private var loading: Job? = null

    init {
        load(dailySeed(System.currentTimeMillis()))
    }

    /** Draws another real entry. The one on show stays when the dictionary has nothing to give. */
    fun another() = load(Random.nextLong(0, Int.MAX_VALUE.toLong()))

    private fun load(seed: Long) {

        loading?.cancel()

        loading = viewModelScope.launch {

            val found = withContext(io) {

                // On the very first run the dictionary is still being copied out of the app: wait for it, a little, instead of
                // reading (and "repairing") a file that is not there yet.
                var waited = 0
                while (!dictionary.databaseExists() && waited++ < MAX_WAITS) delay(WAIT_MS)

                if (!dictionary.databaseExists()) {
                    null
                } else {
                    val first = dictionary.discover(seed)
                    // "Another" must not give the word that is already there.
                    if (first != null && first.id == _entry.value?.id) dictionary.discover(seed + 1) ?: first else first
                }
            }

            if (found != null) _entry.value = found
        }
    }

    companion object {

        const val WAIT_MS = 250L
        const val MAX_WAITS = 80   // 20 seconds: a first-run copy takes a few

        private const val MILLIS_PER_DAY = 86_400_000L
        private const val SPREAD = 48_271L            // consecutive days must not pick neighbouring entries
        private const val MODULUS = 2_147_483_647L

        /** The seed of the entry of the day: the same for the whole (local) day, a different one the next day. */
        fun dailySeed(nowMillis: Long, zoneOffsetMillis: Int = TimeZone.getDefault().getOffset(nowMillis)): Long {
            val day = Math.floorDiv(nowMillis + zoneOffsetMillis, MILLIS_PER_DAY)
            return Math.floorMod(day * SPREAD, MODULUS)
        }
    }
}
