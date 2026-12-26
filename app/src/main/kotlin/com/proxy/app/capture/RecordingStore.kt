package com.proxy.app.capture

import android.content.Context
import com.proxy.core.CaptureReport
import com.proxy.core.Wav
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

data class Recording(val wav: File, val durationMillis: Long, val report: String?)

/** Milestone 0 only. Later builds never write call audio to storage. */
class RecordingStore(context: Context) {
    private val folder = File(context.getExternalFilesDir(null) ?: context.filesDir, "recordings")

    fun newFile(): File {
        folder.mkdirs()
        return File(folder, "call-${LocalDateTime.now().format(timestamp)}.wav")
    }

    fun saveReport(wav: File, report: CaptureReport) = reportFile(wav).writeText(report.toText())

    fun list(): List<Recording> = folder.listFiles { file -> file.extension == "wav" }.orEmpty()
        .filter { it.length() > Wav.HEADER_BYTES }
        .sortedByDescending { it.name }
        .map { Recording(it, Wav.durationMillis(it), reportFile(it).takeIf(File::exists)?.readText()) }

    fun delete(recording: Recording) {
        recording.wav.delete()
        reportFile(recording.wav).delete()
    }

    private fun reportFile(wav: File) = File(wav.path.removeSuffix(".wav") + ".txt")

    private companion object {
        val timestamp: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")
    }
}
