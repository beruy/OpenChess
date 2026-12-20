package com.berna.openchess.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import com.berna.openchess.R
import kotlin.random.Random

/** Board sound effects (synthesised by tools/make_sounds.py, stored in res/raw). */
class Sounds(context: Context) {
    enum class Kind { MOVE, CAPTURE, CHECK, END }

    private val pool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    /** Three takes of a piece being set down, so repeated moves do not sound mechanical. */
    private val place = listOf(
        pool.load(context, R.raw.snd_move, 1),
        pool.load(context, R.raw.snd_move2, 1),
        pool.load(context, R.raw.snd_move3, 1)
    )
    private val capture = pool.load(context, R.raw.snd_capture, 1)
    private val check = pool.load(context, R.raw.snd_check, 1)
    private val end = pool.load(context, R.raw.snd_end, 1)
    private val main = Handler(Looper.getMainLooper())

    var enabled = true

    /**
     * Plays [kind]. [delayMs] lets the sound land with the piece when the move is animated
     * (the board slides a piece for about 170 ms).
     */
    fun play(kind: Kind, delayMs: Long = 0) {
        if (!enabled) return
        val id = when (kind) {
            Kind.MOVE -> place[Random.nextInt(place.size)]
            Kind.CAPTURE -> capture
            Kind.CHECK -> check
            Kind.END -> end
        }
        val volume = if (kind == Kind.END) 0.8f else 1f
        if (delayMs <= 0) pool.play(id, volume, volume, 1, 0, 1f)
        else main.postDelayed({ if (enabled) pool.play(id, volume, volume, 1, 0, 1f) }, delayMs)
    }

    fun release() = pool.release()
}
