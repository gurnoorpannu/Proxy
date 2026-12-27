package com.proxy.core.agent

import com.proxy.core.DtmfKey
import java.text.Normalizer

/** Plain rules about what a line says. They back up Prism, they do not replace it. */
object SpokenText {
    private const val SAME_LINE = 0.8

    /** People repeat short lines such as "Hello? Hello?", so only longer repeats mean a recording. */
    private const val MIN_WORDS_FOR_REPEAT = 4

    /** Tamil and others join an ending to the digit, as in "press the 1". Latin letters stay, so "4G" is not a key. */
    private val digitWithEnding = Regex("(?<=\\d)(?=[\\p{L}\\p{M}&&[^a-zA-Z]])")
    private val joiners = Regex("[\\u200C\\u200D]")

    /** Joins "1.37" and "10:15", so that a balance or a time does not look like keys. */
    private val insideNumber = Regex("(?<=\\d)[.:](?=\\d)")
    private val wordBreak = Regex("[^\\p{L}\\p{M}\\p{N}*#]+")

    private val spokenKeys: Map<String, DtmfKey> = mapOf(
        DtmfKey.ZERO to "0 zero शून्य ज़ीरो जीरो ਜ਼ੀਰੋ ਜੀਰੋ ਸਿਫ਼ਰ শূন্য શૂન્ય ઝીરો ಸೊನ್ನೆ ಶೂನ್ಯ പൂജ്യം ଶୂନ ଶୂନ୍ୟ பூஜ்ஜியம் பூஜ்யம் సున్నా జీరో பூஜ்ஜியத்தை ಸೊನ್ನೆಯನ್ನು",
        DtmfKey.ONE to "1 one एक ਇੱਕ ਇਕ এক એક ಒಂದು ഒന്ന് ଏକ ஒன்று ఒకటి ஒன்றை ಒಂದನ್ನು",
        DtmfKey.TWO to "2 two दो ਦੋ দুই બે ಎರಡು രണ്ട് दोन ଦୁଇ இரண்டு రెండు இரண்டை ಎರಡನ್ನು",
        DtmfKey.THREE to "3 three तीन ਤਿੰਨ তিন ત્રણ ಮೂರು മൂന്ന് ତିନି மூன்று మూడు மூன்றை ಮೂರನ್ನು",
        DtmfKey.FOUR to "4 four चार ਚਾਰ চার ચાર ನಾಲ್ಕು നാല് ଚାରି நான்கு நாலு నాలుగు நான்கை ನಾಲ್ಕನ್ನು",
        DtmfKey.FIVE to "5 five पांच पाँच ਪੰਜ পাঁচ પાંચ ಐದು അഞ്ച് पाच ପାଞ୍ଚ ஐந்து ఐదు ஐந்தை ಐದನ್ನು",
        DtmfKey.SIX to "6 six छह छः छे ਛੇ ছয় છ ಆರು ആറ് सहा ଛଅ ஆறு ఆరు ஆறை ಆರನ್ನು",
        DtmfKey.SEVEN to "7 seven सात ਸੱਤ সাত સાત ಏಳು ഏഴ് ସାତ ஏழு ఏడు ஏழை ಏಳನ್ನು",
        DtmfKey.EIGHT to "8 eight आठ ਅੱਠ আট આઠ ಎಂಟು എട്ട് ଆଠ எட்டு ఎనిమిది எட்டை ಎಂಟನ್ನು",
        DtmfKey.NINE to "9 nine नौ ਨੌਂ নয় નવ ಒಂಬತ್ತು ഒൻപത് ഒമ്പത് नऊ ନଅ ஒன்பது తొమ్మిది ஒன்பதை ಒಂಬತ್ತನ್ನು",
        DtmfKey.STAR to "* star asterisk स्टार ਸਟਾਰ স্টার સ્ટાર ಸ್ಟಾರ್ സ്റ്റാർ ଷ୍ଟାର ஸ்டார் స్టార్",
        DtmfKey.HASH to "# hash pound हैश ਹੈਸ਼ হ্যাশ હેશ ಹ್ಯಾಶ್ ഹാഷ് हॅश ହ୍ୟାସ୍ ஹாஷ் హాష్",
    ).flatMap { (key, words) -> words.split(" ").map { normalize(it) to key } }.toMap()

    private val personOpenings = listOf(
        "how may i", "how can i", "my name is", "speaking", "hello", "good morning", "good afternoon",
        "good evening", "हैलो", "हेलो", "ਹੈਲੋ", "नमस्ते", "नमस्कार", "मेरा नाम", "मैं आपकी", "बोल रहा", "बोल रही",
        "ਸਤ ਸ੍ਰੀ ਅਕਾਲ", "ਮੇਰਾ ਨਾਮ", "ਮੈਂ ਤੁਹਾਡੀ", "ਬੋਲ ਰਿਹਾ", "ਬੋਲ ਰਹੀ",
        "হ্যালো", "নমস্কার", "আমার নাম", "હેલો", "હલો", "નમસ્તે", "નમસ્કાર", "મારું નામ",
        "ಹಲೋ", "ನಮಸ್ಕಾರ", "ನಮಸ್ತೆ", "ನನ್ನ ಹೆಸರು", "ഹലോ", "നമസ്കാരം", "എന്റെ പേര്", "हॅलो", "माझे नाव", "माझं नाव",
        "ହେଲୋ", "ହାଲୋ", "ହ୍ୟାଲୋ", "ନମସ୍କାର", "ମୋ ନାମ", "ମୋର ନାମ", "ஹலோ", "வணக்கம்", "என் பெயர்", "என் பேரு",
        "namaste", "namaskar", "sat sri akal", "mera naam", "mera naa", "bol raha", "bol rahi",
        "హలో", "నమస్కారం", "నమస్తే", "నా పేరు",
    ).map(::normalize)

    private val privateDetails = listOf(
        "otp", "one time password", "pin", "cvv", "password", "card number", "digits of your card",
        "ओटीपी", "पिन", "सीवीवी", "पासवर्ड", "कार्ड नंबर", "ਓਟੀਪੀ", "ਪਿੰਨ", "ਪਿਨ", "ਪਾਸਵਰਡ", "ਕਾਰਡ ਨੰਬਰ",
        "ওটিপি", "পিন", "সিভিভি", "পাসওয়ার্ড", "কার্ড নম্বর", "ઓટીપી", "પિન", "સીવીવી", "પાસવર્ડ", "કાર્ડ નંબર",
        "ಒಟಿಪಿ", "ಓಟಿಪಿ", "ಪಿನ್", "ಸಿವಿವಿ", "ಪಾಸ್ವರ್ಡ್", "ಕಾರ್ಡ್ ಸಂಖ್ಯೆ", "ಕಾರ್ಡ್ ನಂಬರ್",
        "ഒടിപി", "പിൻ", "സിവിവി", "പാസ്വേഡ്", "കാർഡ് നമ്പർ", "कार्ड क्रमांक",
        "ଓଟିପି", "ପିନ", "ସିଭିଭି", "ପାସୱାର୍ଡ", "କାର୍ଡ ନମ୍ବର", "ஓடிபி", "ஓடீபி", "பின் எண்", "பின் நம்பர்", "சிவிவி",
        "பாஸ்வேர்ட்", "கடவுச்சொல்", "கார்டு எண்", "கார்டு நம்பர்", "அட்டை எண்",
        "ఓటిపి", "ఓటీపీ", "ఓటిపీ", "పిన్", "సివివి", "సీవీవీ", "పాస్వర్డ్", "కార్డ్ నంబర్", "కార్డు నంబర్", "కార్డ్ నెంబర్",
    ).map(::normalize)

    /** "For" in Indian languages. It comes after the option and right before its key, and some languages join it on. */
    private const val FOR = "(?:लिए|लिये|साठी|ਲਈ|ਲੀਏ|জন্য|জন্যে|માટે|ಗಾಗಿ|ಕ್ಕಾಗಿ|ಗೆ|ಕ್ಕೆ|വേണ്ടി|ായി|ପାଇଁ|க்கு|ற்கு|కోసం|కొరకు|కి|కు|\\b(?:liye|lye|layi|lai))"
    private const val PRESS = "(?:दबाएँ|दबाएं|दबाए|दबाइए|दबाइये|दबायें|दबाओ|नप्पो|नपो|ਦਬਾਓ|ਦਬਾਉ|ਦੱਬੋ|ਦਬਾਏਂ|ਨੱਪੋ|ਨਪੋ|" +
        "दाबा|টিপুন|চাপুন|દબાવો|ಒತ್ತಿರಿ|ಒತ್ತಿ|അമർത്തുക|അമർത്തൂ|ଦବାନ୍ତୁ|ଦାବନ୍ତୁ|ଚାପନ୍ତୁ|ଟିପନ୍ତୁ|" +
        "அழுத்தவும்|அழுத்துங்கள்|அழுத்துக|నొక్కండి|\\b(?:nappo|napo|dabao|dabaye|dabaen|dabayen|dabaiye)\\b)"
    private val offersKey = Regex("$PRESS|\\b(?:press|dial)\\b", RegexOption.IGNORE_CASE)
    private val stopBeforeKey = Regex("($FOR)\\s*[।.,…]+\\s*(?=(?:[^\\s।.,]+\\s+){1,2}$PRESS)", RegexOption.IGNORE_CASE)
    private val afterPress = Regex("($PRESS)\\s*[।.,]*\\s*", RegexOption.IGNORE_CASE)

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

    /** True once the text tells the caller to press something. Before that, its numbers may be a balance or a date. */
    fun saysPress(text: String): Boolean = offersKey.containsMatchIn(text.replace(joiners, ""))

    fun soundsLikeAPerson(text: String): Boolean = "?" in text || containsAny(text, personOpenings)

    fun mentionsPrivateDetails(text: String): Boolean = containsAny(text, privateDetails)

    private fun containsAny(text: String, phrases: List<String>): Boolean {
        val padded = " ${normalize(text)} "
        // Many Indian languages join endings to a word, so there the start of the word is enough.
        return phrases.any { (if (it.last() in 'a'..'z') " $it " else " $it") in padded }
    }

    private fun overlap(a: Set<String>, b: Set<String>): Double =
        a.count(b::contains).toDouble() / (a + b).size

    private fun normalize(text: String): String {
        val digits = text.map { if (it.isDigit()) Character.digit(it, 10).digitToChar() else it }.joinToString("")
        return Normalizer.normalize(digits, Normalizer.Form.NFKC).lowercase()
            .replace(joiners, "").replace(insideNumber, "").replace(digitWithEnding, " ").replace(wordBreak, " ").trim()
    }
}
