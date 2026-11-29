package com.mynasmah.mykamus.ui.view.activity

import android.os.Bundle
import androidx.activity.addCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.mynasmah.mykamus.R
import com.mynasmah.mykamus.utils.AdConsent
import com.mynasmah.mykamus.utils.limitContentWidth
import com.mynasmah.mykamus.utils.setupEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint


/**
 * Created by ANAS on 2017/02/05.
 */

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        // Must run before super.onCreate(): swaps the launch theme for AppTheme once the first frame is ready.
        installSplashScreen()
        setupEdgeToEdge()
        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_main)
        limitContentWidth()

        AdConsent.gather(this, intent.getStringExtra(AdConsent.EXTRA_DEBUG))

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
