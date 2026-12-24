# Credits

## Piece sets

| Set in the app | Author | Licence | Source |
|---|---|---|---|
| Classic | Colin M.L. Burnett ("cburnett") | GPL v2 or later | [lichess-org/lila](https://github.com/lichess-org/lila/tree/master/public/piece/cburnett) |
| Merida | Armando Hernandez Marroquin | GPL v2 or later | [lichess-org/lila](https://github.com/lichess-org/lila/tree/master/public/piece/merida) |
| Chessnut | Alexis Luengas | Apache 2.0 ([licenses/chessnut-pieces-Apache-2.0.txt](licenses/chessnut-pieces-Apache-2.0.txt)) | [LexLuengas/chessnut-pieces](https://github.com/LexLuengas/chessnut-pieces) |
| Fantasy | Maurizio Monge | MIT ([licenses/fantasy-pieces-MIT.txt](licenses/fantasy-pieces-MIT.txt)) | [maurimo/chess-art](https://github.com/maurimo/chess-art) |
| Physicists (busts and heads) | drawn for OpenChess (`tools/physicists.py`) | GPL v3 | this repository |
| Women in Physics (busts and heads) | drawn for OpenChess (`tools/women_physicists.py`) | GPL v3 | this repository |
| Physicists' duel (busts and heads) | drawn for OpenChess (`tools/duel_physicists.py`) | GPL v3 | this repository |

The four existing sets were converted from SVG to 256 px PNG files (`app/src/main/res/drawable-nodpi/piece_*.png`); the drawings themselves are unchanged.

## Collector pieces

The 40 parts in `tools/collector_parts/` (busts, pawns, crowns and emblems) and the colours of the
*Emerald and gold* board were made with ChatGPT (OpenAI) for this project; the portraits are artistic
interpretations. `tools/collector_pieces.py` assembles them into the piece pictures. Released with the
app under GPL-3.0.

## Nobel laureates

The list of laureates and prize years follows nobelprize.org; the one-line summaries of each prize
are our own wording. The busts and the colours of the *Stockholm* board are made with ChatGPT for
this project; the portraits are artistic interpretations, and their likeness has not been checked
against photographs one by one. The medal on the busts is an original design for this set.

## Voice and sounds

The spoken lessons in `app/src/main/assets/voice/` were generated with
[Kokoro-82M](https://huggingface.co/hexgrad/Kokoro-82M) (Apache 2.0), run through
[kokoro-onnx](https://github.com/thewh1teagle/kokoro-onnx) (MIT), voice `af_heart`.
The board sound effects were synthesised for OpenChess (`tools/make_sounds.py`).

## Engine

The piece-square tables in `engine/Evaluator.kt` follow Tomasz Michniewski's
"Simplified Evaluation Function" as published on the Chess Programming Wiki.
The search and move generator were written for OpenChess.

## Tri-Level Chess

Board layout after Franz Joseph, *Star Fleet Technical Manual* (Ballantine, 1975). Rules after
Andrew Bartmess, *Federation Standard Tri-D Chess Rules* (5.0), as clarified by Charles Roth
(thedance.net/~roth/TECHBLOG/chess.html), and Jens Meder's *Tournament Rules for Three-Dimensional
Chess* (meder.spacechess.org). Rules text, move generator, computer player and drawings were written
for OpenChess. Star Trek is a trademark of its owners; OpenChess is not affiliated with them.

## Openings

Opening descriptions and notes in `app/src/main/assets/openings.json` were written for OpenChess.
The idea of opening cards with spaced-repetition drills was inspired by
[Promaster Chess Openings](https://www.promasterchess.com/site/2023/); no content was taken from it.
