package com.proxy.sarvam

import com.proxy.core.DtmfKey
import com.proxy.core.agent.KeyOption
import com.proxy.core.agent.LineKind
import com.proxy.core.agent.Question
import com.proxy.core.agent.SpokenText
import com.proxy.core.agent.Verdict
import java.io.IOException
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/** Asks Sarvam Prism what was heard and which key fits. https://docs.sarvam.ai/api-reference/decisions/systemone */
class PrismJudge(
    private val apiKey: String,
    private val endpoint: String = "https://api.sarvam.ai/v2/systemone",
    private val retryDelayMillis: Long = 500,
) {
    /** @throws IOException with a message for the user when Prism cannot answer. */
    suspend fun judge(question: Question): Verdict {
        val body = requestBody(question)
        repeat(MAX_RETRIES) { attempt ->
            val reply = postJson(endpoint, apiKey, body)
            if (reply.httpStatus !in retryable) return read(reply.orThrow())
            delay(retryDelayMillis shl attempt)
        }
        return read(postJson(endpoint, apiKey, body).orThrow())
    }

    private fun requestBody(question: Question): JsonObject = buildJsonObject {
        put("model", "sarvam-prism")
        putJsonObject("state") {
            put("caller_wants", question.goal.request)
            put("caller_prefers_language", question.goal.language.englishName)
            putJsonArray("heard_before") { (listOfNotNull(question.holdMessage) + question.lines.dropLast(1)).forEach { add(it) } }
            put("latest_line", question.lines.last())
            if (question.keys.isNotEmpty()) put("options_so_far", SpokenText.menuRows(question.lines))
        }
        putJsonObject("questions") {
            val mentionsPrivateDetails = SpokenText.mentionsPrivateDetails(question.lines.last())
            choice(
                KIND,
                "An automated caller is on a customer care phone line. What is latest_line?",
                if (mentionsPrivateDetails) kindOptions - PRIVATE else kindOptions,
            )
            // Helplines also warn callers never to share an OTP, and offer a new PIN. Asked together, Prism mixes them up.
            if (mentionsPrivateDetails) {
                choice(MENTION, "latest_line mentions an OTP, PIN, password or card. What does it tell the caller?", mentionOptions)
            }
            if (question.keys.isNotEmpty()) {
                choice(
                    KEY,
                    "options_so_far is a phone menu. If it offers languages, the caller " +
                        "needs caller_prefers_language. Otherwise the caller needs caller_wants. What should the caller do now?",
                    question.keys.associate { it.id to "The menu says to press ${it.spoken} for what the caller needs now" } +
                        mapOf(
                            WAIT to "The menu says to stay on the line or wait for what the caller needs now",
                            NONE to "No option in the menu leads to what the caller needs now",
                        ),
                )
                // Without the reminder Prism takes 0 for an operator, even where 0 repeats the menu.
                choice(
                    PERSON,
                    "options_so_far is a phone menu. Which option does it offer for talking to a person about caller_wants? " +
                        "Go by the words next to each key, not by what a key usually does.",
                    question.keys.associate {
                        it.id to "The menu says to press ${it.spoken} to talk to a person, such as an agent, advisor or officer"
                    } + mapOf(
                        OTHER_DESK to "The only person in the menu is for another matter, such as jobs, sales or fraud",
                        NONE to "The menu offers no person, only recorded services, hearing it again, or going back to a menu",
                    ),
                )
                choice(
                    COST,
                    "options_so_far is a phone menu. Does it say that the caller pays for talking to a person?",
                    mapOf(
                        PAID to "It names a charge for the call or for talking to a person, such as a price per minute",
                        FREE to "It names no charge for that. A price of a plan, product or bill does not count",
                    ),
                )
            }
        }
    }

    private fun JsonObjectBuilder.choice(id: String, instructions: String, options: Map<String, String>) =
        putJsonObject(id) {
            put("type", "choice")
            put("instructions", instructions)
            putJsonObject("criteria") { options.forEach { (option, meaning) -> put(option, meaning) } }
        }

    private fun read(body: String): Verdict {
        val answers = parseObject(body)?.get("answers") as? JsonObject
        val kinds = answers.probabilities(KIND).mapNotNull { (id, chance) -> kindsById[id]?.let { it to chance } }.toMap()
        if (kinds.isEmpty()) throw IOException("Sarvam Prism sent a reply Proxy could not read.")
        val mention = answers.probabilities(MENTION)
        val asked = mention[GIVE_NOW]
        val warned = mention[KEEP_SECRET] ?: 0.0
        val allKinds = if (asked == null) kinds else kinds.mapValues { (kind, chance) ->
            chance * (if (kind == LineKind.HUMAN) 1 - asked - warned else 1 - asked).coerceAtLeast(0.0)
        } + (LineKind.PRIVATE_DETAILS to asked)
        return Verdict(
            allKinds, keys = answers.options(KEY), personKeys = answers.options(PERSON),
            personCostsMoney = answers.probabilities(COST)[PAID] ?: 0.0,
        )
    }

    private fun JsonObject?.options(question: String): Map<KeyOption, Double> =
        probabilities(question).mapNotNull { (id, chance) -> optionsById[id]?.let { it to chance } }.toMap()

    private fun JsonObject?.probabilities(question: String): Map<String, Double> {
        val answer = this?.get(question) as? JsonObject
        val probabilities = answer?.get("probabilities") as? JsonObject ?: return emptyMap()
        return probabilities.mapNotNull { (id, value) ->
            (value as? JsonPrimitive)?.doubleOrNull?.let { id to it }
        }.toMap()
    }

    private companion object {
        const val MAX_RETRIES = 4
        const val KIND = "kind"
        const val KEY = "key"
        const val PERSON = "person"
        const val MENTION = "mention"
        const val PRIVATE = "private_details"
        const val GIVE_NOW = "give_it_now"
        const val KEEP_SECRET = "keep_it_secret"
        const val WAIT = "wait"
        const val NONE = "none_fit"
        const val COST = "cost"
        const val PAID = "costs_money"
        const val FREE = "no_charge"
        const val OTHER_DESK = "other_matter"
        val retryable = setOf(429, 502, 503)

        val kindOptions = mapOf(
            "menu" to "A recording that welcomes the caller, offers options, or says which key to press",
            "hold" to "A recording that asks the caller to wait, says agents are busy, or plays an advert or announcement",
            "human" to "A live person speaking to the caller, such as an agent greeting them, giving a name or asking a question",
            PRIVATE to "The caller is asked to enter or say an OTP, PIN, CVV, password, card number or account number",
            "ending" to "The call is about to end, such as a goodbye or a message to call back later",
        )
        val mentionOptions = mapOf(
            GIVE_NOW to "To give their own OTP, PIN, CVV, password, card number or account number now, by typing or saying it",
            KEEP_SECRET to "Never to share it with anyone, or that staff never ask for it",
            "menu_option" to "Which key to press for a service, such as changing a PIN or reporting a missing OTP",
        )
        val kindsById = mapOf(
            "menu" to LineKind.MENU,
            "hold" to LineKind.HOLD,
            "human" to LineKind.HUMAN,
            PRIVATE to LineKind.PRIVATE_DETAILS,
            "ending" to LineKind.ENDING,
        )

        val DtmfKey.spoken: String
            get() = when (this) {
                DtmfKey.STAR -> "star"
                DtmfKey.HASH -> "hash"
                else -> char.toString()
            }
        val DtmfKey.id: String get() = "press_$spoken"
        val optionsById: Map<String, KeyOption> =
            DtmfKey.entries.associate { it.id to KeyOption.Press(it) } + mapOf(WAIT to KeyOption.Wait, NONE to KeyOption.NoneFit)
    }
}
