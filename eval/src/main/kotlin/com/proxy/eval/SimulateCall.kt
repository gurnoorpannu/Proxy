package com.proxy.eval

import com.proxy.core.DtmfKey
import com.proxy.core.Pcm
import com.proxy.core.agent.CallAgent
import com.proxy.core.agent.Goal
import com.proxy.core.agent.Phone
import com.proxy.core.agent.PhoneStatus
import com.proxy.core.agent.Reason
import com.proxy.core.agent.SpeechEvent
import com.proxy.core.clock
import com.proxy.sarvam.LiveSaaras
import com.proxy.sarvam.PrismJudge
import com.proxy.sarvam.TranscriptLanguage
import java.io.File
import javax.sound.sampled.AudioSystem
import kotlin.system.exitProcess
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

/** A SIMULATION. Arguments: WAV file, request, language. Live transcription costs about half a rupee a minute. */
fun main(args: Array<String>): Unit = runBlocking {
    val (path, request, language) = args
    val apiKey = System.getenv("SARVAM_API_KEY").orEmpty().ifEmpty { error("Add sarvam.api.key to local.properties") }
    val audio = AudioSystem.getAudioInputStream(File(path)).use {
        require(it.format.sampleRate.toInt() == Pcm.SAMPLE_RATE && it.format.channels == 1) { "Use a 16 kHz mono WAV file." }
        it.readAllBytes()
    }
    val started = System.nanoTime()
    val now = { (System.nanoTime() - started) / 1_000_000 }
    val phone = object : Phone {
        override val status = MutableStateFlow(PhoneStatus.CONNECTED)
        override fun prepareToListen() = Unit
        override fun press(key: DtmfKey) = println("${clock(now())}  >>> KEY ${key.char}")
        override fun personAnswered() = println("${clock(now())}  >>> PERSON")
        override fun needsUser(reason: Reason) = println("${clock(now())}  >>> ASKS USER")
    }
    val prism = PrismJudge(apiKey)
    val saaras = LiveSaaras(apiKey, TranscriptLanguage.ORIGINAL)
    val agent = CallAgent(
        goal = Goal(request, languageNamed(language)),
        phone = phone,
        listen = {
            saaras.transcribe(
                flow {
                    val chunk = Pcm.BYTES_PER_SECOND / 10
                    for (start in audio.indices step chunk) {
                        emit(audio.copyOfRange(start, minOf(start + chunk, audio.size)))
                        delay(start / chunk * 100L + 100 - now())
                    }
                    delay(4_000)
                    phone.status.value = PhoneStatus.ENDED
                },
            ).onEach { if (it !is SpeechEvent.Final) println("${clock(now())}      . $it") }
        },
        judge = { question ->
            prism.judge(question).also { println("${clock(now())}      ${it.kind} ${it.chanceOf(it.kind)}, best key ${it.bestKey}") }
        },
        clock = now,
    )
    println("SIMULATION, not a real call")
    val printing = launch {
        var shown = 0
        var state = agent.view.value.session.state
        agent.view.collect { view ->
            view.session.log.drop(shown).forEach { println("${clock(it.atMillis)}  ${it.note}") }
            shown = view.session.log.size
            if (view.session.state != state) println("${clock(now())}  [${view.session.state}]")
            state = view.session.state
        }
    }
    launch {
        // Listening stops when a person answers, so end the simulated call there too.
        agent.view.first { it.session.state.name == "HUMAN" }
        delay(500)
        phone.status.value = PhoneStatus.ENDED
    }.also { ending ->
        agent.run()
        ending.cancel()
    }
    delay(100)
    printing.cancel()
    exitProcess(0) // The network library keeps threads alive for a minute.
}
