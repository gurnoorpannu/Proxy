package com.proxy.eval

import com.proxy.core.DtmfKey
import com.proxy.core.Language
import com.proxy.core.DtmfKey.FOUR
import com.proxy.core.DtmfKey.ONE
import com.proxy.core.DtmfKey.THREE
import com.proxy.core.DtmfKey.TWO
import com.proxy.core.agent.EngineConfig
import com.proxy.core.agent.Goal
import com.proxy.core.agent.KeyOption
import com.proxy.core.agent.LineKind
import com.proxy.core.agent.LineKind.ENDING
import com.proxy.core.agent.LineKind.HOLD
import com.proxy.core.agent.LineKind.HUMAN
import com.proxy.core.agent.LineKind.MENU
import com.proxy.core.agent.LineKind.PRIVATE_DETAILS
import com.proxy.core.agent.Question
import com.proxy.core.agent.SpokenText
import com.proxy.sarvam.PrismJudge
import java.util.Locale
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/** [key] is null when no key should be pressed. The lines are made up, not taken from real calls. */
private class Example(
    val goal: Goal, val kind: LineKind, val key: DtmfKey?, val original: List<String>, val english: List<String>,
)

private val block = Goal("Block my lost debit card", Language.HINDI)
private val bill = Goal("ਮੇਰਾ ਬਿੱਲ ਜ਼ਿਆਦਾ ਆਇਆ ਹੈ", Language.PUNJABI)
private val refund = Goal("refund nahi aaya", Language.HINDI)

private val examples = listOf(
    Example(block, MENU, ONE, listOf("हिंदी के लिए 1 दबाएँ।", "अंग्रेज़ी के लिए 2 दबाएँ।"), listOf("For Hindi, press 1.", "For English, press 2.")),
    Example(bill, MENU, THREE, listOf("हिंदी के लिए 1 दबाएँ, अंग्रेज़ी के लिए 2 दबाएँ, ਪੰਜਾਬੀ ਲਈ 3 ਦਬਾਓ।"), listOf("For Hindi press 1, for English press 2, for Punjabi press 3.")),
    Example(block, MENU, TWO, listOf("खाते का बैलेंस जानने के लिए 1 दबाएँ।", "कार्ड ब्लॉक करने के लिए 2 दबाएँ।", "लोन की जानकारी के लिए 3 दबाएँ।"), listOf("To know your account balance, press 1.", "To block a card, press 2.", "For loan information, press 3.")),
    Example(block, MENU, FOUR, listOf("नए खाते के लिए 1 दबाएँ।", "लोन के लिए 2 दबाएँ।", "डेबिट कार्ड की सेवाओं के लिए 4 दबाएँ।"), listOf("For a new account, press 1.", "For loans, press 2.", "For debit card services, press 4.")),
    Example(bill, MENU, TWO, listOf("ਰੀਚਾਰਜ ਲਈ 1 ਦਬਾਓ।", "ਬਿੱਲ ਦੀ ਸ਼ਿਕਾਇਤ ਲਈ 2 ਦਬਾਓ।", "ਨਵੇਂ ਕਨੈਕਸ਼ਨ ਲਈ 3 ਦਬਾਓ।"), listOf("For recharge, press 1.", "For a billing complaint, press 2.", "For a new connection, press 3.")),
    Example(refund, MENU, THREE, listOf("ऑर्डर ट्रैक करने के लिए 1 दबाएँ।", "ऑर्डर कैंसिल करने के लिए 2 दबाएँ।", "रिफंड की स्थिति के लिए 3 दबाएँ।"), listOf("To track an order, press 1.", "To cancel an order, press 2.", "For refund status, press 3.")),
    Example(block, MENU, null, listOf("होम लोन के लिए 1 दबाएँ।", "फिक्स्ड डिपॉज़िट के लिए 2 दबाएँ।"), listOf("For home loans, press 1.", "For fixed deposits, press 2.")),
    Example(block, HOLD, null, listOf("हमारे सभी प्रतिनिधि व्यस्त हैं, कृपया लाइन पर बने रहें।"), listOf("All our representatives are busy, please stay on the line.")),
    Example(bill, HOLD, null, listOf("ਤੁਹਾਡੀ ਕਾਲ ਸਾਡੇ ਲਈ ਬਹੁਤ ਮਹੱਤਵਪੂਰਨ ਹੈ, ਕਿਰਪਾ ਕਰਕੇ ਉਡੀਕ ਕਰੋ।"), listOf("Your call is very important to us, please wait.")),
    Example(block, HOLD, null, listOf("क्या आप जानते हैं, अब आप हमारे ऐप से घर बैठे खाता खोल सकते हैं।"), listOf("Did you know, you can now open an account from home with our app.")),
    Example(block, HUMAN, null, listOf("नमस्ते, मैं राहुल बोल रहा हूँ, मैं आपकी क्या सहायता कर सकता हूँ?"), listOf("Hello, this is Rahul speaking, how may I help you?")),
    Example(bill, HUMAN, null, listOf("ਸਤ ਸ੍ਰੀ ਅਕਾਲ ਜੀ, ਮੇਰਾ ਨਾਮ ਸਿਮਰਨ ਹੈ, ਦੱਸੋ ਮੈਂ ਤੁਹਾਡੀ ਕੀ ਮਦਦ ਕਰਾਂ?"), listOf("Hello, my name is Simran, tell me, how can I help you?")),
    Example(refund, HUMAN, null, listOf("हेलो? हाँ जी, आपकी आवाज़ आ रही है?"), listOf("Hello? Yes, can you hear me?")),
    Example(block, PRIVATE_DETAILS, null, listOf("कृपया अपने कार्ड के आखिरी 4 अंक दर्ज करें।"), listOf("Please enter the last 4 digits of your card.")),
    Example(block, PRIVATE_DETAILS, null, listOf("आपके मोबाइल पर भेजा गया ओटीपी दर्ज करें।"), listOf("Enter the OTP sent to your mobile.")),
    Example(refund, ENDING, null, listOf("कॉल करने के लिए धन्यवाद, कृपया बाद में कॉल करें।"), listOf("Thank you for calling, please call later.")),
)

private class Score(val label: String) {
    var kindsRight = 0
    var keysPressed = 0
    var keysRight = 0
    var wrongPresses = 0
    var chanceOfTruth = 0.0
}

/** Compares Prism on the spoken language and on English. Uses about 35 Prism calls, well under one rupee. */
fun main() = runBlocking {
    val judge = PrismJudge(System.getenv("SARVAM_API_KEY").orEmpty().ifEmpty { error("Add sarvam.api.key to local.properties") })
    val threshold = EngineConfig().keyThreshold
    val gate = Semaphore(1) // Faster goes over the Prism rate limit.
    listOf<Pair<String, (Example) -> List<String>>>("Original" to { it.original }, "English" to { it.english }).forEach { (name, linesOf) ->
        val score = Score(name)
        val verdicts = examples.map { example ->
            async {
                val lines = linesOf(example)
                gate.withPermit { judge.judge(Question(1, example.goal, lines, SpokenText.offeredKeys(lines.joinToString(" ")))) }
            }
        }.awaitAll()
        println("\n$name")
        examples.zip(verdicts).forEach { (example, verdict) ->
            val best = verdict.bestKey
            val pressed = (best?.key as? KeyOption.Press)?.key?.takeIf { verdict.kind == MENU && best.value >= threshold }
            score.chanceOfTruth += verdict.chanceOf(example.kind)
            if (verdict.kind == example.kind) score.kindsRight++
            if (pressed != null) score.keysPressed++
            if (pressed != null && pressed == example.key) score.keysRight++
            if (pressed != null && pressed != example.key) score.wrongPresses++
            println(
                String.format(
                    Locale.ROOT, "  %-15s heard as %-15s %.2f | key %-5s chose %-28s %.2f | %s", example.kind, verdict.kind,
                    verdict.chanceOf(verdict.kind), example.key ?: "-", best?.key ?: "-", best?.value ?: 0.0, linesOf(example).last(),
                ),
            )
        }
        val menus = examples.count { it.key != null }
        println(
            String.format(
                Locale.ROOT, "%s: kind right %d/%d, right key pressed %d/%d, wrong presses %d, average chance given to the right kind %.2f",
                score.label, score.kindsRight, examples.size, score.keysRight, menus, score.wrongPresses, score.chanceOfTruth / examples.size,
            ),
        )
    }
}
