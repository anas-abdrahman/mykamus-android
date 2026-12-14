package com.mynasmah.mykamus.data

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import com.mynasmah.mykamus.utils.Constants
import java.io.InputStream

/** The dictionary file of `testdata/`, packed with the TEST apk: the app itself no longer bundles it. */
fun testDictionary(): InputStream = InstrumentationRegistry.getInstrumentation().context.assets.open(Constants.DB_NAME)

/** What a download leaves behind, so that `ensureDatabase()` and a recovery have something to install. */
fun installTestPack(context: Context) {
    val pack = OfflinePack.file(context)
    pack.parentFile?.mkdirs()
    testDictionary().use { input -> pack.outputStream().use { input.copyTo(it) } }
}
