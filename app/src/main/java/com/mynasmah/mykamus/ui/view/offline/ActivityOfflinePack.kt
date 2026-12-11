package com.mynasmah.mykamus.ui.view.offline

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.mynasmah.mykamus.data.OfflinePackInfo
import com.mynasmah.mykamus.ui.designsystem.setComposeScreen
import com.mynasmah.mykamus.ui.designsystem.useNewUi
import com.mynasmah.mykamus.ui.screens.OfflinePackActions
import com.mynasmah.mykamus.ui.screens.OfflinePackScreen
import android.content.Intent
import android.os.Bundle
import android.text.format.Formatter
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.widget.TextViewCompat
import com.mynasmah.mykamus.R
import com.mynasmah.mykamus.data.OfflinePack
import com.mynasmah.mykamus.databinding.ActivityOfflinePackBinding
import com.mynasmah.mykamus.ui.view.activity.MainActivity
import com.mynasmah.mykamus.utils.Constants
import com.mynasmah.mykamus.utils.addSystemBarPadding
import com.mynasmah.mykamus.utils.limitContentWidth
import com.mynasmah.mykamus.utils.setupEdgeToEdge

/**
 * The offline pack: whether the dictionary is on the device and how much room it takes. The dictionary is part of the
 * app, so there is nothing to download or remove here: the screen only reports what is there (real file sizes).
 */
class ActivityOfflinePack : AppCompatActivity() {

    private lateinit var binding: ActivityOfflinePackBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        setupEdgeToEdge(darkHeader = false)
        super.onCreate(savedInstanceState)

        // The redesign (Settings > New design): same behaviour, Compose screen.
        if (useNewUi()) {
            showComposeScreen()
            return
        }

        binding = ActivityOfflinePackBinding.inflate(layoutInflater)
        setContentView(binding.root)
        limitContentWidth()

        binding.header.root.addSystemBarPadding(top = true)
        binding.root.addSystemBarPadding(bottom = true)
        binding.header.screenTitle.setText(R.string.offline_title)
        binding.header.ivBack.setOnClickListener { finish() }

        // Back to the home screen, with the cursor in the search field.
        binding.btnOpenDictionary.setOnClickListener {
            startActivity(Intent(this, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    .putExtra(Constants.EXTRA_FOCUS_SEARCH, true))
        }
    }

    override fun onResume() {
        super.onResume()
        if (useNewUi()) { packInfo = OfflinePack.read(this); return }
        show()
    }

    private fun show() {

        val info = OfflinePack.read(this)

        binding.txtPackStatus.setText(if (info.installed) R.string.offline_status_installed else R.string.offline_status_missing)

        val color = ContextCompat.getColor(this, if (info.installed) R.color.state_success else R.color.state_warning)
        binding.txtPackStatus.setTextColor(color)
        TextViewCompat.setCompoundDrawableTintList(binding.txtPackStatus, android.content.res.ColorStateList.valueOf(color))

        binding.txtSizeDictionary.text = Formatter.formatFileSize(this, info.dictionaryBytes)
        binding.txtSizeIndex.text = Formatter.formatFileSize(this, info.suggestionIndexBytes)
        binding.txtSizeTotal.text = Formatter.formatFileSize(this, info.totalBytes)
        binding.txtSizeFree.text = Formatter.formatFileSize(this, info.freeBytes)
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
