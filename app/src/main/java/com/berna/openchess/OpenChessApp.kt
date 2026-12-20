package com.berna.openchess

import android.app.Application
import com.berna.openchess.audio.Narrator
import com.berna.openchess.audio.Sounds
import com.berna.openchess.data.OpeningLibrary
import com.berna.openchess.data.OpeningProgressStore
import com.berna.openchess.data.SavedGameStore
import com.berna.openchess.data.Say
import com.berna.openchess.data.SettingsRepository
import com.berna.openchess.data.SpeechScript
import com.berna.openchess.data.TriGameStore
import com.berna.openchess.engine.OpeningBook

class OpenChessApp : Application() {
    lateinit var settings: SettingsRepository
        private set
    lateinit var progress: OpeningProgressStore
        private set
    lateinit var savedGames: SavedGameStore
        private set
    lateinit var triGames: TriGameStore
        private set

    val openings: OpeningLibrary by lazy { OpeningLibrary.load(this) }

    /** The computer plays real opening lines from the library (traps excluded). */
    val book: OpeningBook by lazy {
        OpeningBook(openings.openings.filter { it.categoryId != "traps" }.flatMap { op -> op.lines.map { it.moves } })
    }

    val sounds: Sounds by lazy { Sounds(this) }

    /** Text-to-speech for lessons and moves. */
    val narrator: Narrator by lazy { Narrator(this) }

    /** Speaks [items] if speech in lessons is switched on. */
    fun narrate(items: List<Say>) {
        if (settings.state.value.narration) narrator.speak(items)
    }

    fun narrate(vararg text: String) = narrate(SpeechScript.text(*text))

    override fun onCreate() {
        super.onCreate()
        settings = SettingsRepository(this)
        progress = OpeningProgressStore(this)
        savedGames = SavedGameStore(this)
        triGames = TriGameStore(this)
    }
}
