package com.mynasmah.mykamus.ui.view.activity

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import com.mynasmah.mykamus.ui.home.LookUpText
import com.mynasmah.mykamus.utils.Constants

/**
 * "MyKamus" in the menu of text selected in another app, and in its Share list. It has no screen of its own: it hands the
 * word to the home screen of MyKamus and closes.
 */
class ActivityLookUp : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val selected = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT) ?: intent.getCharSequenceExtra(Intent.EXTRA_TEXT)
        val query = LookUpText.clean(selected)

        val home = Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        if (query.isNotEmpty()) home.putExtra(Constants.EXTRA_LOOK_UP, query)

        startActivity(home)
        finish()
    }
}
