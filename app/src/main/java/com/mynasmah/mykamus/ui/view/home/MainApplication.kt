package com.mynasmah.mykamus.ui.view.home

import android.app.Application
import androidx.preference.PreferenceManager
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.mynasmah.mykamus.BuildConfig
import com.mynasmah.mykamus.ui.view.setting.ActivitySetting
import com.mynasmah.mykamus.utils.Constants
import com.mynasmah.mykamus.utils.ThemeMode
import dagger.hilt.android.HiltAndroidApp


@HiltAndroidApp
class MainApplication : Application() {

    override fun onCreate() {
        super.onCreate()

        ThemeMode.apply(PreferenceManager.getDefaultSharedPreferences(this).getString(Constants.PREF_THEME, ActivitySetting.DEFAULT_THEME))

        // Collection is disabled in the manifest; only release builds report crashes.
        FirebaseCrashlytics.getInstance().isCrashlyticsCollectionEnabled = BuildConfig.REPORT_CRASHES

        // The Mobile Ads SDK is initialised by AdConsent, once the user's ad consent is known.
    }
}
