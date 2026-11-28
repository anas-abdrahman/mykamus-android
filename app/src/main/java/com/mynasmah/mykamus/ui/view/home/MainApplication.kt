package com.mynasmah.mykamus.ui.view.home

import android.app.Application
import androidx.preference.PreferenceManager
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.mynasmah.mykamus.BuildConfig
import com.mynasmah.mykamus.di.component.AppComponent
import com.mynasmah.mykamus.di.component.DaggerAppComponent
import com.mynasmah.mykamus.di.module.AppModule
import com.mynasmah.mykamus.utils.Constants
import com.mynasmah.mykamus.utils.ThemeMode


class MainApplication : Application() {

    lateinit var component: AppComponent

    override fun onCreate() {
        super.onCreate()

        component = initDagger(this)

        ThemeMode.apply(PreferenceManager.getDefaultSharedPreferences(this).getString(Constants.PREF_THEME, "system"))

        // Collection is disabled in the manifest; only release builds report crashes.
        FirebaseCrashlytics.getInstance().isCrashlyticsCollectionEnabled = BuildConfig.REPORT_CRASHES

        // The Mobile Ads SDK is initialised by AdConsent, once the user's ad consent is known.
    }

    private fun initDagger(app: MainApplication): AppComponent =
            DaggerAppComponent.builder()
                    .appModule(AppModule(app))
                    .build()
}
