package com.mynasmah.mykamus.utils

import androidx.appcompat.app.AppCompatDelegate

/** The light/dark choice in Appearance: "light" (the default), "dark", or "system" to follow the device. */
object ThemeMode {

    fun apply(value: String?) {
        AppCompatDelegate.setDefaultNightMode(
                when (value) {
                    "light" -> AppCompatDelegate.MODE_NIGHT_NO
                    "dark" -> AppCompatDelegate.MODE_NIGHT_YES
                    else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                }
        )
    }
}
