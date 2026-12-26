package com.proxy.sarvam

import java.io.IOException
import kotlinx.serialization.json.JsonObject

/** Returns a message for the user when Sarvam does not accept [apiKey]. Uses no credits, because the request is empty. */
suspend fun checkApiKey(apiKey: String, endpoint: String = "https://api.sarvam.ai/v2/systemone"): String? = try {
    val reply = postJson(endpoint, apiKey, JsonObject(emptyMap()))
    if (reply.httpStatus == 400 || reply.httpStatus == 422) null else explainFailure(reply.httpStatus, reply.body)
} catch (e: IOException) {
    "Could not reach Sarvam: ${e.message}"
}
