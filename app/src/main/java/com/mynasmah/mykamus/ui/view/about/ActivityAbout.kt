package com.mynasmah.mykamus.ui.view.about

import com.mynasmah.mykamus.ui.designsystem.setComposeScreen
import com.mynasmah.mykamus.ui.screens.AboutActions
import com.mynasmah.mykamus.ui.screens.AboutScreen
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.mynasmah.mykamus.R
import com.mynasmah.mykamus.utils.Constants
import com.mynasmah.mykamus.utils.setupEdgeToEdge

/** About MyKamus: the official logo, the version, what the app is, and who made it. */
class ActivityAbout : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        setupEdgeToEdge(darkHeader = false)
        super.onCreate(savedInstanceState)

        showComposeScreen()
    }

    private fun open(intent: Intent) {
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, R.string.about_no_app, Toast.LENGTH_SHORT).show()
        }
    }

    private fun showComposeScreen() {
        setComposeScreen {
            AboutScreen(getString(R.string.app_version_detail), AboutActions(
                    onBack = { finish() },
                    onWebsite = { open(Intent(Intent.ACTION_VIEW, Uri.parse(Constants.WEB))) },
                    onEmail = { open(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + getString(R.string.about_email_address)))) },
                    onPrivacyPolicy = { open(Intent(Intent.ACTION_VIEW, Uri.parse(getString(R.string.about_privacy_url)))) },
            ))
        }
    }

}
