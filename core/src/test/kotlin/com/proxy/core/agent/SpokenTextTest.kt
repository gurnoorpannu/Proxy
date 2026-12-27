package com.proxy.core.agent

import com.proxy.core.DtmfKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpokenTextTest {
    @Test
    fun `finds offered keys in English, Hindi and Punjabi`() {
        assertEquals(setOf(DtmfKey.ONE, DtmfKey.STAR), SpokenText.offeredKeys("Press one for cards, or star to go back"))
        assertEquals(setOf(DtmfKey.ONE, DtmfKey.TWO), SpokenText.offeredKeys("हिंदी के लिए एक दबाएँ, कार्ड के लिए २ दबाएँ।"))
        assertEquals(setOf(DtmfKey.TWO, DtmfKey.SEVEN), SpokenText.offeredKeys("ਪੰਜਾਬੀ ਲਈ ਦੋ ਦਬਾਓ, ਬਿੱਲ ਲਈ ੭ ਦਬਾਓ"))
    }

    @Test
    fun `finds offered keys in every other language`() {
        listOf(
            "ব্যালেন্সের জন্য এক টিপুন, নেটওয়ার্কের জন্য ২ টিপুন।",
            "બેલેન્સ માટે ૧ દબાવો, નેટવર્ક માટે બે દબાવો.",
            "ಬ್ಯಾಲೆನ್ಸ್‌ಗಾಗಿ 1 ಅನ್ನು ಒತ್ತಿ, ನೆಟ್‌ವರ್ಕ್‌ಗಾಗಿ ಎರಡು ಒತ್ತಿ.",
            "ബാലൻസിനായി 1 അമർത്തുക, നെറ്റ്‌വർക്കിനായി രണ്ട് അമർത്തുക.",
            "बॅलन्ससाठी एक दाबा, नेटवर्कसाठी दोन दाबा.",
            "ବାଲାନ୍ସ ପାଇଁ ୧ ଦବାନ୍ତୁ, ନେଟୱାର୍କ ପାଇଁ ଦୁଇ ଦବାନ୍ତୁ।",
            "இருப்புக்கு 1ஐ அழுத்தவும், நெட்வொர்க்கிற்கு 2-ஐ அழுத்தவும்.",
            "బ్యాలెన్స్ కోసం ఒకటి నొక్కండి, నెట్‌వర్క్ కోసం 2 నొక్కండి.",
        ).forEach { assertEquals(it, setOf(DtmfKey.ONE, DtmfKey.TWO), SpokenText.offeredKeys(it)) }
        assertEquals(emptySet<DtmfKey>(), SpokenText.offeredKeys("Get a new 4G plan"))
        // Tamil and Kannada join "the" to the spoken number.
        assertEquals(setOf(DtmfKey.ONE, DtmfKey.TWO), SpokenText.offeredKeys("இருப்புக்கு ஒன்றை அழுத்தவும். கடனுக்கு இரண்டை அழுத்தவும்."))
        assertEquals(setOf(DtmfKey.ONE, DtmfKey.TWO), SpokenText.offeredKeys("ಬ್ಯಾಲೆನ್ಸ್‌ಗಾಗಿ ಒಂದನ್ನು ಒತ್ತಿ. ಸಾಲಕ್ಕಾಗಿ ಎರಡನ್ನು ಒತ್ತಿ."))
    }

    @Test
    fun `spots an OTP and a greeting even with an ending joined on`() {
        listOf(
            "ওটিপি দিন", "તમારો ઓટીપી આપો", "ನಿಮ್ಮ ಒಟಿಪಿಯನ್ನು ಹೇಳಿ", "നിങ്ങളുടെ ഒടിപി പറയുക", "तुमचा ओटीपी सांगा",
            "ଆପଣଙ୍କ ଓଟିପି କୁହନ୍ତୁ", "உங்கள் ஓடிபியை சொல்லுங்கள்", "మీ ఓటీపీని చెప్పండి",
        ).forEach { assertTrue(it, SpokenText.mentionsPrivateDetails(it)) }
        listOf("হ্যালো", "હેલો", "ಹಲೋ", "ഹലോ", "हॅलो", "ହେଲୋ", "ஹலோ", "హలో")
            .forEach { assertTrue(it, SpokenText.soundsLikeAPerson(it)) }
    }

    @Test
    fun `keeps each key with its option in Tamil and Bengali`() {
        assertEquals(
            "இருப்புக்கு 1ஐ அழுத்தவும்।\nநெட்வொர்க்கிற்கு 2ஐ அழுத்தவும்।",
            SpokenText.menuRows(listOf("இருப்புக்கு. 1ஐ அழுத்தவும். நெட்வொர்க்கிற்கு. 2ஐ அழுத்தவும்.")),
        )
        assertEquals("বিলের জন্য 1 টিপুন।\nসিমের জন্য 2 টিপুন।", SpokenText.menuRows(listOf("বিলের জন্য। 1 টিপুন। সিমের জন্য। 2 টিপুন।")))
    }

    @Test
    fun `does not read keys out of longer numbers`() {
        assertEquals(emptySet<DtmfKey>(), SpokenText.offeredKeys("Call us on 18001234 or visit in 24 hours"))
        assertEquals(emptySet<DtmfKey>(), SpokenText.offeredKeys("Your balance is 1.37 GB until 10:15 PM"))
    }

    @Test
    fun `knows when a menu has offered a key`() {
        val offers = listOf(
            "For cards, press 1.", "Naye offers layi 1 nappo.", "Recharge ke liye 1 DABAYE", "ਰੀਚਾਰਜ ਲਈ 1 ਨੱਪੋ।", "रिचार्ज के लिए 1 दबाएं",
            "রিচার্জের জন্য 1 টিপুন", "રિચાર્જ માટે 1 દબાવો", "ರೀಚಾರ್ಜ್‌ಗಾಗಿ 1 ಒತ್ತಿ", "റീചാർജിന് 1 അമർത്തുക", "रिचार्जसाठी 1 दाबा",
            "ରିଚାର୍ଜ ପାଇଁ 1 ଦବାନ୍ତୁ", "ரீசார்ஜுக்கு 1 அழுத்தவும்", "రీఛార్జ్ కోసం 1 నొక్కండి",
        )
        offers.forEach { assertTrue(it, SpokenText.saysPress(it)) }
        listOf("Tuhada maujuda data balance 1.", "Your express order 4 is here.", "ਤੁਹਾਡਾ ਡੇਟਾ ਬੈਲੈਂਸ 1.37 ਜੀਬੀ ਹੈ").forEach {
            assertFalse(it, SpokenText.saysPress(it))
        }
    }

    @Test
    fun `keeps each key with its option when Punjabi comes in English letters`() {
        assertEquals("Recharge layi 1 nappo।\nNetwork layi 3 nappo।", SpokenText.menuRows(listOf("Recharge layi. 1 nappo.", "Network layi. 3 nappo.")))
    }

    @Test
    fun `a longer line heard twice is a repeat but hello is not`() {
        val hold = SpokenText.words("All our agents are busy, please stay on the line")
        assertTrue(SpokenText.isRepeat(SpokenText.words("All our agents are busy. Please stay on the line."), listOf(hold)))
        val hello = SpokenText.words("Hello, hello?")
        assertFalse(SpokenText.isRepeat(hello, listOf(hello)))
    }

    @Test
    fun `spots private details as whole words`() {
        assertTrue(SpokenText.mentionsPrivateDetails("Please enter your 4 digit PIN"))
        assertTrue(SpokenText.mentionsPrivateDetails("कृपया अपना ओटीपी दर्ज करें"))
        assertFalse(SpokenText.mentionsPrivateDetails("Keep typing to see our shipping options"))
    }

    @Test
    fun `keeps each key with the option before it`() {
        // As Saaras wrote part of the Jio menu on a real call.
        val heard = listOf(
            "नए ऑफर्स और रिचार्ज के लिए।\n1 नप्पो। पिछले 5 रिचार्ज की जानकारी के लिए।\n2 नप्पो। नेटवर्क की समस्याओं के लिए।",
            "3 नप्पो। ਭਾਸ਼ਾ ਬਦਲਣ ਲਈ 6 ਨੱਪੋ।",
        )
        assertEquals(
            """
            नए ऑफर्स और रिचार्ज के लिए 1 नप्पो।
            पिछले 5 रिचार्ज की जानकारी के लिए 2 नप्पो।
            नेटवर्क की समस्याओं के लिए 3 नप्पो।
            ਭਾਸ਼ਾ ਬਦਲਣ ਲਈ 6 ਨੱਪੋ।
            """.trimIndent(),
            SpokenText.menuRows(heard),
        )
    }

    @Test
    fun `leaves an English menu alone`() {
        assertEquals("For cards, press 1. For loans, press 2.", SpokenText.menuRows(listOf("For cards, press 1.", "For loans, press 2.")))
    }
}
