package com.mynasmah.mykamus.ui.view.activity

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import android.view.View

import com.google.android.material.snackbar.Snackbar
import com.mynasmah.mykamus.R
import com.mynasmah.mykamus.data.model.Kamus
import com.mynasmah.mykamus.databinding.ActivityDetailsBinding
import com.mynasmah.mykamus.utils.Constants
import com.mynasmah.mykamus.data.model.save.SaveBookmark
import com.mynasmah.mykamus.utils.addSystemBarPadding
import com.mynasmah.mykamus.utils.limitContentWidth
import com.mynasmah.mykamus.utils.loadAdaptiveBanner
import com.mynasmah.mykamus.utils.setupEdgeToEdge



class ActivityDetails : AppCompatActivity(), View.OnClickListener {

    internal var id: Int = 0
    lateinit var bahasa: String
    lateinit var arab_1: String
    lateinit var arab_2: String
    lateinit var melayu: String
    lateinit var english: String

    lateinit var saveBookmark: SaveBookmark

    private lateinit var binding: ActivityDetailsBinding

    override fun onCreate(savedInstanceState: Bundle?) {

        setupEdgeToEdge()
        super.onCreate(savedInstanceState)

        id      = intent.getIntExtra(Constants.EXTRA_ERTI_0, 0)
        bahasa  = intent.getStringExtra(Constants.EXTRA_BAHASA).orEmpty()
        arab_1  = intent.getStringExtra(Constants.EXTRA_ERTI_1).orEmpty()
        arab_2  = intent.getStringExtra(Constants.EXTRA_ERTI_2).orEmpty()
        melayu  = intent.getStringExtra(Constants.EXTRA_ERTI_3).orEmpty()
        english = intent.getStringExtra(Constants.EXTRA_ERTI_4).orEmpty()

        binding = ActivityDetailsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        limitContentWidth()

        binding.header.addSystemBarPadding(top = true)
        binding.adContainerDetails.addSystemBarPadding(bottom = true)
        binding.adContainerDetails.loadAdaptiveBanner(this, getString(R.string.app_ads_details))


        val kamus = Kamus()

        kamus.id = id
        kamus.arab_1 = arab_1
        kamus.arab_2 = arab_2
        kamus.melayu = melayu
        kamus.english = english

        saveBookmark = SaveBookmark()

        binding.erti1.text = arab_1

        if (arab_2 == Constants.EXTRA_EMPTY) {

            binding.erti2.visibility = View.GONE
            binding.erti2.text = Constants.EXTRA_EMPTY

        } else {

            binding.erti2.text = arab_2
        }

        binding.erti3.text = melayu

        if (english == Constants.EXTRA_EMPTY) {

            binding.label2.visibility = View.GONE
            binding.erti4.visibility = View.GONE
            binding.erti4.text = Constants.EXTRA_EMPTY

        } else {

            binding.erti4.text = english
        }

        binding.erti1.setOnClickListener(this)
        binding.erti2.setOnClickListener(this)
        binding.erti3.setOnClickListener(this)
        binding.erti4.setOnClickListener(this)

        binding.ivBack.setOnClickListener { finish() }

        binding.btnFav.isChecked = checkFavoriteItem(kamus)

        binding.btnFav.setOnClickListener { view ->



            if (!checkFavoriteItem(kamus)) {

                saveBookmark.addBookmark(applicationContext, kamus)
                Snackbar.make(view, "Add to Bookmark!", Snackbar.LENGTH_SHORT).show()

            } else {

                saveBookmark.removeBookmarks(applicationContext, kamus)
                Snackbar.make(view, "Remove from Bookmark!", Snackbar.LENGTH_SHORT).show()

            }

        }

        binding.btnShare.setOnClickListener {

            Constants.shareText(this, bahasa, arab_1, arab_2, melayu, english)
        }

        binding.ivFontUp.setOnClickListener {

            if(fontSize < 22f) fontSize++

            binding.erti1.textSize = fontSize + 4
            binding.erti2.textSize = fontSize
            binding.erti3.textSize = fontSize
            binding.erti4.textSize = fontSize

        }

        binding.ivFontDown.setOnClickListener {

            if(fontSize > 10f) fontSize--

            binding.erti1.textSize = fontSize + 4
            binding.erti2.textSize = fontSize
            binding.erti3.textSize = fontSize
            binding.erti4.textSize = fontSize

        }

    }

    var fontSize = 14f

    override fun onClick(view: View) {

        val id = view.id
        var clipboardText: CharSequence? = null

        when (id) {

            R.id.erti_1 -> clipboardText = binding.erti1.text.toString()
            R.id.erti_2 -> clipboardText = binding.erti2.text.toString()
            R.id.erti_3 -> clipboardText = binding.erti3.text.toString()
            R.id.erti_4 -> clipboardText = binding.erti4.text.toString()
        }

        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText("mykamus", clipboardText)

        clipboard.setPrimaryClip(clip)
        com.google.android.material.snackbar.Snackbar.make(view, "Copied to Clipboard!", Snackbar.LENGTH_SHORT).show()
    }

    private fun checkFavoriteItem(checkProduct: Kamus): Boolean {
        var check = false
        val favorites = saveBookmark.getBookmarks(applicationContext)
        if (favorites != null) {
            for (product in favorites) {
                if (product == checkProduct) {
                    check = true
                    break
                }
            }
        }
        return check
    }

}
