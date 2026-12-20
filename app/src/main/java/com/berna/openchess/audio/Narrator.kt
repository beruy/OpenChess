package com.berna.openchess.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.berna.openchess.chess.SpokenMoves
import com.berna.openchess.data.Say
import com.berna.openchess.data.SpeechScript
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.resume

/**
 * The recorded Kokoro clips in assets/voice (made by tools/make_voice.py):
 * manifest.json maps clip keys ("text:…", "move:…", "num:…", "frag:…") to files.
 */
class VoiceLibrary(context: Context) {
    private val clips: Map<String, String> = try {
        val text = context.assets.open("voice/manifest.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        val o = JSONObject(text).getJSONObject("clips")
        o.keys().asSequence().associateWith { o.getString(it) }
    } catch (e: Exception) {
        emptyMap()
    }

    val isEmpty: Boolean get() = clips.isEmpty()

    /** The files for [items], or null if any part has no recording. */
    fun resolve(items: List<Say>): List<String>? {
        val out = ArrayList<String>()
        for (item in items) {
            when (item) {
                is Say.Text -> out.add(clips["text:" + item.text] ?: return null)
                is Say.Num -> out.add(clips["num:" + item.n] ?: return null)
                is Say.MoveSan -> {
                    val whole = clips["move:" + item.san]
                    if (whole != null) {
                        out.add(whole)
                    } else {
                        val parts = SpokenMoves.fragments(item.san) ?: return null
                        for (p in parts) out.add(clips["frag:$p"] ?: return null)
                    }
                }
            }
        }
        return out
    }
}

/**
 * Speaks lessons and moves. Recorded Kokoro clips are used when every part of a sentence
 * has one (a natural voice that works offline); otherwise the device's own
 * text-to-speech voice reads it.
 */
class Narrator(private val context: Context) : TextToSpeech.OnInitListener {
    enum class Status { STARTING, READY, UNAVAILABLE }

    private val library = VoiceLibrary(context)
    private val tts = TextToSpeech(context.applicationContext, this)
    private var ttsReady = false

    private val _status = MutableStateFlow(if (library.isEmpty) Status.STARTING else Status.READY)
    val status: StateFlow<Status> = _status.asStateFlow()

    private val _speaking = MutableStateFlow(false)
    val speaking: StateFlow<Boolean> = _speaking.asStateFlow()

    /** 1.0 is normal speed. */
    var rate: Float = 1f

    private val main = Handler(Looper.getMainLooper())
    private val loader = Executors.newSingleThreadExecutor()
    private val generation = AtomicInteger()
    private var players: List<MediaPlayer> = emptyList()
    private var onFinished: (() -> Unit)? = null

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            var r = tts.setLanguage(Locale.US)
            if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) r = tts.setLanguage(Locale.UK)
            ttsReady = r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED
            if (ttsReady) {
                tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) = ttsFinished(utteranceId)
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) = ttsFinished(utteranceId)
                    override fun onError(utteranceId: String?, errorCode: Int) = ttsFinished(utteranceId)
                    override fun onStop(utteranceId: String?, interrupted: Boolean) = ttsFinished(utteranceId)
                })
            }
        }
        if (library.isEmpty) _status.value = if (ttsReady) Status.READY else Status.UNAVAILABLE
    }

    val hasRecordings: Boolean get() = !library.isEmpty

    // ------------------------------------------------------------------ public API

    fun speak(text: String) {
        start(SpeechScript.text(text)) {}
    }

    /** Speaks [items], replacing whatever is being said. */
    fun speak(items: List<Say>) {
        start(items) {}
    }

    /** Speaks [items] and returns when they have been said or were stopped. */
    suspend fun speakAndWait(items: List<Say>) {
        suspendCancellableCoroutine { cont: CancellableContinuation<Unit> ->
            val gen = start(items) { if (cont.isActive) cont.resume(Unit) }
            cont.invokeOnCancellation { main.post { if (generation.get() == gen) stop() } }
        }
    }

    fun stop() {
        generation.incrementAndGet()
        releasePlayers()
        if (ttsReady) tts.stop()
        finish()
    }

    // ------------------------------------------------------------------ playback

    /** Starts speaking and returns the generation number of this utterance. */
    private fun start(items: List<Say>, done: () -> Unit): Int {
        stop()
        val gen = generation.get()
        if (items.isEmpty()) {
            done(); return gen
        }
        onFinished = done
        _speaking.value = true
        val files = library.resolve(items)
        val plain = SpeechScript.plain(items)
        if (files != null) playClips(files, plain, gen) else speakWithTts(plain, gen)
        return gen
    }

    private fun finish() {
        _speaking.value = false
        val f = onFinished
        onFinished = null
        f?.invoke()
    }

    private fun playClips(files: List<String>, fallbackText: String, gen: Int) {
        loader.execute {
            val list = ArrayList<MediaPlayer>()
            try {
                for (f in files) {
                    if (generation.get() != gen) break
                    val mp = MediaPlayer()
                    mp.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    list.add(mp)
                    context.assets.openFd("voice/$f").use { afd ->
                        mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    }
                    // Set before prepare(): after it, a non-zero speed would start playback at once.
                    if (rate != 1f) {
                        try {
                            mp.playbackParams = PlaybackParams().setSpeed(rate)
                        } catch (e: Exception) {
                        }
                    }
                    mp.prepare()
                }
            } catch (e: Exception) {
                list.forEach { it.release() }
                main.post { if (generation.get() == gen) speakWithTts(fallbackText, gen) }
                return@execute
            }
            main.post {
                if (generation.get() != gen || list.size != files.size) {
                    list.forEach { it.release() }
                    return@post
                }
                for (i in 0 until list.size - 1) list[i].setNextMediaPlayer(list[i + 1])
                for ((i, mp) in list.withIndex()) {
                    mp.setOnCompletionListener {
                        if (generation.get() != gen) return@setOnCompletionListener
                        if (i == list.size - 1) {
                            releasePlayers()
                            finish()
                        }
                    }
                }
                players = list
                list.first().start()
            }
        }
    }

    private fun speakWithTts(say: String, gen: Int) {
        if (!ttsReady || say.isBlank()) {
            finish(); return
        }
        tts.setSpeechRate(rate)
        val r = tts.speak(say, TextToSpeech.QUEUE_FLUSH, null, "g$gen")
        if (r != TextToSpeech.SUCCESS) finish()
    }

    private fun ttsFinished(id: String?) {
        main.post { if (id == "g${generation.get()}") finish() }
    }

    private fun releasePlayers() {
        val old = players
        players = emptyList()
        for (mp in old) {
            try {
                mp.setOnCompletionListener(null)
                mp.stop()
            } catch (e: IllegalStateException) {
            }
            mp.release()
        }
    }
}
