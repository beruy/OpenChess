#!/usr/bin/env python3
"""
Renders the app's spoken lessons with Kokoro TTS and stores them as small Opus clips in
app/src/main/assets/voice/, together with manifest.json (clip key -> file).

The app asks for clips by key:
  text:<exact text>   opening names, summaries, ideas, line names, notes, fixed phrases
  move:<SAN>          a whole move as it appears in the opening lines, e.g. move:Nxe5
  num:<n>             a move number ("three")
  frag:<part>         pieces of a move, used for any other move in games
If a clip is missing the app falls back to the device's own voice, so new content works
before this script is run again. Clips that already exist are kept (only new or changed
text is rendered), so re-running after adding openings is quick.

Setup (once):
    pip install kokoro-onnx soundfile
    download kokoro-v1.0.onnx and voices-v1.0.bin from
    https://github.com/thewh1teagle/kokoro-onnx/releases/tag/model-files-v1.0
    ffmpeg must be on PATH (it encodes the clips as Opus in WebM).

Run from the project folder:
    python3 tools/make_voice.py --model path/to/kokoro-v1.0.onnx --voices path/to/voices-v1.0.bin
"""
import argparse
import hashlib
import json
import os
import re
import subprocess
import sys
import tempfile

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
OPENINGS = os.path.join(ROOT, "app", "src", "main", "assets", "openings.json")
OUT = os.path.join(ROOT, "app", "src", "main", "assets", "voice")

VOICE = "af_heart"
SPEED = 1.0

# Keep these in step with data/SpeechScript.kt.
YOU_PLAY = {"white": "You play White.", "black": "You play Black."}
KEY_IDEAS = "Key ideas."
PHRASES = [
    "Correct.",
    "Not this move. Try again.",
    "Not this move. The arrow shows the right one.",
    "The move is",
    "Perfect! Line complete.",
    "Line complete with mistakes. It will come back soon.",
    "Welcome to OpenChess.",
    "White wins by checkmate", "Black wins by checkmate",
    "White wins by resignation", "Black wins by resignation",
    "Draw by stalemate", "Draw by the fifty-move rule",
    "Draw by threefold repetition", "Draw: insufficient material",
]
MAX_MOVE_NUMBER = 80


def clean_name(name):
    return name.replace(" (", ", ").replace("(", "").replace(")", "")


def lines_count(n):
    return "This opening has one line." if n == 1 else f"This opening has {n} lines."


# ------------------------------------------------------------------ how chess text is said

PIECES = {"K": "King", "Q": "Queen", "R": "Rook", "B": "Bishop", "N": "Knight", "A": "Super queen"}
PROMO = {"Q": "queen", "R": "rook", "B": "bishop", "N": "knight"}
# Letter names as phonemes: the model reads a lone "a" as the article and "f" as e-f-f.
FILE_PH = {"a": "ˈeɪ", "b": "bˈiː", "c": "sˈiː", "d": "dˈiː", "e": "ˈiː", "f": "ˈɛf", "g": "dʒˈiː", "h": "ˈeɪtʃ"}
SAN_RE = re.compile(r"^(O-O-O|O-O)([+#]?)$|^([KQRBNA]?)([a-h]?)([1-8]?)(x?)([a-h][1-8])(?:=([QRBN]))?([+#]?)$")


def san_parts(san):
    """The fragment keys of a SAN move, the same list as SpokenMoves.fragments in the app."""
    san = san.rstrip("!?")
    m = SAN_RE.match(san)
    if not m:
        raise ValueError(f"not SAN: {san}")
    parts = []
    if m.group(1):
        parts.append("castle:long" if m.group(1) == "O-O-O" else "castle:short")
        suffix = m.group(2)
    else:
        piece, dfile, drank, cap, sq, promo, suffix = m.group(3, 4, 5, 6, 7, 8, 9)
        if piece:
            parts.append("piece:" + piece)
        if dfile:
            parts.append("file:" + dfile)
        if drank:
            parts.append("rank:" + drank)
        if cap:
            parts.append("takes")
        parts.append("sq:" + sq)
        if promo:
            parts.append("promo:" + promo)
    if suffix == "+":
        parts.append("check")
    elif suffix == "#":
        parts.append("mate")
    return parts


class Phonemes:
    def __init__(self, kokoro):
        self.k = kokoro
        self.cache = {}

    def of(self, words):
        if words not in self.cache:
            self.cache[words] = self.k.tokenizer.phonemize(words, "en-us").strip().rstrip(".")
        return self.cache[words]

    def part(self, p):
        kind, _, val = p.partition(":")
        if kind == "piece":
            return self.of(PIECES[val])
        if kind == "file":
            return FILE_PH[val]
        if kind == "rank":
            return self.of(val)
        if kind == "sq":
            return FILE_PH[val[0]] + " " + self.of(val[1])
        if kind == "takes":
            return self.of("takes")
        if kind == "promo":
            return self.of("promotes to " + PROMO[val])
        if kind == "castle":
            return self.of("castles queenside" if val == "long" else "castles kingside")
        if kind == "check":
            return self.of("check")
        if kind == "mate":
            return self.of("checkmate")
        raise ValueError(p)

    def move(self, san):
        out = ""
        for p in san_parts(san):
            ph = self.part(p)
            if p in ("check", "mate"):
                out += ", " + ph
            else:
                out += (" " if out else "") + ph
        return out


TOKEN = re.compile(r"(?<![\w])(\d+\.(?:\.\.)?)?(\.\.\.)?(O-O-O|O-O|[KQRBN]?[a-h]?[1-8]?x?[a-h][1-8](?:=[QRBN])?[+#]?)(?![\w])")


def speakable(text):
    """Prose with chess notation rewritten so the model reads it naturally."""
    def words(san):
        m = SAN_RE.match(san)
        if not m:
            return san
        if m.group(1):
            w = "castles queenside" if m.group(1) == "O-O-O" else "castles kingside"
            suffix = m.group(2)
        else:
            piece, dfile, drank, cap, sq, promo, suffix = m.group(3, 4, 5, 6, 7, 8, 9)
            w = []
            if piece:
                w.append(PIECES[piece])
            if dfile:
                w.append(dfile.upper() + ("-pawn" if not piece else ""))
            if drank:
                w.append(drank)
            if cap:
                w.append("takes")
            w.append(sq.upper())
            if promo:
                w.append("promotes to " + PROMO[promo])
            w = " ".join(w)
        if suffix == "+":
            w += ", check"
        elif suffix == "#":
            w += ", checkmate"
        return w

    def repl(m):
        num, _, san = m.group(1), m.group(2), m.group(3)
        lead = ""
        if num:
            lead = num.rstrip(".") + ", "
        return lead + words(san)

    t = TOKEN.sub(repl, text)
    t = re.sub(r"(?<=[A-H][1-8])-(?=[A-H][1-8])", " to ", t)
    t = re.sub(r"\b([a-h])- and ([a-h])-", lambda m: m.group(1).upper() + " and " + m.group(2).upper() + "-", t)
    t = re.sub(r"\b([a-h])-(?=[a-z])", lambda m: m.group(1).upper() + "-", t)
    return t


# ------------------------------------------------------------------ what to render

def wanted(openings):
    """key -> ('text', prose) | ('move', san) | ('num', n) | ('frag', part)"""
    w = {}

    def text(t):
        if t.strip():
            w["text:" + t] = ("text", t)

    for op in openings["openings"]:
        text(clean_name(op["name"]))
        text(YOU_PLAY[op["side"]])
        text(op["summary"])
        if op.get("ideas"):
            text(KEY_IDEAS)
            for idea in op["ideas"]:
                text(idea)
        text(lines_count(len(op["lines"])))
        for line in op["lines"]:
            text(line["name"])
            text(line.get("note", ""))
            for san in line["moves"].split():
                w["move:" + san] = ("move", san)
    for p in PHRASES:
        text(p)
    for n in range(1, MAX_MOVE_NUMBER + 1):
        w[f"num:{n}"] = ("num", n)
    frags = [f"piece:{p}" for p in PIECES] + [f"file:{f}" for f in "abcdefgh"] + [f"rank:{r}" for r in "12345678"]
    frags += [f"sq:{f}{r}" for f in "abcdefgh" for r in "12345678"]
    frags += ["takes", "check", "mate", "castle:short", "castle:long"] + [f"promo:{p}" for p in PROMO]
    for f in frags:
        w["frag:" + f] = ("frag", f)
    return w


def spec_id(spec):
    return hashlib.sha1(f"{VOICE}|{SPEED}|{spec[0]}|{spec[1]}".encode("utf-8")).hexdigest()[:12]


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--model", default="kokoro-v1.0.onnx")
    ap.add_argument("--voices", default="voices-v1.0.bin")
    ap.add_argument("--bitrate", default="24k")
    ap.add_argument("--dry-run", action="store_true", help="only list what would be rendered")
    args = ap.parse_args()

    openings = json.load(open(OPENINGS, encoding="utf-8"))
    want = wanted(openings)
    os.makedirs(OUT, exist_ok=True)
    manifest_path = os.path.join(OUT, "manifest.json")
    old = {}
    if os.path.exists(manifest_path):
        old = json.load(open(manifest_path, encoding="utf-8")).get("clips", {})

    todo = []
    clips = {}
    for key, spec in want.items():
        fid = spec_id(spec)
        fname = fid + ".webm"
        clips[key] = fname
        if not os.path.exists(os.path.join(OUT, fname)):
            todo.append((key, spec, fname))
    print(f"{len(want)} clips wanted, {len(todo)} to render")
    if args.dry_run:
        for key, spec, _ in todo[:40]:
            print(" ", key, "->", speakable(spec[1]) if spec[0] == "text" else spec[1])
        return 0

    if todo:
        from kokoro_onnx import Kokoro
        import soundfile as sf
        kokoro = Kokoro(args.model, args.voices)
        ph = Phonemes(kokoro)
        tmp = tempfile.mkdtemp()
        for i, (key, spec, fname) in enumerate(todo):
            kind, val = spec
            if kind == "text":
                audio, sr = kokoro.create(speakable(val), voice=VOICE, speed=SPEED, lang="en-us")
            elif kind == "move":
                audio, sr = kokoro.create(ph.move(val), voice=VOICE, speed=SPEED, is_phonemes=True)
            elif kind == "num":
                audio, sr = kokoro.create(str(val), voice=VOICE, speed=SPEED, lang="en-us")
            else:
                audio, sr = kokoro.create(ph.part(val), voice=VOICE, speed=SPEED, is_phonemes=True)
            wav = os.path.join(tmp, "clip.wav")
            sf.write(wav, audio, sr)
            subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-i", wav, "-ac", "1", "-c:a", "libopus",
                            "-b:a", args.bitrate, "-application", "voip", os.path.join(OUT, fname)], check=True)
            if (i + 1) % 25 == 0 or i + 1 == len(todo):
                print(f"  {i + 1}/{len(todo)}", flush=True)

    # Remove clips nothing refers to any more.
    used = set(clips.values())
    for f in os.listdir(OUT):
        if f.endswith(".webm") and f not in used:
            os.remove(os.path.join(OUT, f))
    json.dump({"voice": VOICE, "speed": SPEED, "clips": clips}, open(manifest_path, "w", encoding="utf-8"),
              ensure_ascii=False, indent=0, sort_keys=True)
    size = sum(os.path.getsize(os.path.join(OUT, f)) for f in os.listdir(OUT))
    print(f"done: {len(clips)} clips, {size / 1e6:.1f} MB")
    return 0


if __name__ == "__main__":
    sys.exit(main())
