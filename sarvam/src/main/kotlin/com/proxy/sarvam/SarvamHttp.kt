package com.proxy.sarvam

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

internal const val API_KEY_HEADER = "api-subscription-key"

internal val sarvamHttp: OkHttpClient = OkHttpClient.Builder().readTimeout(60, TimeUnit.SECONDS).build()

internal class Reply(val httpStatus: Int, val body: String) {
    /** @throws IOException with a message for the user when Sarvam refused the request. */
    fun orThrow(): String = if (httpStatus in 200..299) body else throw IOException(explainFailure(httpStatus, body))
}

internal suspend fun postJson(url: String, apiKey: String, body: JsonObject): Reply = withContext(Dispatchers.IO) {
    val request = Request.Builder()
        .url(url)
        .header(API_KEY_HEADER, apiKey)
        .post(body.toString().toRequestBody("application/json".toMediaType()))
        .build()
    sarvamHttp.newCall(request).execute().use { Reply(it.code, it.body.string()) }
}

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
