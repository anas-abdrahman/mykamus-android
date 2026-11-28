# R8 / ProGuard rules for release builds. Verify any change with:  ./gradlew assembleQa
# (the qa build type uses the same R8 settings as release), then run the app on a device.

# --- Lucene spell-checker (vendored Android port) -------------------------------------------------
# Lucene finds its codecs, analyzers and attribute implementations by name at runtime (META-INF/services
# and Class.forName), which R8 cannot see. Renaming or removing any of it breaks index building.
-keep class org.apache.lucene.** { *; }
-keep class org.lukhnos.portmobile.** { *; }

# lucene-suggest also contains suggesters (analyzing, free-text, value-source) that reference Lucene
# modules this app does not bundle (analyzers-common, queries). The app only uses SpellChecker, so these
# are never loaded. Regenerate from app/build/outputs/mapping/<variant>/missing_rules.txt if the jars change.
-dontwarn org.apache.lucene.analysis.core.StopAnalyzer
-dontwarn org.apache.lucene.analysis.ngram.EdgeNGramTokenFilter
-dontwarn org.apache.lucene.analysis.ngram.Lucene43EdgeNGramTokenFilter
-dontwarn org.apache.lucene.analysis.shingle.ShingleFilter
-dontwarn org.apache.lucene.analysis.util.CharArraySet
-dontwarn org.apache.lucene.analysis.util.ResourceLoader
-dontwarn org.apache.lucene.analysis.util.ResourceLoaderAware
-dontwarn org.apache.lucene.analysis.util.TokenFilterFactory
-dontwarn org.apache.lucene.index.SortingMergePolicy
-dontwarn org.apache.lucene.queries.function.FunctionValues
-dontwarn org.apache.lucene.queries.function.ValueSource
-dontwarn org.apache.lucene.search.EarlyTerminatingSortingCollector

# --- Room (used by WorkManager, which the Google Mobile Ads / Firebase SDKs pull in) --------------
# Room creates its generated *_Impl database classes by reflection, through their no-arg constructor.
# The room-runtime keep rule ("-keep class * extends RoomDatabase") was written for R8 compatibility
# mode, which kept default constructors implicitly; R8 full mode (the default) removes them, and the
# app then crashes at startup ("Failed to create an instance of androidx.work.impl.WorkDatabase").
-keep class * extends androidx.room.RoomDatabase { <init>(); }

# --- Saved data ---------------------------------------------------------------------------------
# Bookmarks and search history are stored as JSON by Gson, keyed by the models' field names.
# @Keep already covers Kamus and History; this also protects any model added to the package.
-keepclassmembers class com.mynasmah.mykamus.data.model.** { <fields>; }
