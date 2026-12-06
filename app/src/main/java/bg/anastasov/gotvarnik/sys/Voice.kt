package bg.anastasov.gotvarnik.sys

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognitionService
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

enum class Cmd { NEXT, PREV, REPEAT, TIMER, STOP }

/**
 * Гласови команди: слуша постоянно, докато е включено, и разпознава няколко думи на български.
 * Изрично ползва разпознаването на Google, защото вграденото на някои телефони (Xiaomi и др.) не знае български.
 */
class VoiceCommands(
    private val ctx: Context,
    private val onCmd: (Cmd) -> Unit,
    private val onState: (Boolean) -> Unit = {},
    private val onStatus: (String) -> Unit = {},
) {
    private val main = Handler(Looper.getMainLooper())
    private var sr: SpeechRecognizer? = null
    private var active = false
    private var paused = false
    private var fired = false
    private var fails = 0
    private val audio = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var muted = false

    val available: Boolean get() = SpeechRecognizer.isRecognitionAvailable(ctx) || service() != null

    companion object {
        fun parse(text: String): Cmd? {
            val t = text.lowercase()
            return when {
                listOf("следващ", "напред", "нататък", "давай", "продължи", "друга", "next").any { t.contains(it) } -> Cmd.NEXT
                listOf("назад", "предиш", "върни").any { t.contains(it) } -> Cmd.PREV
                listOf("повтор", "отново", "още веднъж", "още един път", "какво каза").any { t.contains(it) } -> Cmd.REPEAT
                listOf("таймер", "засечи", "засичай", "пусни време", "часовник").any { t.contains(it) } -> Cmd.TIMER
                listOf("стоп", "спри", "тихо", "млъкни").any { t.contains(it) } -> Cmd.STOP
                else -> null
            }
        }
    }

    /** Услугата на Google за разпознаване, ако я има. */
    private fun service(): ComponentName? = runCatching {
        val list = ctx.packageManager.queryIntentServices(Intent(RecognitionService.SERVICE_INTERFACE), 0)
        val google = list.firstOrNull { it.serviceInfo.packageName == "com.google.android.googlequicksearchbox" }
            ?: list.firstOrNull { it.serviceInfo.packageName.startsWith("com.google.") }
        google?.serviceInfo?.let { ComponentName(it.packageName, it.name) }
    }.getOrNull()

    private fun hit(list: List<String>): Boolean {
        if (fired) return true
        val c = list.firstNotNullOfOrNull { parse(it) } ?: return false
        fired = true
        onCmd(c)
        return true
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) { fails = 0; onState(true); onStatus("Слушам…") }
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() { onState(false) }
        override fun onPartialResults(partial: Bundle?) {
            val list = partial?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty().filter { it.isNotBlank() }
            if (list.isNotEmpty()) { onStatus("Чух: „${list.first()}“"); hit(list) }
        }
        override fun onEvent(eventType: Int, params: Bundle?) {}
        override fun onResults(results: Bundle?) {
            val list = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty().filter { it.isNotBlank() }
            if (list.isNotEmpty()) onStatus(if (hit(list)) "Чух: „${list.first()}“" else "Чух: „${list.first()}“ – не е команда")
            again(300)
        }
        override fun onError(error: Int) {
            onState(false)
            when (error) {
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> { onStatus("Няма разрешение за микрофона"); stop(); return }
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> again(200)
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> { reset(); again(1200) }
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER -> {
                    onStatus("Няма връзка с разпознаването – пробвам пак"); again(3000)
                }
                12, 13 -> { // езикът не се поддържа / не е наличен
                    onStatus("Разпознаването не поддържа български. Инсталирай приложението Google."); again(8000)
                }
                else -> {
                    fails++
                    if (fails >= 5) onStatus("Разпознаването не тръгва (грешка $error). Провери приложението Google.")
                    reset(); again(if (fails > 3) 3000 else 600)
                }
            }
        }
    }

    private fun intent() = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bg-BG")
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "bg-BG")
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, ctx.packageName)
    }

    private fun create(): SpeechRecognizer {
        val svc = service()
        val r = if (svc != null) SpeechRecognizer.createSpeechRecognizer(ctx, svc) else SpeechRecognizer.createSpeechRecognizer(ctx)
        r.setRecognitionListener(listener)
        return r
    }

    private fun reset() { runCatching { sr?.destroy() }; sr = null }

    private fun listen() {
        if (!active || paused) return
        fired = false
        runCatching {
            if (sr == null) sr = create()
            sr?.startListening(intent())
        }.onFailure { onStatus("Разпознаването не тръгва: ${it.message ?: it.javaClass.simpleName}"); reset(); again(2000) }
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
        active = true; paused = false; fails = 0
        mute(true)
        onStatus("Включвам микрофона…")
        listen()
    }

    /** Докато говори гласът при готвене – не слушаме, за да не чуем сами себе си. */
    fun pause(p: Boolean) {
        if (!active || paused == p) return
        paused = p
        if (p) { main.removeCallbacksAndMessages(null); runCatching { sr?.cancel() }; onState(false); onStatus("Говоря – после слушам") }
        else again(250)
    }

    fun stop() {
        active = false
        main.removeCallbacksAndMessages(null)
        reset()
        mute(false)
        onState(false)
    }
}
