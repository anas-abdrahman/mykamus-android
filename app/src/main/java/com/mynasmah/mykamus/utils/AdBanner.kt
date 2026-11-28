package com.mynasmah.mykamus.utils

import android.widget.FrameLayout
import androidx.core.view.doOnLayout
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Loads an adaptive banner into the receiver, once ads are allowed (see [AdConsent]): on a first
 * launch where consent is required this waits for the user's answer, and shows nothing if the
 * answer never allows ads.
 *
 * Replaces the old `ads:adSize="SMART_BANNER"` XML attribute, which no longer exists in
 * current Google Mobile Ads SDKs. Adaptive banners need the width up front, so the AdView is
 * created in code once the container has been laid out.
 */
fun FrameLayout.loadAdaptiveBanner(owner: LifecycleOwner, adUnitId: String) {

    owner.lifecycleScope.launch {

        AdConsent.canRequestAds.first { it }

        val adView = AdView(context)
        adView.adUnitId = adUnitId
        addView(adView)

        owner.lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onResume(owner: LifecycleOwner) = adView.resume()
            override fun onPause(owner: LifecycleOwner) = adView.pause()
            override fun onDestroy(owner: LifecycleOwner) {
                removeView(adView)
                adView.destroy()
            }
        })

        doOnLayout {
            val density = resources.displayMetrics.density
            val widthDp = (width / density).toInt()
            adView.setAdSize(AdSize.getLargeAnchoredAdaptiveBannerAdSize(context, widthDp))
            adView.loadAd(AdRequest.Builder().build())
        }
    }
}
