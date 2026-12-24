# OpenChess

A free chess app for Android phones and tablets: play the computer at ten levels, play a friend on one
device, and learn openings with spaced-repetition drills. Comes with several board and piece themes,
including a **Physics** theme where the king is Einstein, the queen is Marie Curie and the knight is Newton.

## Features

- **Play the computer** – ten levels, from *Newcomer* (makes random moves) to *Grandmaster* (searches
  for up to seven seconds). Choose White, Black or a random colour. The computer plays real opening lines
  from the app's opening library, so games start in a natural way.
- **Super queen game** – a variant where each queen is replaced by a super queen (also known as
  the Amazon), which moves like a queen and like a knight. Choose it under *Pieces* when starting a
  game, against the computer or a friend. In the Physics theme the super queen is Emmy Noether.
- **Two players** – pass and play on one device, with an option to flip the board after each move.
- **Tri-Level Chess** – three-dimensional chess on three stacked 4×4 boards and four movable 2×2
  attack boards, based on the game played in the Star Trek series. Play the computer (same ten levels)
  or a friend, with *Federation rules* (attack boards move, castling, en passant) or *Simple rules*
  (attack boards stay put). See [Tri-Level Chess](#tri-level-chess) below.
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
- **Themes** – ten ready-made themes (Classic, Tournament, Ocean, Fantasy, Physics, Physics medallions,
  Women in Physics, Women in Physics medallions, Women vs Men, Women vs Men medallions, and four collector themes), nine boards (including a chalk *Blackboard* with faint formulas) and ten piece sets, which can be mixed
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
| Super queen | Emmy Noether | coronet with a star, glasses (Super queen game) |

### The Women in Physics pieces

| Piece | Physicist | Detail |
|---|---|---|
| King | Lise Meitner | crown; explained nuclear fission |
| Queen | Chien-Shiung Wu | coronet, mandarin collar; "the First Lady of Physics" |
| Rook | Vera Rubin | tower plinth and a spiral galaxy; dark matter |
| Bishop | Maria Goeppert Mayer | nested nuclear shells; the nuclear shell model |
| Knight | Marie Curie | a glowing tube of radium |
| Pawn | a star marked H | Cecilia Payne-Gaposchkin: stars are mostly hydrogen |
| Super queen | Emmy Noether | as in the Physics set |

Two checkboxes in Settings (and in the *Who is who* window) swap the queen and the knight: Marie
Curie as the queen and Chien-Shiung Wu as the knight, who then holds a hand mirror for her parity
experiment.

### Collector pieces

Ivory and bronze busts on gold-trimmed plinths, drawn with ChatGPT as 40 parts (26 busts without
crowns, 4 pawns, 3 crowns, 7 plinth emblems; see `tools/collector_parts/`). `tools/collector_pieces.py`
puts the right crown on each head and the right emblem on each plinth for every physicist, role and
colour, and turns each bust into a gold-framed medallion with the person's sign on a small badge:
320 pictures in all. They make four sets (Physicists and Women in Physics, busts and medallions) and
two duel sets, in which Jocelyn Bell Burnell (radio pulsars) can also be chosen. They come with the
*Emerald and gold* board: emerald squares with a soft sheen and a thin gold frame.

### Nobel laureates and the level ladder

The *Nobel laureates* pieces include every Nobel laureate in physics, 1901–2026 (230 people;
`tools/nobel_laureates.csv`). Any laureate can stand for any piece, on either side: White pieces
are ivory busts, Black pieces bronze. Every laureate has a bust of their own, with the Nobel medal
on the left and a small sign for their work on the right; the pawns carry the medal. *Who is who* shows each laureate's prize year and what the
prize was for, and has a searchable list for choosing. Only the busts ship with the app; the crown
and the plinth emblem are added on the device (`data/Nobel.kt`, prepared by `tools/nobel_pieces.py`).

They come with the *Stockholm* board, designed for them with ChatGPT: pale blue and sapphire squares
with a night-blue and gold edge.

The series is earned by playing. Against the computer only level 1 is open at first; three wins at
a level open the next one, and three wins at level 5 open the Nobel laureates pieces. Wins in
ordinary chess and in Tri-Level Chess both count, a game counts once even if moves are taken back,
and *Settings → Progress against the computer* shows each level. Debug builds have a switch that
opens everything, for testing.

### Physicists' duel: women vs men

Women physicists play against men physicists. In Settings (or the *Who is who* window) you choose
which colour the women play and who stands for each piece on each side: the women's side only
lists women (Meitner, Wu, Rubin, Goeppert Mayer, Curie, Noether), the men's side only men
(Einstein, Newton, Galileo, Tesla, Bohr, Maxwell). Picking someone who already has a piece swaps
the two. Every physicist is drawn in every role: a crown for the king, a coronet for the queen,
a coronet with a star for the super queen and a tower plinth for the rook, plus their own sign
(Newton's apple, Tesla's lightning, Bohr's orbits, Maxwell's wave …). Pawns are stars on the
women's side and atoms on the men's side. Two ready-made themes: *Women vs Men* and
*Women vs Men medallions*.

**Who is who** – with a Physics set chosen, the home screen, the game screen (ⓘ button) and Settings
show each piece in both colours with the scientist's name and a line about their work.

There are two styles: busts on a plinth, and heads on a round medallion. Every piece also carries its chess
symbol, so the type is always clear. White pieces are marble, black pieces bronze.

## Tri-Level Chess

The three levels are drawn as flat boards side by side: White's level (W), the Neutral level (N) and
Black's level (B), each with its attack boards on the pins at its corners. In landscape the levels
form a staircase, so a rank sits at the same height on every level. A small 3D view of the whole set
can be turned with a finger. Squares are named by file (z, a–e), rank (0–9) and level, such as `b3N`,
or `z0QL1` on the attack board standing on pin QL1. Every piece and board set works here too.

Rules used:

- Pieces move as in ordinary chess, judged from above, and may finish on any level that has the
  target square. A move straight up or down is not allowed. Any piece in a column, on any level,
  blocks a sliding piece; slides stop where squares are missing. A piece attacks the whole column.
- Pawns: double step on the first move if the square in between is empty on every level; White
  promotes on ranks 8 and 9, Black on ranks 1 and 0.
- *Federation rules*: instead of a piece, a player may move an attack board that is empty or carries
  one piece. An empty board belongs to its first owner, a board with one piece to that piece's owner.
  Pins are numbered 1–6 along each side in order of rank; a board moves one or two pins along its side
  or straight across. A loaded board goes only forward or across; an empty one may also go back. A pawn
  carried onto its promotion rank becomes a queen. King-side castling swaps king and rook; queen-side
  castling, once the queen has left, puts the king on the queen's square and the rook on the king's.
- *Simple rules*: the attack boards never move; no castling and no en passant.

The board layout follows Franz Joseph's *Star Fleet Technical Manual* (1975). The rules follow
Andrew Bartmess's *Federation Standard* rules as clarified by Charles Roth, and Jens Meder's
tournament rules where Bartmess leaves a question open (how pieces block across levels, how far
attack boards may move). OpenChess is not affiliated with or endorsed by the owners of Star Trek.

## Building

1. Open the `OpenChess` folder in Android Studio.
2. Let Gradle sync (AGP 9.4.1 with built-in Kotlin, Compose compiler plugin 2.2.10, Gradle 9.6.0).
3. Run on a device, or build an APK with **Build → Build App Bundle(s) / APK(s) → Build APK(s)**.

From the command line:

```powershell
.\gradlew.bat assembleDebug        # app\build\outputs\apk\debug\app-debug.apk
.\gradlew.bat testDebugUnitTest    # rules (perft), engine, PGN, opening and Tri-Level tests
```

Min SDK 26 (Android 8.0), target SDK 35. Works in portrait and landscape.

## Project structure

```
app/src/main/java/com/berna/openchess/
├── chess/        rules: board, move generation, SAN, FEN, PGN, game results
├── engine/       evaluation, alpha-beta search, levels, opening book
├── tri/          Tri-Level Chess: geometry, rules, computer player, layout of the flat and 3D views
├── data/         settings, themes, piece sets, opening library and progress, saved game
├── audio/        move sounds
└── ui/           Compose screens: home, game, openings, study/drill, settings, Tri-Level (ui/tri)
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
- `tools/make_superqueen.py` – builds the super queen picture for the Classic, Merida, Chessnut and
  Fantasy sets (the set's queen with its knight on a badge).
- `tools/make_sounds.py` – synthesises the board sound effects in `app/src/main/res/raw/`.
- `tools/women_physicists.py` – draws the Women in Physics piece sets the same way.
- `tools/duel_physicists.py` – draws every physicist in every role for the duel and writes
  `data/DuelArt.kt`.
- `tools/physicists.py` – draws the Physics piece sets as SVG and renders them to PNG
  (needs `rsvg-convert`). Edit it to change the drawings, then run it from the project folder.

## Credits and licence

OpenChess is released under the GNU General Public License v3.0 (see `LICENSE`).
Piece sets by other authors keep their own licences; see `CREDITS.md`.
