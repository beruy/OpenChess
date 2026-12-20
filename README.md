# OpenChess

A free chess app for Android phones and tablets: play the computer at ten levels, play a friend on one
device, and learn openings with spaced-repetition drills. Comes with several board and piece themes,
including a **Physics** theme where the king is Einstein, the queen is Marie Curie and the knight is Newton.

## Features

- **Play the computer** – ten levels, from *Newcomer* (makes random moves) to *Grandmaster* (searches
  for up to seven seconds). Choose White, Black or a random colour. The computer plays real opening lines
  from the app's opening library, so games start in a natural way.
- **Two players** – pass and play on one device, with an option to flip the board after each move.
- **Full rules** – castling, en passant, promotion (with under-promotion), check, checkmate, stalemate,
  threefold repetition, the fifty-move rule and insufficient material.
- **Helpers** – undo, hints (an arrow from a strong search), legal-move dots, last-move highlight,
  the name of the opening being played, captured pieces and material count.
- **Share games** as PGN. The game in progress is saved and can be continued later.
- **Openings** – 38 openings and famous traps in six groups (Open games, Semi-open games, Closed games,
  Indian defences, Flank openings, Famous traps), 75 lines in total. Each opening has a short description,
  key ideas and lines you can:
  - *Study*: step through the moves; an arrow shows the next move.
  - *Drill*: play your side from memory while the app plays the other side.
  - *Review*: lines live in Leitner boxes (0–5). A clean run moves a line up; a mistake sends it back.
    Lines come back after 10 minutes, 1, 3, 7, 16 and 35 days.
- **Voice** – lessons are read aloud by a natural recorded voice (Kokoro TTS, voice *af_heart*):
  *Listen* on an opening page reads its description and key ideas, the speaker icon reads a line,
  Study reads each move as you step and ▶ plays the whole line, and Drill says the opponent's moves
  and whether your move was right. Moves and results in games can be announced too. Any move without
  a recording is put together from recorded pieces ("Knight", "takes", "d7", "check"), and anything
  else falls back to the device's own text-to-speech voice.
- **Sound effects** – a wooden piece being set down (three takes, timed to land with the sliding
  piece), captures, check and a chime at the end of the game.
- **Speech and Sound effects checkboxes** on the game, opening, study and drill screens, and in
  Settings, where the speaking speed can be changed too.
- **Themes** – six ready-made themes (Classic, Tournament, Ocean, Fantasy, Physics, Physics medallions),
  eight boards (including a chalk *Blackboard* with faint formulas) and six piece sets, which can be mixed
  freely. Light, dark or system appearance.

### The Physics pieces

| Piece | Physicist | Detail |
|---|---|---|
| King | Albert Einstein | small crown |
| Queen | Marie Curie | coronet |
| Rook | Nikola Tesla | tower plinth and a lightning bolt |
| Bishop | Galileo Galilei | telescope pointing along the diagonal |
| Knight | Isaac Newton | the apple |
| Pawn | an atom | |

There are two styles: busts on a plinth, and heads on a round medallion. Every piece also carries its chess
symbol, so the type is always clear. White pieces are marble, black pieces bronze.

## Building

1. Open the `OpenChess` folder in Android Studio.
2. Let Gradle sync (AGP 9.4.1 with built-in Kotlin, Compose compiler plugin 2.2.10, Gradle 9.6.0).
3. Run on a device, or build an APK with **Build → Build App Bundle(s) / APK(s) → Build APK(s)**.

From the command line:

```powershell
.\gradlew.bat assembleDebug        # app\build\outputs\apk\debug\app-debug.apk
.\gradlew.bat testDebugUnitTest    # rules (perft), engine, PGN and opening tests
```

Min SDK 26 (Android 8.0), target SDK 35. Works in portrait and landscape.

## Project structure

```
app/src/main/java/com/berna/openchess/
├── chess/        rules: board, move generation, SAN, FEN, PGN, game results
├── engine/       evaluation, alpha-beta search, levels, opening book
├── data/         settings, themes, piece sets, opening library and progress, saved game
├── audio/        move sounds
└── ui/           Compose screens: home, game, openings, study/drill, settings
app/src/main/assets/openings.json   opening content
tools/            scripts that generate content (see below)
```

## Adding opening content

All opening content is in `app/src/main/assets/openings.json`. Each opening has an `id`, `name`, `eco`,
`category`, `side` (the side the learner plays: `white` or `black`), `summary`, `ideas` and `lines`.
Each line has an `id`, `name`, `moves` (SAN separated by spaces) and an optional `note`.

After editing, check every move (and record the new texts with `tools/make_voice.py`):

```
pip install chess
python3 tools/check_openings.py
```

The script reports illegal moves, non-standard SAN and duplicate ids.

## Tools

- `tools/check_openings.py` – validates the opening file.
- `tools/make_voice.py` – records the spoken lessons with Kokoro into `app/src/main/assets/voice/`
  (Opus clips plus `manifest.json`). Only new or changed text is rendered, so run it again after
  adding openings:
  ```
  pip install kokoro-onnx soundfile
  python3 tools/make_voice.py --model kokoro-v1.0.onnx --voices voices-v1.0.bin
  ```
  The model files are on the [kokoro-onnx releases page](https://github.com/thewh1teagle/kokoro-onnx/releases/tag/model-files-v1.0);
  ffmpeg must be installed. Change `VOICE` at the top of the script to use another Kokoro voice.
- `tools/make_sounds.py` – synthesises the board sound effects in `app/src/main/res/raw/`.
- `tools/physicists.py` – draws the Physics piece sets as SVG and renders them to PNG
  (needs `rsvg-convert`). Edit it to change the drawings, then run it from the project folder.

## Credits and licence

OpenChess is released under the GNU General Public License v3.0 (see `LICENSE`).
Piece sets by other authors keep their own licences; see `CREDITS.md`.
