package com.proxy.sarvam

sealed interface Transcription {
    data class Success(val text: String, val languageCode: String?) : Transcription
    data class Failure(val message: String) : Transcription

    companion object {
        /** Parses the body of Sarvam's POST /speech-to-text. */
        fun parse(httpStatus: Int, body: String): Transcription {
            if (httpStatus !in 200..299) return Failure(explainFailure(httpStatus, body))
            val json = parseObject(body)
            val text = json.string("transcript") ?: return Failure("Sarvam sent a reply without a transcript.")
            return Success(text, json.string("language_code"))
        }
    }
}
