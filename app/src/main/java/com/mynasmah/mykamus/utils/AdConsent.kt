package com.mynasmah.mykamus.utils

import android.app.Activity
import android.content.Context
import android.util.Log
import com.google.android.gms.ads.MobileAds
import com.google.android.ump.ConsentDebugSettings
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import com.mynasmah.mykamus.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Ad consent through Google's User Messaging Platform (UMP). Users in the EEA, the UK and some US
 * states must be asked before ads are requested, and must be able to change their answer later.
 *
 * Call [gather] once from the first screen. Nothing may request ads until [canRequestAds] is true;
 * [loadAdaptiveBanner] already waits for it. The Mobile Ads SDK is initialised here, not at app
 * start, for the same reason.
 *
 * The message itself is not part of this app: it is created in AdMob (Privacy & messaging). Without
 * a published message the form cannot be shown, and users who need to be asked get no ads.
 */
object AdConsent {

    private const val TAG = "AdConsent"

    private val canRequest = MutableStateFlow(false)

    /** True once ads may be requested: consent was given, or none is required where the user is. */
    val canRequestAds: StateFlow<Boolean> = canRequest

    private val started = AtomicBoolean(false)
    private val adsInitialised = AtomicBoolean(false)

    /**
     * Debug builds only: `adb shell am start -n <activity> --es consent_debug eea` pretends the
     * device is in the EEA ("us" = a US state with privacy law, "other", or "reset" to forget the
     * stored answer). `no_ads` never allows ads at all: the UI tests use it, because an ad's WebView can
     * block the main thread for seconds on an emulator.
     */
    const val EXTRA_DEBUG = "consent_debug"

    /** The [EXTRA_DEBUG] value that switches ads off, in debug builds only. */
    const val NO_ADS = "no_ads"

    fun gather(activity: Activity, debug: String? = null) {

        if (BuildConfig.DEBUG && debug == NO_ADS) return

        val consentInformation = UserMessagingPlatform.getConsentInformation(activity)

        if (BuildConfig.DEBUG && debug == "reset") consentInformation.reset()

        // An answer from an earlier session may already allow ads: do not make the user wait for the network.
        publish(activity.applicationContext, consentInformation)

        if (!started.compareAndSet(false, true)) return

        val params = ConsentRequestParameters.Builder().apply {
            if (BuildConfig.DEBUG) debugGeography(debug)?.let { geography ->
                setConsentDebugSettings(
                        ConsentDebugSettings.Builder(activity).setDebugGeography(geography).build()
                )
            }
        }.build()

        consentInformation.requestConsentInfoUpdate(
                activity,
                params,
                {
                    // Shows the form only when one is required and available.
                    UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { formError ->
                        formError?.let { Log.w(TAG, "Consent form: ${it.errorCode} ${it.message}") }
                        publish(activity.applicationContext, consentInformation)
                    }
                },
                { error ->
                    Log.w(TAG, "Consent info update failed: ${error.errorCode} ${error.message}")
                    publish(activity.applicationContext, consentInformation)
                }
        )
    }

    /** Whether the user must be offered a way to review their ad choices (shown in Settings). */
    fun privacyOptionsRequired(context: Context): Boolean =
            UserMessagingPlatform.getConsentInformation(context).privacyOptionsRequirementStatus ==
                    ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

    fun showPrivacyOptions(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { formError ->
            formError?.let { Log.w(TAG, "Privacy options: ${it.errorCode} ${it.message}") }
            publish(activity.applicationContext, UserMessagingPlatform.getConsentInformation(activity))
        }
    }

    private fun publish(context: Context, consentInformation: ConsentInformation) {

        if (!consentInformation.canRequestAds()) return

        // The SDK recommends initialising off the main thread.
        if (adsInitialised.compareAndSet(false, true)) {
            CoroutineScope(Dispatchers.IO).launch { MobileAds.initialize(context) }
        }

        canRequest.value = true
    }

    private fun debugGeography(value: String?): Int? = when (value) {
        "eea" -> ConsentDebugSettings.DebugGeography.DEBUG_GEOGRAPHY_EEA
        "us" -> ConsentDebugSettings.DebugGeography.DEBUG_GEOGRAPHY_REGULATED_US_STATE
        "other" -> ConsentDebugSettings.DebugGeography.DEBUG_GEOGRAPHY_OTHER
        else -> null
    }
}
