package bg.anastasov.gotvarnik.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.Manifest
import android.content.Context
import android.os.Build
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import bg.anastasov.gotvarnik.data.Classify
import bg.anastasov.gotvarnik.data.Recipe
import bg.anastasov.gotvarnik.sys.Cmd
import bg.anastasov.gotvarnik.sys.Timers
import bg.anastasov.gotvarnik.sys.VoiceCommands
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

/** Готвене стъпка по стъпка: едър текст, плъзгане, екранът не заспива. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CookScreen(m: AppModel, r: Recipe) {
    val c = LocalColors.current
    val view = LocalView.current
    val keep = m.settings.keepScreenOn
    DisposableEffect(keep) {
        val old = view.keepScreenOn
        if (keep) view.keepScreenOn = true
        onDispose { view.keepScreenOn = old }
    }
    val n = r.steps.size
    val pager = rememberPagerState { n + 1 }
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val voiceOn = m.settings.voice

    // известия за таймерите (Android 13+)
    val notifPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    fun startTimer(label: String, sec: Int) {
        if (Build.VERSION.SDK_INT >= 33 && !Timers.canNotify(ctx)) notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
        m.startTimer(label, sec)
    }

    // часовник за обратното броене
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(m.timers.isNotEmpty()) {
        while (m.timers.isNotEmpty()) { now = System.currentTimeMillis(); m.pruneTimers(); delay(500) }
    }

    // глас
    val tts = rememberTts(ctx) { ok -> if (!ok && m.settings.voice) m.showToast("Няма български глас – Настройки на телефона → Синтезиране на говор") }
    tts.kalina = { m.settings.let { st -> if (st.kalina && st.azureKey.isNotBlank()) st.azureKey to st.azureRegion else null } }
    tts.onKalinaError = { m.showToast(it) }
    fun stepSay(p: Int) = if (p < n) "Стъпка ${p + 1}. " + listOf(r.steps[p].title, r.steps[p].text).filter { it.isNotBlank() }.joinToString(". ") else "Готово. Добър апетит!"
    LaunchedEffect(pager.currentPage, voiceOn) {
        if (!voiceOn) { tts.stop(); return@LaunchedEffect }
        delay(350)
        val p = pager.currentPage
        tts.speak(stepSay(p))
        if (p + 1 <= n) tts.prefetch(stepSay(p + 1))
    }

    // гласови команди: „следваща“, „назад“, „повтори“, „таймер“, „стоп“
    var hearing by remember { mutableStateOf(false) }
    var heard by remember { mutableStateOf("") }
    val sayStep = { p: Int ->
        tts.speak(if (p < n) "Стъпка ${p + 1}. " + listOf(r.steps[p].title, r.steps[p].text).filter { it.isNotBlank() }.joinToString(". ") else "Готово. Добър апетит!")
    }
    val onCmd by rememberUpdatedState { cmd: Cmd ->
        val p = pager.currentPage
        when (cmd) {
            Cmd.NEXT -> if (p < n) scope.launch { pager.animateScrollToPage(p + 1) }
            Cmd.PREV -> if (p > 0) scope.launch { pager.animateScrollToPage(p - 1) }
            Cmd.REPEAT -> sayStep(p)
            Cmd.STOP -> tts.stop()
            Cmd.TIMER -> {
                val sec = if (p < n) Classify.timerSeconds(r.steps[p].title + " " + r.steps[p].text) else null
                if (sec != null) { startTimer("Стъпка ${p + 1}" + (if (r.steps[p].title.isNotEmpty()) " · ${r.steps[p].title}" else ""), sec); tts.speak("Таймер ${fmtDur(sec).replace("мин", "минути").replace("ч", "часа")}") }
                else tts.speak("В тази стъпка няма време.")
            }
        }
        Unit
    }
    val voiceCmds = remember { VoiceCommands(ctx, { c2 -> onCmd(c2) }, { hearing = it }, { heard = it }) }
    val micPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) m.updateSettings { it.copy(listen = true) } else m.showToast("Без микрофон гласовите команди не работят")
    }
    val listenOn = m.settings.listen
    DisposableEffect(listenOn) {
        val granted = ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (listenOn && granted) voiceCmds.start()
        onDispose { voiceCmds.stop() }
    }
    // докато гласът говори, не слушаме
    DisposableEffect(tts) {
        tts.onSpeaking = { sp -> voiceCmds.pause(sp) }
        onDispose { tts.onSpeaking = {} }
    }
    fun toggleListen() {
        if (listenOn) { m.updateSettings { it.copy(listen = false) }; return }
        if (!voiceCmds.available) { m.showToast("На телефона няма разпознаване на говор"); return }
        if (ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) micPerm.launch(Manifest.permission.RECORD_AUDIO)
        else { m.updateSettings { it.copy(listen = true) }; m.showToast("Кажи „следваща“, „назад“, „повтори“ или „таймер“") }
    }

    // в края: отбелязваме, че е сготвено
    LaunchedEffect(pager.currentPage) { if (pager.currentPage == n && n > 0) m.markCooked(r.id) }

    Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundIconButton(Ic.close, { m.back() }, c.surfaceSoft, c.ink)
            Txt(
                if (pager.currentPage < n) "Стъпка ${pager.currentPage + 1} от $n" else "Готово",
                T.labelBold, c.inkMuted, Modifier.weight(1f), align = TextAlign.Center,
            )
            RoundIconButton(if (voiceOn) Ic.volume else Ic.volumeOff, { m.updateSettings { it.copy(voice = !it.voice) }; if (voiceOn) tts.stop() },
                if (voiceOn) c.primary else c.surfaceSoft, if (voiceOn) c.onPrimary else c.ink)
            Spacer(Modifier.width(8.dp))
            Box {
                RoundIconButton(if (listenOn) Ic.mic else Ic.micOff, { toggleListen() },
                    if (listenOn) c.primary else c.surfaceSoft, if (listenOn) c.onPrimary else c.ink)
                if (listenOn && hearing) Box(Modifier.align(Alignment.TopEnd).size(10.dp).clip(androidx.compose.foundation.shape.CircleShape).background(c.success))
            }
        }
        if (listenOn) {
            Txt("Кажи: „следваща“ · „назад“ · „повтори“ · „таймер“", T.caption, c.inkMuted, Modifier.fillMaxWidth().padding(top = 6.dp), align = TextAlign.Center)
            if (heard.isNotEmpty()) Txt(heard, T.caption, if (hearing) c.success else c.ink, Modifier.fillMaxWidth().padding(top = 2.dp), align = TextAlign.Center, maxLines = 2)
        }
        // работещи таймери
        if (m.timers.isNotEmpty()) {
            Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                m.timers.forEach { t ->
                    val left = ((t.endAt - now) / 1000).toInt().coerceAtLeast(0)
                    Row(
                        Modifier.fillMaxWidth().clip(Pill).background(c.accent).padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Ic.timer, c.onAccent, 18.dp)
                        Txt(t.label, T.labelBold, c.onAccent, Modifier.weight(1f), maxLines = 1)
                        Txt("%d:%02d".format(left / 60, left % 60), T.heading, c.onAccent)
                        RoundIconButton(Ic.close, { m.stopTimer(t.id) }, c.onAccent.copy(alpha = 0.15f), c.onAccent, size = 32.dp)
                    }
                }
            }
        }
        if (n > 0) Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(n) { i ->
                val col by animateColorAsState(if (i <= pager.currentPage) c.primary else c.line, label = "seg")
                Box(Modifier.weight(1f).height(6.dp).clip(Pill).background(col))
            }
        }
        HorizontalPager(pager, Modifier.weight(1f)) { p ->
            if (p < n) {
                val st = r.steps[p]
                val needs = r.realIngredients.filter { ing ->
                    val stem = ing.name.lowercase().split(' ', ',').firstOrNull { it.length >= 3 }?.let { w -> w.take(maxOf(4, w.length - 2)) } ?: return@filter false
                    (st.title + " " + st.text).lowercase().contains(stem)
                }
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
                    Spacer(Modifier.height(16.dp))
                    Box(Modifier.size(64.dp).clip(R22).background(c.primary), contentAlignment = Alignment.Center) {
                        Txt("${p + 1}", T.display, c.onPrimary)
                    }
                    Spacer(Modifier.height(22.dp))
                    if (st.title.isNotEmpty()) {
                        Txt(st.title, T.display.copy(fontSize = 28.sp, lineHeight = 34.sp), c.ink)
                        Spacer(Modifier.height(14.dp))
                    }
                    Txt(st.text, T.body.copy(fontSize = 21.sp, lineHeight = 31.sp), if (st.title.isEmpty()) c.ink else c.ink.copy(alpha = 0.85f))
                    val sec = Classify.timerSeconds(st.title + " " + st.text)
                    if (sec != null) {
                        Spacer(Modifier.height(18.dp))
                        PillButton(
                            "Таймер · ${fmtDur(sec)}", { startTimer("Стъпка ${p + 1}" + (if (st.title.isNotEmpty()) " · ${st.title}" else ""), sec) },
                            kind = BtnKind.Soft, icon = Ic.timer,
                        )
                    }
                    if (needs.isNotEmpty()) {
                        Spacer(Modifier.height(24.dp))
                        Column(Modifier.fillMaxWidth().card(c).padding(16.dp)) {
                            Txt("ТРЯБВА ТИ", T.kicker, c.inkMuted)
                            Spacer(Modifier.height(10.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                needs.forEach { ing ->
                                    Box(Modifier.clip(Pill).background(c.surfaceSoft).padding(horizontal = 12.dp, vertical = 8.dp)) {
                                        Txt(if (ing.qty.isNotEmpty()) "${ing.name} · ${ing.qty.substringBefore('(').trim()}" else ing.name, T.label, c.ink)
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }
            } else {
                var note by rememberSaveable(r.id) { mutableStateOf(m.u(r.id).note) }
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    Box(Modifier.size(88.dp).clip(R28).background(c.primary), contentAlignment = Alignment.Center) { Icon(Ic.check, c.onPrimary, 44.dp) }
                    Spacer(Modifier.height(18.dp))
                    Txt("Добър апетит!", T.display, c.ink, align = TextAlign.Center)
                    Spacer(Modifier.height(6.dp))
                    Txt(r.title, T.body, c.inkMuted, align = TextAlign.Center)
                    Spacer(Modifier.height(24.dp))
                    Column(Modifier.fillMaxWidth().card(c).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Txt("Как стана?", T.heading, c.ink)
                        Stars(m.u(r.id).rating, 36.dp) { m.setRating(r.id, it) }
                        Box(Modifier.fillMaxWidth().clip(R14).background(c.surfaceSoft).padding(14.dp)) {
                            if (note.isEmpty()) Txt("Бележка за следващия път (напр. „по-малко сол“)", T.body, c.inkMuted)
                            BasicTextField(note, { note = it }, textStyle = T.body.copy(color = c.ink), cursorBrush = SolidColor(c.primary), modifier = Modifier.fillMaxWidth())
                        }
                        if (note.trim() != m.u(r.id).note) PillButton("Запази бележката", { m.setNote(r.id, note); m.showToast("Бележката е запазена") }, kind = BtnKind.Soft, compact = true, icon = Ic.pencil)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton("Назад", { scope.launch { pager.animateScrollToPage((pager.currentPage - 1).coerceAtLeast(0)) } }, Modifier.weight(1f), kind = BtnKind.Ghost, enabled = pager.currentPage > 0)
            PillButton(
                when { pager.currentPage < n - 1 -> "Следваща стъпка"; pager.currentPage == n - 1 -> "Готово"; else -> "Затвори" },
                { if (pager.currentPage < n) scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } else m.back() },
                Modifier.weight(2f),
            )
        }
    }
}

/** Android TTS с български глас (женски, ако има избор). */
class Speaker(private val ctx: Context, onReady: (Boolean) -> Unit) {
    private var ready = false
    private lateinit var tts: TextToSpeech
    private val main = android.os.Handler(android.os.Looper.getMainLooper())
    var onSpeaking: (Boolean) -> Unit = {}
    /** Ключ и регион за Калина, или null – тогава чете гласът на телефона. */
    var kalina: () -> Pair<String, String>? = { null }
    var onKalinaError: (String) -> Unit = {}
    private val io = java.util.concurrent.Executors.newSingleThreadExecutor()
    private var player: android.media.MediaPlayer? = null
    private var gen = 0
    private var kalinaFailedAt = 0L
    private var lastError = ""

    init { tts = TextToSpeech(ctx.applicationContext) { st -> onInit(st, onReady) } }
    private fun onInit(st: Int, onReady: (Boolean) -> Unit) {
        if (st == TextToSpeech.SUCCESS) {
            val bg = Locale("bg", "BG")
            val ok = tts.setLanguage(bg) >= TextToSpeech.LANG_AVAILABLE
            runCatching {
                val voices: List<Voice> = tts.voices.orEmpty().filter { it.locale.language == "bg" && !it.features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) }
                (voices.firstOrNull { it.name.contains("female", true) } ?: voices.firstOrNull { !it.isNetworkConnectionRequired } ?: voices.firstOrNull())?.let { tts.voice = it }
            }
            tts.setSpeechRate(0.95f)
            tts.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
                override fun onStart(id: String?) { main.post { onSpeaking(true) } }
                override fun onDone(id: String?) { main.post { onSpeaking(false) } }
                @Deprecated("") override fun onError(id: String?) { main.post { onSpeaking(false) } }
                override fun onStop(id: String?, interrupted: Boolean) { main.post { onSpeaking(false) } }
            })
            ready = ok
            onReady(ok || kalina() != null)
            pending?.let { if (ok) speakTts(it) }; pending = null
        } else onReady(kalina() != null)
    }
    private var pending: String? = null

    fun speak(t: String) {
        val k = kalina()
        if (k != null && System.currentTimeMillis() - kalinaFailedAt > 60_000) speakKalina(t, k) else speakTts(t)
    }

    private fun speakTts(t: String) {
        stopPlayer()
        if (ready) tts.speak(t, TextToSpeech.QUEUE_FLUSH, null, "step") else pending = t
    }

    private fun speakKalina(t: String, k: Pair<String, String>) {
        val g = ++gen
        stopPlayer(); runCatching { tts.stop() }
        io.execute {
            val r = runCatching { bg.anastasov.gotvarnik.sys.Kalina.file(ctx, k.first, k.second, t) }
            main.post {
                if (g != gen) return@post
                r.onSuccess { play(it, t, g) }.onFailure { e ->
                    kalinaFailedAt = System.currentTimeMillis()
                    val msg = if (e is java.io.IOException) "Няма интернет за Калина – чете гласът на телефона" else (e.message ?: "Калина не отговаря")
                    if (msg != lastError) { lastError = msg; onKalinaError(msg) }
                    speakTts(t)
                }
            }
        }
    }

    private fun play(f: java.io.File, t: String, g: Int) {
        val mp = android.media.MediaPlayer()
        runCatching {
            mp.setAudioAttributes(
                android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH).build(),
            )
            mp.setDataSource(f.path)
            mp.setOnCompletionListener { p -> if (player === p) { player = null; p.release() }; if (g == gen) onSpeaking(false) }
            mp.prepare()
            player = mp
            onSpeaking(true)
            mp.start()
        }.onFailure { mp.release(); f.delete(); speakTts(t) }
    }

    /** Изтегля следващата стъпка предварително, за да няма пауза. */
    fun prefetch(t: String) {
        val k = kalina() ?: return
        if (System.currentTimeMillis() - kalinaFailedAt < 60_000) return
        io.execute { runCatching { bg.anastasov.gotvarnik.sys.Kalina.file(ctx, k.first, k.second, t) } }
    }

    private fun stopPlayer() { player?.let { runCatching { it.stop() }; it.release() }; player = null }

    fun stop() { gen++; pending = null; stopPlayer(); runCatching { tts.stop() }; onSpeaking(false) }
    fun shutdown() { gen++; stopPlayer(); io.shutdownNow(); runCatching { tts.stop(); tts.shutdown() } }
}

@Composable
fun rememberTts(ctx: Context, onReady: (Boolean) -> Unit): Speaker {
    val sp = remember { Speaker(ctx, onReady) }
    DisposableEffect(Unit) { onDispose { sp.shutdown() } }
    return sp
}
