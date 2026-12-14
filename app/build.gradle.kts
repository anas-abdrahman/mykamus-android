import java.util.Properties
import com.google.firebase.crashlytics.buildtools.gradle.CrashlyticsExtension

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.ksp)
    alias(libs.plugins.google.services)
    alias(libs.plugins.firebase.crashlytics)
    alias(libs.plugins.hilt)
    alias(libs.plugins.kotlin.compose)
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
        // Raise versionCode above whatever is already on Play Console before uploading.
        versionCode = 72
        versionName = "7.0"

        // One source of truth for the version text shown in the drawer, About and Settings.
        resValue("string", "app_version_detail", "Version $versionName ($versionCode)")

        // Only release builds report crashes to Crashlytics.
        buildConfigField("boolean", "REPORT_CRASHES", "false")

        // Instrumented tests (src/androidTest) run on a device or emulator: ./gradlew connectedDebugAndroidTest
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // The dictionary file the tests use. The app does not bundle it: the user downloads it from the website.
    sourceSets.getByName("androidTest").assets.srcDir("testdata")

    buildFeatures {
        viewBinding = true
        compose = true
        buildConfig = true
        resValues = true   // app_version / app_version_detail, see defaultConfig
    }

    // Release signing: the key and its passwords come from local.properties (not in git), see signing.* there.
    // Without them the release build is still produced, but unsigned (sign it in Android Studio instead).
    val localProps = Properties().apply {
        val file = rootProject.file("local.properties")
        if (file.exists()) file.inputStream().use { load(it) }
    }
    val releaseSigning = if (localProps.getProperty("signing.storePassword").isNullOrBlank()) null else
        signingConfigs.create("release") {
            storeFile = rootProject.file(localProps.getProperty("signing.storeFile", "mynasmah.jks"))
            storePassword = localProps.getProperty("signing.storePassword")
            keyAlias = localProps.getProperty("signing.keyAlias")
            keyPassword = localProps.getProperty("signing.keyPassword")
        }

    if (releaseSigning == null) {
        logger.warn("WARNING: signing.storePassword is empty in local.properties, so the release build will be UNSIGNED. Do not upload it.")
    }

    buildTypes {
        release {
            releaseSigning?.let { signingConfig = it }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            buildConfigField("boolean", "REPORT_CRASHES", "true")
        }

        // Exactly release's R8 and resource shrinking, but installable on a test device: signed with
        // the debug key, Google's test ad units (src/qa) and no crash reporting. Use it to check that
        // the keep rules in proguard-rules.pro still cover everything:  ./gradlew assembleQa
        create("qa") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
            buildConfigField("boolean", "REPORT_CRASHES", "false")
            configure<CrashlyticsExtension> { mappingFileUploadEnabled = false }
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

    // Compose (phase A of the 2026 UI: design system first, screens migrate one by one)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.lifecycle.runtime.compose)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)

    // Kotlin
    implementation(libs.kotlinx.coroutines.android)

    // DI
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    // Firebase + Ads
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.analytics)
    implementation(libs.firebase.crashlytics)
    implementation(libs.play.services.ads)
    implementation(libs.google.ump)

    // Misc
    implementation(libs.gson)
    implementation(libs.appintro)

    // Lucene (SpellChecker) - Android port, vendored
    implementation(files("libs/lucene-core-5.3.0-mobile-2.jar"))
    implementation(files("libs/lucene-suggest-5.3.0-mobile-2.jar"))

    // Unit tests run on the JVM. sqlite-jdbc lets them run the app's real SQL against the bundled dictionary DB.
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.sqlite.jdbc)

    // Instrumented tests: the Android-only code (SQLite adapters) that JVM tests cannot reach.
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.espresso.core)   // UI tests (src/androidTest/.../ui)
}
