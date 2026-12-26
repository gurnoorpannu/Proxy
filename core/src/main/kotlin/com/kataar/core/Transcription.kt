package com.kataar.core

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

sealed interface Transcription {
    data class Success(val text: String, val languageCode: String?) : Transcription
    data class Failure(val message: String) : Transcription

    companion object {
        /** Parses the body of Sarvam's POST /speech-to-text. */
        fun parse(httpStatus: Int, body: String): Transcription {
            val json = try {
                Json.parseToJsonElement(body) as? JsonObject
            } catch (_: SerializationException) {
                null
            }
            if (httpStatus in 200..299) {
                val text = json.string("transcript")
                    ?: return Failure("Sarvam sent a reply without a transcript.")
                return Success(text, json.string("language_code"))
            }
            val detail = (json?.get("error") as? JsonObject).string("message") ?: json.string("detail")
            return Failure(listOfNotNull(explain(httpStatus), detail).joinToString(" "))
        }

        private fun explain(httpStatus: Int): String = when (httpStatus) {
            402 -> "Your Sarvam credits are used up."
            403 -> "Sarvam rejected the API key."
            429 -> "Too many requests to Sarvam. Wait a little and try again."
            in 500..599 -> "Sarvam is having trouble (HTTP $httpStatus). Try again."
            else -> "Sarvam refused the request (HTTP $httpStatus)."
        }

        private fun JsonObject?.string(key: String): String? =
            (this?.get(key) as? JsonPrimitive)?.contentOrNull
    }
}
