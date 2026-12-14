package com.mynasmah.mykamus.data.recovery

/**
 * What the downloaded dictionary (`mykamus_6_1.db`, served by the website) must be, byte for byte. The recovery installs a copy only after
 * the bytes it read from the asset have this size and this SHA-256 (docs/architecture/SPRINT_4_PLAN.md, 6.1.3 step 5).
 * The values are public, not secrets. A unit test (`DictionaryIntegrityTest`) fails if they ever differ from the asset in
 * the repository, so the two cannot drift apart.
 */
object DictionaryIntegrity {

    const val EXPECTED_SHA256 = "c295e5a054dc6eb99c8b09161911984a19f661a027248101de771244c7dfa4f1"

    const val EXPECTED_BYTES = 9_887_744L
}
