package com.mynasmah.mykamus.ui.view.activity

import android.os.Bundle
import androidx.activity.addCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.mynasmah.mykamus.R
import com.mynasmah.mykamus.utils.setupEdgeToEdge


/**
 * Created by ANAS on 2017/02/05.
 */

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        setupEdgeToEdge()
        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_main)

        // Replaces onBackPressed(), which is not called when predictive back is on (target SDK 36).
        onBackPressedDispatcher.addCallback(this) { confirmExit() }
    }

    fun confirmExit() {
        AlertDialog.Builder(this)
                .setTitle("Really Exit?")
                .setMessage("Are you sure you want to exit?")
                .setNegativeButton(R.string.no, null)
                .setPositiveButton(R.string.yes) { _, _ -> finish() }
                .create()
                .show()
    }

}
