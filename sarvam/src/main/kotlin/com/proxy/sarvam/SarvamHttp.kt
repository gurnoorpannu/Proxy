package com.proxy.sarvam

import java.util.concurrent.TimeUnit
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.OkHttpClient

internal const val API_KEY_HEADER = "api-subscription-key"

internal val sarvamHttp: OkHttpClient = OkHttpClient.Builder().readTimeout(60, TimeUnit.SECONDS).build()

internal fun parseObject(body: String): JsonObject? = try {
    Json.parseToJsonElement(body) as? JsonObject
} catch (_: SerializationException) {
    null
}

internal fun JsonObject?.string(key: String): String? = (this?.get(key) as? JsonPrimitive)?.contentOrNull

/** Turns a failed Sarvam reply into a sentence for the user. */
internal fun explainFailure(httpStatus: Int, body: String): String {
    val json = parseObject(body)
    val detail = (json?.get("error") as? JsonObject).string("message") ?: json.string("detail")
    val reason = when (httpStatus) {
        402 -> "Your Sarvam credits are used up."
        401, 403 -> "Sarvam rejected the API key."
        429 -> "Too many requests to Sarvam. Wait a little and try again."
        in 500..599 -> "Sarvam is having trouble (HTTP $httpStatus). Try again."
        else -> "Sarvam refused the request (HTTP $httpStatus)."
    }
    return listOfNotNull(reason, detail).joinToString(" ")
}
