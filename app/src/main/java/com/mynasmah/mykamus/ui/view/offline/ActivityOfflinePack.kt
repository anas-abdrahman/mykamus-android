package com.mynasmah.mykamus.ui.view.offline

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.mynasmah.mykamus.data.OfflinePackInfo
import com.mynasmah.mykamus.ui.designsystem.setComposeScreen
import com.mynasmah.mykamus.ui.screens.OfflinePackActions
import com.mynasmah.mykamus.ui.screens.OfflinePackScreen
import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.mynasmah.mykamus.data.OfflinePack
import com.mynasmah.mykamus.ui.view.activity.MainActivity
import com.mynasmah.mykamus.utils.Constants
import com.mynasmah.mykamus.utils.setupEdgeToEdge

/**
 * The offline pack: whether the dictionary is on the device and how much room it takes. The dictionary is part of the
 * app, so there is nothing to download or remove here: the screen only reports what is there (real file sizes).
 */
class ActivityOfflinePack : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        setupEdgeToEdge(darkHeader = false)
        super.onCreate(savedInstanceState)

        showComposeScreen()
    }

    override fun onResume() {
        super.onResume()
        packInfo = OfflinePack.read(this)
    }

    /** Read again each time the screen is shown (the sizes are real file sizes). */
    private var packInfo by mutableStateOf<OfflinePackInfo?>(null)

    private fun showComposeScreen() {
        packInfo = OfflinePack.read(this)
        setComposeScreen {
            packInfo?.let { info ->
                OfflinePackScreen(info, OfflinePackActions(
                        onBack = { finish() },
                        onOpenDictionary = {
                            startActivity(Intent(this, MainActivity::class.java)
                                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                                    .putExtra(Constants.EXTRA_FOCUS_SEARCH, true))
                        },
                ))
            }
        }
    }

}
