<p align="center">
  <a href="https://play.google.com/store/apps/details?id=com.mynasmah.mykamus" target="_blank">
    <img src="docs/images/banner.png" alt="MyKamus: Arabic, Malay and English dictionary that works offline">
  </a>
</p>

<p align="center">An Arabic · Malay · English dictionary for Android that works fully offline.</p>

MyKamus holds more than 80,000 words in three languages. Pick a language, type a word and the meanings in the other two languages come up at once, with suggestions as you type. The whole dictionary is inside the app, so it needs no internet and nothing to download.

## Screenshots

<p align="center">
  <img width="23%" src="docs/images/home-light.png" alt="Home">
  <img width="23%" src="docs/images/results-light.png" alt="Search results">
  <img width="23%" src="docs/images/details-light.png" alt="Word details">
  <img width="23%" src="docs/images/results-dark.png" alt="Dark theme">
</p>

## Features

- Search in **Arabic, Malay or English**, with a language switch on the search card (tap or swipe).
- **Suggestions** while typing (Lucene spell-checker), and optional matching of Arabic words typed in another form (sarf rules).
- **Voice search** and **pronunciation** of words (uses the device's speech services).
- **Favorites** and **search history**, kept per language.
- Word details with copy, share and a text size control.
- **Light and dark themes** (light by default; dark or the device's setting in Settings > Appearance), four text sizes.
- App language: English or Bahasa Melayu.
- Works offline. The Offline pack screen shows what the dictionary uses on the device.

## Tech

- Kotlin, Jetpack Compose with Material 3 (the whole UI is Compose; activities and one fragment only host the screens)
- Hilt (KSP), ViewModel + StateFlow, Kotlin coroutines, Navigation
- SQLite (the bundled dictionary) and a Lucene suggestion index
- Firebase Crashlytics and Analytics, AdMob with Google's User Messaging Platform (consent)

The architecture decisions are written down in [`docs/architecture`](docs/architecture).

## Build

Requirements: Android Studio (current stable) or JDK 17+. Gradle wrapper 9.8.1, AGP 9.5, Kotlin 2.4, `compileSdk` 37, `targetSdk` 36, `minSdk` 24. Dependency versions live in `gradle/libs.versions.toml`.

| Command | What it does |
|---|---|
| `./gradlew installDebug` | Debug build on a device or emulator. Debug builds use Google's sample ad units, never the live ones. |
| `./gradlew testDebugUnitTest` | JVM tests; they run the app's real SQL against the bundled dictionary. |
| `./gradlew connectedDebugAndroidTest` | Instrumented tests (SQLite adapters, data layer) on a device. |
| `./gradlew assembleQa` | Release's R8 and resource shrinking, but debug-signed and with test ads. Install it to check the keep rules in `app/proguard-rules.pro` before shipping. |
| `./gradlew bundleRelease` | The Android App Bundle for Google Play (see below). |

Ad consent (UMP) uses the message configured in AdMob. In a debug build,
`adb shell am start -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -n com.mynasmah.mykamus/.ui.view.intro.ActivtitySplashscreen --es consent_debug eea`
pretends to be in the EEA (`us`, `other` and `reset` also work; `no_ads` switches ads off).

### Releasing

1. Raise `versionCode` (and `versionName`) in `app/build.gradle.kts` above what is on Google Play.
2. Put the upload key in the project folder (`*.jks` and `*.keystore` are git-ignored) and add its details to `local.properties`, which is also git-ignored:
   ```
   signing.storeFile=mykamus-upload.jks
   signing.storePassword=...
   signing.keyAlias=upload
   signing.keyPassword=...
   ```
   Without these the release build still works but is **unsigned**, and Gradle prints a warning. Never commit the keystore or its passwords, and keep a backup of both outside the repository.
3. `./gradlew bundleRelease` writes `app/build/outputs/bundle/release/app-release.aab`. Upload it in Play Console.

Release builds report crashes to Crashlytics; debug and QA builds do not.

## Current version

7.0 (versionCode 70).

## Contributing

Issues, forks and pull requests are welcome.

## Google Play

<a href="https://play.google.com/store/apps/details?id=com.mynasmah.mykamus" target="_blank" rel="mykamus">
  <img src="https://lh3.googleusercontent.com/cjsqrWQKJQp9RFO7-hJ9AfpKzbUb_Y84vXfjlP0iRHBvladwAfXih984olktDhPnFqyZ0nu9A5jvFwOEQPXzv7hr3ce3QVsLN8kQ2Ao=s0" alt="Get it on Google Play">
</a>

https://play.google.com/store/apps/details?id=com.mynasmah.mykamus

## License

See [LICENSE](LICENSE).
