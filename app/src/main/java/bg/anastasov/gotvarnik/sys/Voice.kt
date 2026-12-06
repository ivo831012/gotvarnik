package bg.anastasov.gotvarnik.sys

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

enum class Cmd { NEXT, PREV, REPEAT, TIMER, STOP }

/** Гласови команди: слуша постоянно, докато е включено, и разпознава няколко думи на български. */
class VoiceCommands(private val ctx: Context, private val onCmd: (Cmd) -> Unit, private val onState: (Boolean) -> Unit = {}) {
    private val main = Handler(Looper.getMainLooper())
    private var sr: SpeechRecognizer? = null
    private var active = false
    private var paused = false
    private val audio = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var muted = false

    val available: Boolean get() = SpeechRecognizer.isRecognitionAvailable(ctx)

    companion object {
        fun parse(text: String): Cmd? {
            val t = text.lowercase()
            return when {
                listOf("следващ", "напред", "нататък", "давай", "продължи", "next").any { t.contains(it) } -> Cmd.NEXT
                listOf("назад", "предиш", "върни").any { t.contains(it) } -> Cmd.PREV
                listOf("повтор", "отново", "още веднъж", "още един път").any { t.contains(it) } -> Cmd.REPEAT
                listOf("таймер", "засечи", "засичай", "пусни време").any { t.contains(it) } -> Cmd.TIMER
                listOf("стоп", "спри", "тихо", "млъкни").any { t.contains(it) } -> Cmd.STOP
                else -> null
            }
        }
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) { onState(true) }
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {}
        override fun onPartialResults(partial: Bundle?) {}
        override fun onEvent(eventType: Int, params: Bundle?) {}
        override fun onResults(results: Bundle?) {
            val list = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
            list.firstNotNullOfOrNull { parse(it) }?.let { onCmd(it) }
            again(250)
        }
        override fun onError(error: Int) {
            when (error) {
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> { stop(); return }
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> again(1200)
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER -> again(3000)
                else -> again(300)
            }
        }
    }

    private fun intent() = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bg-BG")
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "bg-BG")
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
        putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, ctx.packageName)
        putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
    }

    private fun listen() {
        if (!active || paused) return
        runCatching {
            if (sr == null) sr = SpeechRecognizer.createSpeechRecognizer(ctx).also { it.setRecognitionListener(listener) }
            sr?.startListening(intent())
        }.onFailure { again(1500) }
    }

    private fun again(ms: Long) {
        main.removeCallbacksAndMessages(null)
        if (active && !paused) main.postDelayed({ runCatching { sr?.cancel() }; listen() }, ms)
    }

    /** Без писукане при всяко ново слушане. */
    private fun mute(on: Boolean) {
        if (on == muted) return
        runCatching {
            val dir = if (on) AudioManager.ADJUST_MUTE else AudioManager.ADJUST_UNMUTE
            audio.adjustStreamVolume(AudioManager.STREAM_NOTIFICATION, dir, 0)
            audio.adjustStreamVolume(AudioManager.STREAM_SYSTEM, dir, 0)
        }
        muted = on
    }

    fun start() {
        if (active) return
        active = true; paused = false
        mute(true)
        listen()
    }

    /** Докато говори гласът при готвене – не слушаме, за да не чуем сами себе си. */
    fun pause(p: Boolean) {
        if (!active || paused == p) return
        paused = p
        if (p) { main.removeCallbacksAndMessages(null); runCatching { sr?.cancel() } } else again(200)
    }

    fun stop() {
        active = false
        main.removeCallbacksAndMessages(null)
        runCatching { sr?.cancel(); sr?.destroy() }
        sr = null
        mute(false)
        onState(false)
    }
}
