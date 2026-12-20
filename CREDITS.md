# Credits

## Piece sets

| Set in the app | Author | Licence | Source |
|---|---|---|---|
| Classic | Colin M.L. Burnett ("cburnett") | GPL v2 or later | [lichess-org/lila](https://github.com/lichess-org/lila/tree/master/public/piece/cburnett) |
| Merida | Armando Hernandez Marroquin | GPL v2 or later | [lichess-org/lila](https://github.com/lichess-org/lila/tree/master/public/piece/merida) |
| Chessnut | Alexis Luengas | Apache 2.0 ([licenses/chessnut-pieces-Apache-2.0.txt](licenses/chessnut-pieces-Apache-2.0.txt)) | [LexLuengas/chessnut-pieces](https://github.com/LexLuengas/chessnut-pieces) |
| Fantasy | Maurizio Monge | MIT ([licenses/fantasy-pieces-MIT.txt](licenses/fantasy-pieces-MIT.txt)) | [maurimo/chess-art](https://github.com/maurimo/chess-art) |
| Physicists (busts and heads) | drawn for OpenChess (`tools/physicists.py`) | GPL v3 | this repository |

The four existing sets were converted from SVG to 256 px PNG files (`app/src/main/res/drawable-nodpi/piece_*.png`); the drawings themselves are unchanged.

## Voice and sounds

The spoken lessons in `app/src/main/assets/voice/` were generated with
[Kokoro-82M](https://huggingface.co/hexgrad/Kokoro-82M) (Apache 2.0), run through
[kokoro-onnx](https://github.com/thewh1teagle/kokoro-onnx) (MIT), voice `af_heart`.
The board sound effects were synthesised for OpenChess (`tools/make_sounds.py`).

## Engine

The piece-square tables in `engine/Evaluator.kt` follow Tomasz Michniewski's
"Simplified Evaluation Function" as published on the Chess Programming Wiki.
The search and move generator were written for OpenChess.

## Openings

Opening descriptions and notes in `app/src/main/assets/openings.json` were written for OpenChess.
The idea of opening cards with spaced-repetition drills was inspired by
[Promaster Chess Openings](https://www.promasterchess.com/site/2023/); no content was taken from it.
