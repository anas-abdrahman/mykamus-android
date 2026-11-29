package com.mynasmah.mykamus.core.text

import java.text.Normalizer

/**
 * Builds Arabic SEARCH KEYS. A key is only ever used to look text up; the original text is what the
 * user sees and must always be stored and displayed separately (never replace it with a key).
 *
 * The function is pure and deterministic: no locale, no platform classes, no I/O. It is idempotent
 * (`normalize(normalize(x)) == normalize(x)`) and never throws.
 *
 * Two levels exist because folding is lossy. [Level.MINIMAL] only removes what carries no lexical
 * information for a lookup; [Level.SEARCH] additionally folds spelling variants that users mix up.
 * A caller can match on the SEARCH key for recall and then rank entries whose MINIMAL key is equal
 * to the query's MINIMAL key first, so that an exact spelling still wins over a folded one.
 *
 * What is NOT touched at either level: Latin letters (no case folding, SQL's LIKE already handles
 * ASCII case), digits, punctuation (including the Arabic comma), and the standalone hamza (U+0621):
 * folding it away would turn "ماء" (water) into "ما".
 *
 * Character codes are written as escapes on purpose: many of them are invisible or combining
 * characters that cannot be reviewed when pasted into source code.
 *
 * [VERSION] must be bumped whenever the output for any input can change, because stored keys
 * (`*_normalized` columns in `mykamus_linguistic.db`) have to be recomputed then.
 */
object ArabicNormalizer {

    /** Version of the normalization rules. Stored in the linguistic database's metadata. */
    const val VERSION = 1

    enum class Level {

        /**
         * Unicode compatibility form (NFKC), then removal of diacritics (harakat and the other
         * combining marks), tatweel and invisible format characters, and whitespace collapsing.
         * Alef, hamza, ya and ta marbuta spellings are preserved.
         */
        MINIMAL,

        /**
         * [MINIMAL] plus folding of spelling variants:
         *  - alef with madda, hamza above, hamza below, and alef wasla (U+0622, U+0623, U+0625, U+0671) to plain alef (U+0627)
         *  - alef maqsura (U+0649) to ya (U+064A)
         *  - ta marbuta (U+0629) to ha (U+0647)
         *  - waw with hamza (U+0624) to waw (U+0648), ya with hamza (U+0626) to ya (U+064A)
         *  - Persian/Urdu kaf (U+06A9) to Arabic kaf (U+0643) and Persian yeh (U+06CC) to ya (U+064A)
         */
        SEARCH
    }

    /** Normalizes [text]. Empty or blank input gives an empty string. */
    fun normalize(text: String, level: Level = Level.SEARCH): String {

        if (text.isEmpty()) return ""

        // Presentation forms (the Allah ligature, lam-alef, ...) become ordinary letters, and a
        // decomposed alef + madda is recomposed to U+0622, which must happen before the marks are
        // removed below.
        val composed = Normalizer.normalize(text, Normalizer.Form.NFKC)

        val out = StringBuilder(composed.length)
        var pendingSpace = false

        for (c in composed) {

            when {
                isSpace(c) -> pendingSpace = true

                isIgnorable(c) -> Unit

                else -> {
                    if (pendingSpace && out.isNotEmpty()) out.append(' ')
                    pendingSpace = false
                    out.append(if (level == Level.SEARCH) fold(c) else c)
                }
            }
        }

        return out.toString()
    }

    private fun fold(c: Char): Char = when (c) {
        '\u0622', '\u0623', '\u0625', '\u0671' -> '\u0627' // alef variants -> alef
        '\u0649' -> '\u064A'                               // alef maqsura -> ya
        '\u0629' -> '\u0647'                               // ta marbuta -> ha
        '\u0624' -> '\u0648'                               // waw with hamza -> waw
        '\u0626' -> '\u064A'                               // ya with hamza -> ya
        '\u06A9' -> '\u0643'                               // Persian kaf -> kaf
        '\u06CC' -> '\u064A'                               // Persian yeh -> ya
        else -> c
    }

    /** Whitespace, including the no-break spaces that `Character.isWhitespace` does not cover. */
    private fun isSpace(c: Char): Boolean = Character.isWhitespace(c) || Character.isSpaceChar(c)

    /**
     * Characters that are dropped: tatweel, Arabic combining marks (harakat, shadda, sukun, dagger
     * alef, Quranic annotation marks) and invisible format characters.
     *
     * The ranges are listed explicitly instead of using a Unicode category so that the result does
     * not depend on the Unicode version of the platform.
     */
    private fun isIgnorable(c: Char): Boolean = when (c) {
        '\u0640' -> true                                            // tatweel
        in '\u0610'..'\u061A' -> true                               // honorific and Quranic signs
        in '\u064B'..'\u065F' -> true                               // fathatan .. sukun, madda, hamza marks
        '\u0670' -> true                                            // superscript (dagger) alef
        in '\u06D6'..'\u06DC', in '\u06DF'..'\u06E4' -> true        // Quranic annotation marks
        '\u06E7', '\u06E8', in '\u06EA'..'\u06ED' -> true
        '\u00AD' -> true                                            // soft hyphen
        '\u061C', '\u200B', '\u200C', '\u200D', '\u200E', '\u200F' -> true // ALM, ZWSP, ZWNJ, ZWJ, LRM, RLM
        in '\u202A'..'\u202E', in '\u2060'..'\u2064', in '\u2066'..'\u2069' -> true // bidi controls, word joiner
        '\uFEFF' -> true                                            // byte order mark
        else -> false
    }
}
