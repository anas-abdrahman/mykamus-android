
<p>
  <a href="https://play.google.com/store/apps/details?id=com.mynasmah.mykamus" target="_blank" rel="mykamus">
    <img width="100" src="https://play-lh.googleusercontent.com/c7pvl5QZhrCN1pyom0KC4aYVL_4ue3AkqbeYIvjnQCmhk8y0EqgdnNyVLebquQj5VA" alt="mykamus logo">
  </a>
</p>

## MyKamus Android Dictionary App
I have made this app in android studio. It contains almost 80000+ words of english, arabic and malay. Initially it takes 8 seconds appoximately in loading then after loading it searches the word instantly having Time Complexity O(1). I am determined to work on it more to reduce the loading time. 

Features: Save favourite words. Works online as well as offline. 

Please feel free to create issues, or fork and pull request - this project should receive much more love than I can give it.

### Using:
- Kotlin
- Java (vendored `FloatingSearchView`)
- Material 3 with light and dark themes (follows the system, or choose in Settings)
- Hilt (KSP), ViewModel + StateFlow, Kotlin coroutines
- Firebase (Crashlytics, Analytics), AdMob with Google's User Messaging Platform (consent)
- SQLite, Lucene spell-checker

### Build
- Android Studio (current stable) or JDK 17+; Gradle wrapper 9.8.1, AGP 9.5
- `compileSdk` 37, `targetSdk` 36, `minSdk` 24
- `./gradlew assembleDebug` — debug builds use Google's sample ad units, never the live ones.
- `./gradlew testDebugUnitTest` — JVM tests that run the app's SQL against the bundled dictionary DB.
- `./gradlew assembleQa` — release's R8 and resource shrinking, but debug-signed with test ads: install it to check the keep rules in `app/proguard-rules.pro` before shipping.
- Ad consent (UMP) uses the message configured in AdMob. In a debug build, `adb shell am start -n com.mynasmah.mykamus/.ui.view.intro.ActivtitySplashscreen --es consent_debug eea` pretends to be in the EEA (`us`, `other`, `reset` also work; `no_ads` switches ads off, which the UI tests use).
- Dependency versions live in `gradle/libs.versions.toml`.

### Last release:
- 30/04/2018 : v5.9
- versionCode 59
- versionName "5.9"

## Screenshot
<p align="center">
  <img height="400" src="https://image.winudf.com/v2/image1/Y29tLm15bmFzbWFoLm15a2FtdXNfc2NyZWVuXzBfMTU1MTU2Nzc4MF8wMDY/screen-0.jpg?fakeurl=1&type=.jpg">
  <img height="400" src="https://image.winudf.com/v2/image1/Y29tLm15bmFzbWFoLm15a2FtdXNfc2NyZWVuXzFfMTU1MTU2Nzc4Ml8wNzI/screen-1.jpg?fakeurl=1&type=.jpg">
  <img height="400" src="https://image.winudf.com/v2/image1/Y29tLm15bmFzbWFoLm15a2FtdXNfc2NyZWVuXzJfMTU1MTU2Nzc4Ml8wMTQ/screen-2.jpg?fakeurl=1&type=.jpg">
</p>

## Link on Google Play
<p>
  <a href="https://play.google.com/store/apps/details?id=com.mynasmah.mykamus" target="_blank" rel="mykamus">
    <img src="https://lh3.googleusercontent.com/cjsqrWQKJQp9RFO7-hJ9AfpKzbUb_Y84vXfjlP0iRHBvladwAfXih984olktDhPnFqyZ0nu9A5jvFwOEQPXzv7hr3ce3QVsLN8kQ2Ao=s0">
  </a>
</p>
https://play.google.com/store/apps/details?id=com.mynasmah.mykamus

