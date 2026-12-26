package com.proxy.core.agent

import com.proxy.core.DtmfKey
import java.text.Normalizer

/** Plain rules about what a line says. They back up Prism, they do not replace it. */
object SpokenText {
    private const val SAME_LINE = 0.8

    /** People repeat short lines such as "Hello? Hello?", so only longer repeats mean a recording. */
    private const val MIN_WORDS_FOR_REPEAT = 4

    private val wordBreak = Regex("[^\\p{L}\\p{M}\\p{N}*#]+")

    private val spokenKeys: Map<String, DtmfKey> = mapOf(
        DtmfKey.ZERO to "0 zero शून्य ज़ीरो जीरो ਜ਼ੀਰੋ ਜੀਰੋ ਸਿਫ਼ਰ",
        DtmfKey.ONE to "1 one एक ਇੱਕ ਇਕ",
        DtmfKey.TWO to "2 two दो ਦੋ",
        DtmfKey.THREE to "3 three तीन ਤਿੰਨ",
        DtmfKey.FOUR to "4 four चार ਚਾਰ",
        DtmfKey.FIVE to "5 five पांच पाँच ਪੰਜ",
        DtmfKey.SIX to "6 six छह छः छे ਛੇ",
        DtmfKey.SEVEN to "7 seven सात ਸੱਤ",
        DtmfKey.EIGHT to "8 eight आठ ਅੱਠ",
        DtmfKey.NINE to "9 nine नौ ਨੌਂ",
        DtmfKey.STAR to "* star asterisk स्टार ਸਟਾਰ",
        DtmfKey.HASH to "# hash pound हैश ਹੈਸ਼",
    ).flatMap { (key, words) -> words.split(" ").map { normalize(it) to key } }.toMap()

    private val personOpenings = listOf(
        "how may i", "how can i", "my name is", "speaking", "hello", "good morning", "good afternoon",
        "good evening", "हैलो", "हेलो", "ਹੈਲੋ", "नमस्ते", "नमस्कार", "मेरा नाम", "मैं आपकी", "बोल रहा", "बोल रही",
        "ਸਤ ਸ੍ਰੀ ਅਕਾਲ", "ਮੇਰਾ ਨਾਮ", "ਮੈਂ ਤੁਹਾਡੀ", "ਬੋਲ ਰਿਹਾ", "ਬੋਲ ਰਹੀ",
    ).map(::normalize)

    private val privateDetails = listOf(
        "otp", "one time password", "pin", "cvv", "password", "card number", "digits of your card",
        "ओटीपी", "पिन", "सीवीवी", "पासवर्ड", "कार्ड नंबर", "ਓਟੀਪੀ", "ਪਿੰਨ", "ਪਿਨ", "ਪਾਸਵਰਡ", "ਕਾਰਡ ਨੰਬਰ",
    ).map(::normalize)

    /** "For" in Hindi and Punjabi, which comes after the option and right before its key. */
    private const val FOR = "(?:लिए|लिये|ਲਈ|ਲੀਏ)"
    private const val PRESS = "(?:दबाएँ|दबाएं|दबाए|दबाइए|दबाइये|दबायें|दबाओ|नप्पो|नपो|ਦਬਾਓ|ਦਬਾਉ|ਦੱਬੋ|ਦਬਾਏਂ|ਨੱਪੋ|ਨਪੋ)"
    private val stopBeforeKey = Regex("($FOR)\\s*[।.,…]+\\s*(?=[^\\s।.,]+\\s+$PRESS)")
    private val afterPress = Regex("($PRESS)\\s*[।.,]*\\s*")

    /**
     * The menu with one option on each row. Transcripts often put a full stop between a Hindi or Punjabi option and
     * its key, as in "For network. 3 press. For plans. 4 press.", which makes each key look like it belongs to the
     * option after it.
     */
    fun menuRows(lines: List<String>): String =
        lines.joinToString(" ") { it.replace('\n', ' ') }
            .replace(stopBeforeKey, "$1 ")
            .replace(afterPress, "$1।\n")
            .trim()

    fun words(text: String): Set<String> = normalize(text).split(" ").filter(String::isNotEmpty).toSet()

    fun isRepeat(line: Set<String>, earlier: List<Set<String>>): Boolean =
        line.size >= MIN_WORDS_FOR_REPEAT && earlier.any { overlap(line, it) >= SAME_LINE }

    /** True when most of [now] was already in [before]. A menu may still be playing, so [now] can be shorter. */
    fun isSameMenu(now: Set<String>, before: Set<String>): Boolean =
        now.size >= MIN_WORDS_FOR_REPEAT && now.count(before::contains) >= SAME_LINE * now.size

    fun offeredKeys(text: String): Set<DtmfKey> = words(text).mapNotNull(spokenKeys::get).toSet()

    fun soundsLikeAPerson(text: String): Boolean = "?" in text || containsAny(text, personOpenings)

    fun mentionsPrivateDetails(text: String): Boolean = containsAny(text, privateDetails)

    private fun containsAny(text: String, phrases: List<String>): Boolean {
        val padded = " ${normalize(text)} "
        return phrases.any { " $it " in padded }
    }

    private fun overlap(a: Set<String>, b: Set<String>): Double =
        a.count(b::contains).toDouble() / (a + b).size

    private fun normalize(text: String): String {
        val digits = text.map { if (it.isDigit()) Character.digit(it, 10).digitToChar() else it }.joinToString("")
        return Normalizer.normalize(digits, Normalizer.Form.NFKC).lowercase().replace(wordBreak, " ").trim()
    }
}
