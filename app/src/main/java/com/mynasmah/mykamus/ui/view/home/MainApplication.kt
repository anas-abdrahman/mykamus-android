package com.mynasmah.mykamus.ui.view.home

import android.app.Application
import androidx.preference.PreferenceManager
import com.google.android.gms.ads.MobileAds
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.mynasmah.mykamus.BuildConfig
import com.mynasmah.mykamus.di.component.AppComponent
import com.mynasmah.mykamus.di.component.DaggerAppComponent
import com.mynasmah.mykamus.di.module.AppModule
import com.mynasmah.mykamus.utils.Constants
import com.mynasmah.mykamus.utils.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch


class MainApplication : Application() {

    lateinit var component: AppComponent

    override fun onCreate() {
        super.onCreate()

        component = initDagger(this)

        ThemeMode.apply(PreferenceManager.getDefaultSharedPreferences(this).getString(Constants.PREF_THEME, "system"))

        // Collection is disabled in the manifest; only report crashes from release builds.
        FirebaseCrashlytics.getInstance().isCrashlyticsCollectionEnabled = !BuildConfig.DEBUG

        // The Mobile Ads SDK recommends initialising off the main thread.
        CoroutineScope(Dispatchers.IO).launch { MobileAds.initialize(this@MainApplication) }
    }

    private fun initDagger(app: MainApplication): AppComponent =
            DaggerAppComponent.builder()
                    .appModule(AppModule(app))
                    .build()
}
