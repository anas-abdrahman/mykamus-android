package com.mynasmah.mykamus.ui.view.about

import com.mynasmah.mykamus.ui.designsystem.setComposeScreen
import com.mynasmah.mykamus.ui.designsystem.useNewUi
import com.mynasmah.mykamus.ui.screens.AboutActions
import com.mynasmah.mykamus.ui.screens.AboutScreen
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.mynasmah.mykamus.R
import com.mynasmah.mykamus.databinding.ActivityAboutBinding
import com.mynasmah.mykamus.utils.Constants
import com.mynasmah.mykamus.utils.addSystemBarPadding
import com.mynasmah.mykamus.utils.limitContentWidth
import com.mynasmah.mykamus.utils.setupEdgeToEdge

/** About MyKamus: the official logo, the version, what the app is, and who made it. */
class ActivityAbout : AppCompatActivity() {

    private lateinit var binding: ActivityAboutBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        setupEdgeToEdge(darkHeader = false)
        super.onCreate(savedInstanceState)

        // The redesign (Settings > New design): same behaviour, Compose screen.
        if (useNewUi()) {
            showComposeScreen()
            return
        }

        binding = ActivityAboutBinding.inflate(layoutInflater)
        setContentView(binding.root)
        limitContentWidth()

        binding.header.root.addSystemBarPadding(top = true)
        binding.root.addSystemBarPadding(bottom = true)
        binding.header.screenTitle.setText(R.string.about_title)
        binding.header.ivBack.setOnClickListener { finish() }

        binding.rowWeb.setOnClickListener { open(Intent(Intent.ACTION_VIEW, Uri.parse(Constants.WEB))) }
        binding.rowEmail.setOnClickListener {
            open(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + getString(R.string.about_email_address))))
        }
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
            ))
        }
    }

}
