package com.mynasmah.mykamus.ui.view.home

import androidx.annotation.StringRes
import com.mynasmah.mykamus.R
import com.mynasmah.mykamus.data.recovery.FailureKind

/** The text that says why the dictionary cannot be used. */
@StringRes
fun FailureKind.messageRes(): Int = when (this) {
    FailureKind.PERMISSION -> R.string.error_permission
    FailureKind.IO -> R.string.error_io
    FailureKind.STORAGE_FULL -> R.string.error_storage_full
    FailureKind.READ_ONLY -> R.string.error_read_only
    FailureKind.OPEN_FAILED -> R.string.error_open_failed
    FailureKind.NOT_A_FILE -> R.string.error_not_a_file
    FailureKind.DAMAGED_UNRECOVERED -> R.string.error_damaged
    FailureKind.SOURCE_REJECTED -> R.string.error_source
    FailureKind.NO_CONNECTION -> R.string.error_no_connection
    FailureKind.UNKNOWN -> R.string.error_unknown
}
