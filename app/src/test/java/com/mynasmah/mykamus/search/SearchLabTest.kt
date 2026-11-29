package com.mynasmah.mykamus.search

import com.mynasmah.mykamus.core.text.ArabicNormalizer
import com.mynasmah.mykamus.core.text.ArabicNormalizer.Level.MINIMAL
import com.mynasmah.mykamus.data.KamusSql
import com.mynasmah.mykamus.utils.Constants
import org.junit.AfterClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.BeforeClass
import org.junit.Test
import org.sqlite.SQLiteConfig
import java.io.File
import java.sql.Connection
import java.sql.DriverManager

/**
 * The search lab: compares the CURRENT Arabic search (the app's real SQL, run on the real dictionary)
 * with [NormalizedSearchPrototype], using queries derived from the dictionary itself.
 *
 * A small fixed sample runs with every build. Set the environment variable `MYKAMUS_SEARCH_LAB=1` for the
 * large run that produced the numbers in docs/architecture/SEARCH_BASELINE.md; the statistics are
 * printed as lines starting with `SPRINT1-SEARCH-STAT`.
 */
class SearchLabTest {

    companion object {

        private lateinit var db: Connection
        private lateinit var entries: List<DictionaryEntry>
        private lateinit var prototype: NormalizedSearchPrototype

        @BeforeClass
        @JvmStatic
        fun load() {
            val file = File("src/main/assets/${Constants.DB_NAME}")
            assertTrue("Dictionary DB not found at ${file.absolutePath}", file.isFile)

            db = DriverManager.getConnection("jdbc:sqlite:${file.path}", SQLiteConfig().apply { setReadOnly(true) }.toProperties())

            entries = db.createStatement().use { statement ->
                statement.executeQuery("SELECT id, arab_cari, arab_ori FROM kamus ORDER BY id").use { results ->
                    val out = ArrayList<DictionaryEntry>(80_000)
                    while (results.next()) out.add(DictionaryEntry(results.getInt(1), results.getString(2) ?: "", results.getString(3) ?: ""))
                    out
                }
            }

            prototype = NormalizedSearchPrototype.of(entries)
        }

        @AfterClass
        @JvmStatic
        fun close() = db.close()

        private const val ALEF_VARIANTS = "أإآ"
    }

    // ------------------------------------------------------------------------------ engines

    /** The ids the app's current Arabic search returns for [word] (its real SQL, saraf rules on, first page). */
    private fun currentEngine(word: String): List<Int> {
        val sql = KamusSql.search(word, Constants.AR, sarafEnabled = true) ?: return emptyList()
        return db.createStatement().use { statement ->
            statement.executeQuery(sql).use { results ->
                val ids = ArrayList<Int>()
                while (results.next()) ids.add(results.getInt(1))
                ids
            }
        }
    }

    private fun newEngine(word: String): List<Int> = prototype.search(word)

    /**
     * The current search, tried on three texts in order and stopping at the first that finds anything:
     * as typed, with harakat/tatweel removed (MINIMAL), and with spelling variants folded (SEARCH). Because
     * a later text is only used when every earlier one found nothing, it can never lose a result.
     */
    private fun threeStepFallback(word: String): List<Int> {
        val texts = listOf(word, ArabicNormalizer.normalize(word, MINIMAL), ArabicNormalizer.normalize(word, ArabicNormalizer.Level.SEARCH)).distinct()
        for (text in texts) {
            if (text.isEmpty()) continue
            val ids = currentEngine(text)
            if (ids.isNotEmpty()) return ids
        }
        return emptyList()
    }

    // -------------------------------------------------------------------------------- queries

    private class Probe(val type: String, val query: String, val targetId: Int)

    private fun isArabicLetters(token: String) = token.length >= 3 && token.all { it in 'ء'..'ي' }

    /**
     * Deterministic probes from the dictionary: for entries spread evenly over the file, the first
     * vocalized headword token (at least 3 letters) typed in different ways. The target is the entry
     * the token came from.
     */
    private fun probes(perType: Int): List<Probe> {

        val result = ArrayList<Probe>()
        val counts = HashMap<String, Int>()
        val step = maxOf(1, entries.size / (perType * 3))

        fun add(type: String, query: String, base: String, id: Int) {
            if (query == base && type != "plain") return                 // the variant must differ from the plain spelling
            if (counts.getOrDefault(type, 0) >= perType) return
            counts[type] = counts.getOrDefault(type, 0) + 1
            result.add(Probe(type, query, id))
        }

        // One bounded pass over the dictionary (with wrap-around). A fixed number of attempts guarantees the
        // loop ends even when no probe can be derived (for example if the normalizer is broken).
        var index = step / 2
        var attempts = 0

        while (attempts++ < entries.size) {

            val entry = entries[index]
            index = (index + step) % entries.size

            val vocalized = entry.ori.split(' ').firstOrNull { isArabicLetters(ArabicNormalizer.normalize(it, MINIMAL)) } ?: continue
            val plain = ArabicNormalizer.normalize(vocalized, MINIMAL)

            // the target has to be reachable by substring from its own search column
            if (!ArabicNormalizer.normalize(entry.cari, MINIMAL).contains(plain)) continue

            add("plain", plain, plain, entry.id)
            add("vocalized", vocalized, plain, entry.id)
            add("no-hamza", plain.map { if (it in ALEF_VARIANTS) 'ا' else it }.joinToString(""), plain, entry.id)
            add("ha-for-ta-marbuta", plain.replace('ة', 'ه'), plain, entry.id)
            add("ya-for-alef-maqsura", plain.replace('ى', 'ي'), plain, entry.id)
            add("first-letter-hamza", if (plain.startsWith("ا")) "أ" + plain.substring(1) else plain, plain, entry.id)
            add("ta-marbuta-for-ha", if (plain.endsWith("ه")) plain.dropLast(1) + "ة" else plain, plain, entry.id)

            if (counts.size == 7 && counts.values.all { it >= perType }) break
        }

        return result
    }

    /**
     * Probes typed with the affixes the CURRENT search has rules for: the definite article `ال`, the plural
     * and dual endings `ون`, `ين`, `ات`, and the first-letter swap `ت` to `ي` (3rd feminine to 3rd masculine
     * of a verb). They are built synthetically on top of dictionary headwords, so they exercise the rules
     * rather than natural usage. The target is the entry the headword came from.
     */
    private fun affixProbes(perType: Int): List<Probe> {

        val result = ArrayList<Probe>()
        val counts = HashMap<String, Int>()
        val step = maxOf(1, entries.size / (perType * 3))

        fun add(type: String, query: String, id: Int) {
            if (counts.getOrDefault(type, 0) >= perType) return
            counts[type] = counts.getOrDefault(type, 0) + 1
            result.add(Probe(type, query, id))
        }

        var index = step / 2
        var attempts = 0

        while (attempts++ < entries.size) {

            val entry = entries[index]
            index = (index + step) % entries.size

            val plain = entry.ori.split(' ').map { ArabicNormalizer.normalize(it, MINIMAL) }.firstOrNull { isArabicLetters(it) } ?: continue
            if (!ArabicNormalizer.normalize(entry.cari, MINIMAL).contains(plain)) continue

            if (!plain.startsWith("ال")) add("with-al", "ال" + plain, entry.id)
            if (plain.length in 3..8) {
                add("plural-un", plain + "ون", entry.id)
                add("plural-in", plain + "ين", entry.id)
                add("plural-at", (if (plain.endsWith("ة")) plain.dropLast(1) else plain) + "ات", entry.id)
            }
            if (plain.length >= 4 && plain.startsWith("ت")) add("person-swap", "ي" + plain.substring(1), entry.id)

            if (counts.size == 5 && counts.values.all { it >= perType }) break
        }

        return result
    }

    private class Stat(
            var n: Int = 0,
            var oldHit: Int = 0,
            var newHit: Int = 0,
            var oldAny: Int = 0,
            var newAny: Int = 0,
            /** The current search fed with the query after MINIMAL normalization only (the cheap quick win). */
            var quickHit: Int = 0,
            var quickAny: Int = 0,
            /** The current search with the fallback: as typed, then MINIMAL, then SEARCH-folded text. */
            var fallbackHit: Int = 0,
            var fallbackAny: Int = 0,
            /** Matched by the prototype at all, whatever its rank. */
            var newReachable: Int = 0,
            /** Found by the current search but ranked outside the prototype's first page (a ranking difference). */
            var rankLoss: Int = 0,
            /** Found by the current search but not matched by the prototype at all (a recall loss). */
            var recallLoss: Int = 0
    )

    private fun measure(probes: List<Probe>): Map<String, Stat> {

        val stats = linkedMapOf<String, Stat>()

        for (probe in probes) {

            val old = currentEngine(probe.query)
            val new = newEngine(probe.query)
            val quick = currentEngine(ArabicNormalizer.normalize(probe.query, MINIMAL))
            val fallback = threeStepFallback(probe.query)
            val reachable = prototype.search(probe.query, limit = Int.MAX_VALUE).contains(probe.targetId)
            val stat = stats.getOrPut(probe.type) { Stat() }

            stat.n++
            if (probe.targetId in old) stat.oldHit++
            if (probe.targetId in new) stat.newHit++
            if (old.isNotEmpty()) stat.oldAny++
            if (new.isNotEmpty()) stat.newAny++
            if (probe.targetId in quick) stat.quickHit++
            if (quick.isNotEmpty()) stat.quickAny++
            if (probe.targetId in fallback) stat.fallbackHit++
            if (fallback.isNotEmpty()) stat.fallbackAny++
            if (reachable) stat.newReachable++
            if (probe.targetId in old && probe.targetId !in new) {
                if (reachable) stat.rankLoss++ else stat.recallLoss++
            }
        }

        return stats
    }

    private fun print(label: String, stats: Map<String, Stat>) {
        for ((type, s) in stats) {
            println(
                    "SPRINT1-SEARCH-STAT $label type=$type n=${s.n} " +
                            "current_hit=${s.oldHit} quick_hit=${s.quickHit} fallback_hit=${s.fallbackHit} prototype_hit=${s.newHit} " +
                            "current_nonempty=${s.oldAny} quick_nonempty=${s.quickAny} fallback_nonempty=${s.fallbackAny} prototype_nonempty=${s.newAny} " +
                            "prototype_reachable=${s.newReachable} rank_loss=${s.rankLoss} recall_loss=${s.recallLoss}"
            )
        }
    }

    // ------------------------------------------------------------------- always-on: golden checks

    @Test
    fun theCurrentSearchFindsNothingForVocalizedInputButThePrototypeDoes() {
        // Entry 2 is "اَرْسَلَ" (arab_ori). This documents a known limitation of the current search.
        assertTrue(currentEngine("اَرْسَلَ").isEmpty())
        assertTrue(2 in newEngine("اَرْسَلَ"))
    }

    @Test
    fun theCurrentSearchIsSpellingSensitiveWhereThePrototypeIsNot() {
        // Plain alef finds the entries the dictionary spells with hamza, and the other way round.
        assertEquals(newEngine("ارسل").toSet().containsAll(newEngine("أرسل").take(5)), true)
        assertTrue(newEngine("مدرسه").isNotEmpty() && newEngine("مدرسه").toSet() == newEngine("مدرسة").toSet())
    }

    @Test
    fun theLabDerivesProbesForEveryVariantType() {
        val types = probes(10).groupBy { it.type }.mapValues { it.value.size }

        assertEquals(setOf("plain", "vocalized", "no-hamza", "ha-for-ta-marbuta", "ya-for-alef-maqsura", "first-letter-hamza", "ta-marbuta-for-ha"), types.keys)
        assertTrue(types.toString(), types.values.all { it == 10 })
    }

    @Test
    fun onAFixedSampleThePrototypeNeverLosesTheRecallOfTheCurrentSearch() {
        val stats = measure(probes(perType = 20))
        print("sample20", stats)

        // Ranking differences (an entry on page 2 instead of page 1) are expected until the ranking is
        // tuned; an entry the prototype does not match at all would be a real loss.
        val detail = stats.map { "${it.key}:${it.value.recallLoss}" }
        assertEquals("entries found today but not matched at all by the prototype: $detail", 0, stats.values.sumOf { it.recallLoss })
    }

    @Test
    fun theLabDerivesAffixProbesForEveryRule() {
        val types = affixProbes(10).groupBy { it.type }.mapValues { it.value.size }

        assertEquals(setOf("with-al", "plural-un", "plural-in", "plural-at", "person-swap"), types.keys)
        assertTrue(types.toString(), types.values.all { it == 10 })
    }

    @Test
    fun theProbeSampleIsDeterministic() {
        val first = probes(15).map { "${it.type}|${it.query}|${it.targetId}" }
        val second = probes(15).map { "${it.type}|${it.query}|${it.targetId}" }

        assertEquals(first, second)
        assertFalse(first.isEmpty())
    }

    // ---------------------------------------------------------------- opt-in: the large run

    @Test
    fun largeRunForTheSearchBaselineReport() {
        assumeTrue("set MYKAMUS_SEARCH_LAB=1 to run", System.getenv("MYKAMUS_SEARCH_LAB") == "1")

        val perType = System.getenv("MYKAMUS_SEARCH_LAB_N")?.toIntOrNull() ?: 300

        val started = System.nanoTime()
        val stats = measure(probes(perType))
        print("large$perType", stats)

        // Inflected forms: the rules of the current search (definite article, plural endings, person swap).
        val affix = measure(affixProbes(perType))
        print("affix$perType", affix)

        // Latency of the two engines on this desktop SQLite / JVM, for orientation only.
        val sample = probes(30).map { it.query }
        val oldMs = timeMs { sample.forEach { currentEngine(it) } } / sample.size
        val newMs = timeMs { sample.forEach { newEngine(it) } } / sample.size
        println("SPRINT1-SEARCH-STAT latency_desktop probes=${sample.size} current_avg_ms=${"%.1f".format(oldMs)} prototype_avg_ms=${"%.1f".format(newMs)}")
        println("SPRINT1-SEARCH-STAT large run took ${(System.nanoTime() - started) / 1_000_000_000} s")
    }

    /**
     * Where does the target of a probe land in the CURRENT search when the page limit is removed? Tells whether a
     * miss on page 1 is a near miss (page 2) or far away, which decides whether ranking work could help.
     */
    @Test
    fun rankDiagnosisForTheSearchBaselineReport() {
        assumeTrue("set MYKAMUS_SEARCH_LAB=1 to run", System.getenv("MYKAMUS_SEARCH_LAB") == "1")

        val perType = System.getenv("MYKAMUS_SEARCH_LAB_N")?.toIntOrNull() ?: 150

        class Rank { var n = 0; var empty = 0; var page1 = 0; var rank31to60 = 0; var rank61to150 = 0; var later = 0; var absent = 0 }

        val byType = linkedMapOf<String, Rank>()

        for (probe in probes(perType) + affixProbes(perType)) {

            val sql = KamusSql.search(probe.query, Constants.AR, sarafEnabled = true)!!.replace(" LIMIT 30 ", " ").replace(" LIMIT 10 ", " ")

            val ids = db.createStatement().use { statement ->
                statement.executeQuery(sql).use { results ->
                    val out = ArrayList<Int>()
                    while (results.next()) out.add(results.getInt(1))
                    out
                }
            }

            val rank = ids.indexOf(probe.targetId)
            val stat = byType.getOrPut(probe.type) { Rank() }

            stat.n++
            when {
                ids.isEmpty() -> stat.empty++
                rank < 0 -> stat.absent++
                rank < 30 -> stat.page1++
                rank < 60 -> stat.rank31to60++
                rank < 150 -> stat.rank61to150++
                else -> stat.later++
            }
        }

        for ((type, r) in byType) {
            println(
                    "SPRINT3-RANK type=$type n=${r.n} empty=${r.empty} page1=${r.page1} rank31to60=${r.rank31to60} " +
                            "rank61to150=${r.rank61to150} later=${r.later} absent=${r.absent}"
            )
        }
    }

    private fun timeMs(block: () -> Unit): Double {
        val start = System.nanoTime()
        block()
        return (System.nanoTime() - start) / 1_000_000.0
    }
}
