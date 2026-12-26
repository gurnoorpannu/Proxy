package com.proxy.sarvam

import com.proxy.core.DtmfKey
import com.proxy.core.agent.KeyOption
import com.proxy.core.agent.LineKind
import com.proxy.core.agent.Question
import com.proxy.core.agent.SpokenText
import com.proxy.core.agent.Verdict
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/** Asks Sarvam Prism what was heard and which key fits. https://docs.sarvam.ai/api-reference/decisions/systemone */
class PrismJudge(
    private val apiKey: String,
    private val endpoint: String = "https://api.sarvam.ai/v2/systemone",
    private val retryDelayMillis: Long = 500,
) {
    /** @throws IOException with a message for the user when Prism cannot answer. */
    suspend fun judge(question: Question): Verdict = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(endpoint)
            .header(API_KEY_HEADER, apiKey)
            .post(requestBody(question).toString().toRequestBody("application/json".toMediaType()))
            .build()
        repeat(MAX_RETRIES) { attempt ->
            sarvamHttp.newCall(request).execute().use {
                if (it.code !in retryable) return@withContext read(it.code, it.body.string())
            }
            delay(retryDelayMillis shl attempt)
        }
        sarvamHttp.newCall(request).execute().use { read(it.code, it.body.string()) }
    }

    private fun requestBody(question: Question): JsonObject = buildJsonObject {
        put("model", "sarvam-prism")
        putJsonObject("state") {
            put("caller_wants", question.goal.request)
            put("caller_prefers_language", question.goal.language)
            putJsonArray("heard_before") { question.lines.dropLast(1).forEach { add(it) } }
            put("latest_line", question.lines.last())
            if (question.keys.isNotEmpty()) put("options_so_far", SpokenText.menuRows(question.lines))
        }
        putJsonObject("questions") {
            choice(KIND, "An automated caller is on a customer care phone line. What is latest_line?", kindOptions)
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
            }
        }
    }

    private fun JsonObjectBuilder.choice(id: String, instructions: String, options: Map<String, String>) =
        putJsonObject(id) {
            put("type", "choice")
            put("instructions", instructions)
            putJsonObject("criteria") { options.forEach { (option, meaning) -> put(option, meaning) } }
        }

    private fun read(httpStatus: Int, body: String): Verdict {
        if (httpStatus !in 200..299) throw IOException(explainFailure(httpStatus, body))
        val answers = parseObject(body)?.get("answers") as? JsonObject
        val kinds = answers.probabilities(KIND).mapNotNull { (id, chance) -> kindsById[id]?.let { it to chance } }.toMap()
        if (kinds.isEmpty()) throw IOException("Sarvam Prism sent a reply Proxy could not read.")
        val keys = answers.probabilities(KEY).mapNotNull { (id, chance) -> optionsById[id]?.let { it to chance } }.toMap()
        return Verdict(kinds, keys)
    }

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
        const val WAIT = "wait"
        const val NONE = "none_fit"
        val retryable = setOf(429, 502, 503)

        val kindOptions = mapOf(
            "menu" to "A recording that welcomes the caller, offers options, or says which key to press",
            "hold" to "A recording that asks the caller to wait, says agents are busy, or plays an advert or announcement",
            "human" to "A live person speaking to the caller, such as an agent greeting them, giving a name or asking a question",
            "private_details" to "The caller is asked to enter or say an OTP, PIN, CVV, password, card number or account number",
            "ending" to "The call is about to end, such as a goodbye or a message to call back later",
        )
        val kindsById = mapOf(
            "menu" to LineKind.MENU,
            "hold" to LineKind.HOLD,
            "human" to LineKind.HUMAN,
            "private_details" to LineKind.PRIVATE_DETAILS,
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
