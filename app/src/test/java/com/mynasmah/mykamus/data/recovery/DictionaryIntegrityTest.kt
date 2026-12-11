package com.mynasmah.mykamus.data.recovery

import com.mynasmah.mykamus.utils.Constants
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest

/**
 * C1-T18, the drift guard of docs/architecture/SPRINT_4_PLAN.md (6.1.3 step 5): the SHA-256 and the size the recovery
 * demands of the bundled dictionary are those of the asset in the repository. If the asset ever changes, this fails
 * until the constants are changed on purpose. The asset is only read.
 */
class DictionaryIntegrityTest {

    @Test
    fun theConstantsAreTheSha256AndTheSizeOfTheAssetInTheRepository() {
        val file = File("src/main/assets/${Constants.DB_NAME}")
        assertTrue("Dictionary asset not found at ${file.absolutePath}", file.isFile)

        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
        }

        assertEquals(DictionaryIntegrity.EXPECTED_SHA256, digest.digest().joinToString("") { "%02x".format(it) })
        assertEquals(DictionaryIntegrity.EXPECTED_BYTES, file.length())
    }
}
