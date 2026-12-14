package com.mynasmah.mykamus.ui.view.offline

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mynasmah.mykamus.data.OfflinePackManager
import com.mynasmah.mykamus.ui.designsystem.setComposeScreen
import com.mynasmah.mykamus.ui.screens.OfflinePackActions
import com.mynasmah.mykamus.ui.screens.OfflinePackScreen
import com.mynasmah.mykamus.ui.view.activity.MainActivity
import com.mynasmah.mykamus.utils.Constants
import com.mynasmah.mykamus.utils.setupEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/** The offline dictionary: download it, bring it up to date with the website's corrections, or remove it. */
@AndroidEntryPoint
class ActivityOfflinePack : AppCompatActivity() {

    @Inject lateinit var offline: OfflinePackManager

    override fun onCreate(savedInstanceState: Bundle?) {
        setupEdgeToEdge(darkHeader = false)
        super.onCreate(savedInstanceState)

        setComposeScreen {
            val state by offline.state.collectAsStateWithLifecycle()

            OfflinePackScreen(state, OfflinePackActions(
                    onBack = { finish() },
                    onOpenDictionary = {
                        startActivity(Intent(this, MainActivity::class.java)
                                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                                .putExtra(Constants.EXTRA_FOCUS_SEARCH, true))
                    },
                    onDownload = offline::download,
                    onCheck = offline::check,
                    onUpdate = offline::update,
                    onRemove = offline::remove,
            ))
        }

        // Once per visit, so that the screen can say whether there is something to update.
        if (savedInstanceState == null) offline.check()
    }
}
