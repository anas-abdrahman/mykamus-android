plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.ksp)
    alias(libs.plugins.google.services)
    alias(libs.plugins.firebase.crashlytics)
}

android {
    namespace = "com.mynasmah.mykamus"
    // compileSdk can run ahead of targetSdk: androidx.core 1.19 needs 37, Play's target requirement is 36.
    compileSdk = 37

    defaultConfig {
        applicationId = "com.mynasmah.mykamus"
        // Mobile Ads SDK 25 requires 24 (Android 7.0).
        minSdk = 24
        targetSdk = 36
        versionCode = 60
        versionName = "6.0"
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true
    }

    buildTypes {
        release {
            // TODO: enable R8 once the Lucene spell-checker path has been verified with keep rules.
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        // The vendored FloatingSearchView uses AppCompat internals on purpose.
        disable += "RestrictedApi"
    }
}

dependencies {
    // AndroidX
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.recyclerview)
    implementation(libs.androidx.drawerlayout)
    implementation(libs.androidx.cardview)
    implementation(libs.androidx.viewpager2)
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.preference.ktx)
    implementation(libs.androidx.navigation.fragment.ktx)
    implementation(libs.google.material)
    implementation(libs.androidx.core.splashscreen)

    // Kotlin
    implementation(libs.kotlinx.coroutines.android)

    // DI
    implementation(libs.dagger)
    ksp(libs.dagger.compiler)

    // Firebase + Ads
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.analytics)
    implementation(libs.firebase.crashlytics)
    implementation(libs.play.services.ads)

    // Misc
    implementation(libs.gson)
    // com.daasuu:EasingInterpolator (a transitive dep) is no longer hosted anywhere; see com/daasuu/ei.
    implementation(libs.shinebutton) { exclude(group = "com.daasuu") }
    implementation(libs.appintro)

    // Lucene (SpellChecker) - Android port, vendored
    implementation(files("libs/lucene-core-5.3.0-mobile-2.jar"))
    implementation(files("libs/lucene-suggest-5.3.0-mobile-2.jar"))

    // Unit tests run on the JVM. sqlite-jdbc lets them run the app's real SQL against the bundled dictionary DB.
    testImplementation(libs.junit)
    testImplementation(libs.sqlite.jdbc)
}
