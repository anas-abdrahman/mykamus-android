package com.mynasmah.mykamus.ui.home

import android.content.Context
import androidx.compose.runtime.mutableStateMapOf
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.mynasmah.mykamus.utils.AdConsent
import kotlinx.coroutines.flow.first

/**
 * The adverts between the cards of one list of results. They are requested when the results arrive, and a slot appears in the
 * list only once its advert has really loaded, so a failed or slow request never leaves a gap. The loaded views are kept here,
 * not in the list, so scrolling a card out of sight and back does not ask for the advert again.
 */
class InlineAds(private val context: Context, private val adUnitId: String, private val widthDp: Int) {

    /** The adverts that are ready, by the result position they follow. */
    val loaded = mutableStateMapOf<Int, AdView>()

    private val all = mutableListOf<AdView>()

    suspend fun load(slots: List<Int>) {
        AdConsent.canRequestAds.first { it }
        for (slot in slots) {
            val view = AdView(context)
            view.adUnitId = adUnitId
            view.setAdSize(AdSize.getInlineAdaptiveBannerAdSize(widthDp, MAX_HEIGHT_DP))
            view.adListener = object : AdListener() {
                override fun onAdLoaded() {
                    loaded[slot] = view
                }
            }
            all += view
            view.loadAd(AdRequest.Builder().build())
        }
    }

    fun pause() = all.forEach { it.pause() }

    fun resume() = all.forEach { it.resume() }

    fun destroy() {
        loaded.clear()
        all.forEach { it.destroy() }
        all.clear()
    }

    companion object {
        /** About the height of a result card, so an advert does not tower over its neighbours. */
        private const val MAX_HEIGHT_DP = 160

        /** After which results an advert may appear: the fourth, then every tenth, three at most. */
        fun slotsFor(resultCount: Int): List<Int> = listOf(3, 13, 23).filter { it < resultCount - 1 }
    }
}
