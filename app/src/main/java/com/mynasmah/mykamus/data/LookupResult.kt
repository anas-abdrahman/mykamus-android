package com.mynasmah.mykamus.data

import com.mynasmah.mykamus.data.model.Kamus
import com.mynasmah.mykamus.data.recovery.FailureKind

/** The outcome of a dictionary search. [Failed] is not [NotFound]: the dictionary could not be read. */
sealed interface LookupResult {

    data class Found(val items: List<Kamus>) : LookupResult

    /** The dictionary was read and holds nothing for the query. */
    data object NotFound : LookupResult

    data class Failed(val kind: FailureKind) : LookupResult
}
