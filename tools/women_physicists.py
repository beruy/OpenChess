#!/usr/bin/env python3
"""
Draws the "Women in Physics" piece sets (same style as physicists.py, whose helpers it uses):

  King        = Lise Meitner (crown) — nuclear fission
  Queen       = Chien-Shiung Wu (coronet, mandarin collar) — "the First Lady of Physics"
  Rook        = Vera Rubin (tower plinth, spiral galaxy) — dark matter
  Bishop      = Maria Goeppert Mayer (nuclear shells) — the nuclear shell model
  Knight      = Marie Curie (glowing radium tube) — radioactivity
  Pawn        = a star marked H — Cecilia Payne-Gaposchkin: stars are mostly hydrogen
  Super queen = Emmy Noether (as in the other Physics set)
Settings can swap two of them: Marie Curie as the queen (q2) and Wu as the knight with a
hand mirror for her parity experiment (n2).

Run from the project folder: python3 tools/women_physicists.py   (needs rsvg-convert)
"""
import os
import subprocess
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from physicists import (GLYPHS, HEAD_ZOOM, MEDAL_ZOOM, OUT_RES, OUT_SVG, PALETTES, SIZE, Svg,  # noqa: E402
                        bumpy, coronet, crown, curie, eyes, neck, noether, plinth, shoulders, star)


def face(s, cx, cy, w=11, top=-2, chin=16, crest=-9):
    s.path(f"M{cx - w},{cy + top} Q{cx - w - 1},{cy + 13} {cx},{cy + chin} Q{cx + w + 1},{cy + 13} {cx + w},{cy + top} "
           f"Q{cx},{cy + crest} {cx - w},{cy + top} Z", fill="base")


def features(s, cx, cy, smile=True, brows=True):
    if brows:
        s.line(f"M{cx - 8},{cy + 1.8} Q{cx - 5},{cy + 0.4} {cx - 2.2},{cy + 1.6} "
               f"M{cx + 8},{cy + 1.8} Q{cx + 5},{cy + 0.4} {cx + 2.2},{cy + 1.6}", sw=1.0)
    eyes(s, cy + 4.6, 4.6, cx)
    s.line(f"M{cx - 0.3},{cy + 5.4} Q{cx - 1.8},{cy + 9.4} {cx - 1.6},{cy + 10} Q{cx},{cy + 10.8} {cx + 1.6},{cy + 10}", sw=1.0)
    if smile:
        s.line(f"M{cx - 3.6},{cy + 12.8} Q{cx},{cy + 14.8} {cx + 3.6},{cy + 12.8}", sw=1.1)
    else:
        s.line(f"M{cx - 3.2},{cy + 13.2} L{cx + 3.2},{cy + 13.2}", sw=1.1)


# ------------------------------------------------------------------ heads

def meitner(s, cx=50, cy=36, crown_on=True):
    # Hair swept back from a side parting into a knot at the back.
    s.ellipse(cx - 10, cy - 7, 6, 5, fill="hairdark", sw=1.6)
    s.path(f"M{cx - 13},{cy + 5} Q{cx - 15},{cy - 9} {cx - 5},{cy - 13.5} Q{cx + 4},{cy - 16} {cx + 10},{cy - 11} "
           f"Q{cx + 15},{cy - 5} {cx + 13},{cy + 5} Z", fill="hairdark")
    face(s, cx, cy, 11, top=-2, chin=16, crest=-10)
    # Waves falling from the parting on her left.
    s.path(f"M{cx - 4},{cy - 12} Q{cx + 6},{cy - 12} {cx + 11.6},{cy - 1} Q{cx + 8},{cy - 6} {cx + 1},{cy - 7.5} "
           f"Q{cx - 3},{cy - 8} {cx - 4},{cy - 12} Z", fill="hairdark", sw=1.1)
    s.path(f"M{cx - 4},{cy - 12} Q{cx - 10},{cy - 9} {cx - 11.6},{cy - 1} Q{cx - 9},{cy - 6} {cx - 4.5},{cy - 8.5} Z",
           fill="hairdark", sw=1.1)
    s.line(f"M{cx + 1},{cy - 10.5} q4,-1 7,3 M{cx + 3},{cy - 8} q3,0 6,3 M{cx - 6},{cy - 9.5} q-3,1 -4,4",
           stroke="detail", sw=0.7)
    features(s, cx, cy)
    # Soft lines of age.
    s.line(f"M{cx - 6.5},{cy + 11} q-1,1.5 -0.5,3 M{cx + 6.5},{cy + 11} q1,1.5 0.5,3", sw=0.6)
    if crown_on:
        crown(s, cx, cy - 15, 13, 6)


def wu(s, cx=50, cy=36, crown_on=True):
    # Short dark hair with a side parting, curving in under the ears.
    s.path(f"M{cx - 13},{cy + 12} Q{cx - 16},{cy - 8} {cx - 4},{cy - 13.5} Q{cx + 9},{cy - 15} {cx + 14},{cy - 3} "
           f"Q{cx + 16},{cy + 6} {cx + 12},{cy + 13} Q{cx + 10},{cy + 6} {cx + 10},{cy} L{cx - 10},{cy} "
           f"Q{cx - 10},{cy + 6} {cx - 13},{cy + 12} Z", fill="hairdark")
    face(s, cx, cy, 10.5, top=-1, chin=15.5, crest=-8)
    s.path(f"M{cx - 3},{cy - 12.5} Q{cx + 8},{cy - 12} {cx + 11},{cy + 2} Q{cx + 7},{cy - 6} {cx - 1},{cy - 7} "
           f"Q{cx - 8},{cy - 6} {cx - 11},{cy + 1} Q{cx - 10},{cy - 10} {cx - 3},{cy - 12.5} Z", fill="hairdark", sw=1.1)
    s.line(f"M{cx - 3},{cy - 12.3} Q{cx},{cy - 9} {cx + 4},{cy - 7.6}", stroke="detail", sw=0.7)
    features(s, cx, cy)
    if crown_on:
        coronet(s, cx, cy - 12.5, 13, 4.6)


def wu_knight(s, cx=50, cy=36, crown_on=True):
    """Wu as the knight: a hand mirror for her parity (mirror symmetry) experiment."""
    if crown_on:
        x, y = cx + 19, cy - 15
        s.path(f"M{x + 1.5},{y + 6} L{x + 4},{y + 13}", stroke="line", sw=2.6)
        s.ellipse(x, y, 5.2, 6.4, fill="accent", sw=1.2)
        s.ellipse(x, y, 3.6, 4.8, fill="light", sw=0.8)
        s.line(f"M{x - 2},{y - 1.5} L{x + 1.2},{y - 3.5} M{x - 1.6},{y + 1.5} L{x + 1.6},{y - 0.5}", stroke="deep", sw=0.8)
    wu(s, cx, cy, crown_on=False)


def curie_queen(s, cx=50, cy=36, crown_on=True):
    curie(s, cx, cy, crown_on=crown_on)


def rubin(s, cx=50, cy=36, crown_on=True):
    if crown_on:
        galaxy(s, cx + 20, cy - 15, 7)
    # Short curly hair.
    s.path(bumpy(cx, cy - 2, 14.5, 14, -15, 195, 11, [2.6, 2.0, 2.8]) + "Z", fill="hairdark")
    face(s, cx, cy, 10.8, top=-1, chin=16, crest=-7)
    s.path(bumpy(cx, cy - 4, 11.5, 7.5, 10, 170, 6, [1.8, 1.4]) + f"Q{cx},{cy - 6} {cx + 11.3},{cy - 2} Z",
           fill="hairdark", sw=1.0)
    features(s, cx, cy)


def galaxy(s, cx, cy, r):
    s.ellipse(cx, cy, r, r * 0.55, fill="deep", sw=1.0)
    s.line(f"M{cx},{cy} q{r * 0.5},{-r * 0.45} {r * 0.95},{r * 0.05} M{cx},{cy} q{-r * 0.5},{r * 0.45} {-r * 0.95},{-r * 0.05}",
           stroke="accent", sw=1.4)
    s.ellipse(cx, cy, 1.3, 1.1, fill="accent", stroke="none", sw=0)


def goeppert_mayer(s, cx=50, cy=36, crown_on=True):
    if crown_on:
        shells(s, cx + 19, cy - 14, 7.5)
    # Hair parted in the middle, drawn back to a low bun.
    s.ellipse(cx + 11, cy + 4, 5, 6, fill="hairdark", sw=1.5)
    s.path(f"M{cx - 12.5},{cy + 6} Q{cx - 15},{cy - 9} {cx - 5},{cy - 13.5} Q{cx},{cy - 15} {cx + 5},{cy - 13.5} "
           f"Q{cx + 15},{cy - 9} {cx + 12.5},{cy + 6} Z", fill="hairdark")
    face(s, cx, cy, 10.6, top=-1.5, chin=16.5, crest=-8.5)
    s.line(f"M{cx},{cy - 13} L{cx},{cy - 9.2} M{cx - 1.5},{cy - 9} Q{cx - 8},{cy - 8} {cx - 10.6},{cy - 1} "
           f"M{cx + 1.5},{cy - 9} Q{cx + 8},{cy - 8} {cx + 10.6},{cy - 1}", stroke="detail", sw=0.8)
    features(s, cx, cy)
    # Pearl earrings.
    s.ellipse(cx - 11.4, cy + 7, 1.2, 1.2, fill="light", sw=0.7)
    s.ellipse(cx + 11.4, cy + 7, 1.2, 1.2, fill="light", sw=0.7)


def shells(s, cx, cy, r):
    """The nuclear shell model: nested shells with nucleons."""
    for k, rr in enumerate((r, r * 0.66, r * 0.33)):
        s.ellipse(cx, cy, rr, rr, fill="none" if k else "deep", stroke="accent", sw=1.1)
    for dx, dy in ((r, 0), (-r * 0.66, 0), (0, -r * 0.66), (r * 0.7, r * 0.7)):
        s.ellipse(round(cx + dx, 2), round(cy + dy, 2), 1.2, 1.2, fill="accent", stroke="none", sw=0)


def curie_radium(s, cx=50, cy=36, crown_on=True):
    if crown_on:
        # A test tube of radium, glowing.
        x, y = cx + 19, cy - 17
        s.ellipse(x, y + 6, 6, 6, fill="#7CF2B0", stroke="none", sw=0, extra='fill-opacity="0.35"')
        s.path(f"M{x - 2.2},{y - 3} L{x - 2.2},{y + 9} Q{x},{y + 12} {x + 2.2},{y + 9} L{x + 2.2},{y - 3} Z",
               fill="light", sw=1.1)
        s.path(f"M{x - 2.2},{y + 4} L{x - 2.2},{y + 9} Q{x},{y + 12} {x + 2.2},{y + 9} L{x + 2.2},{y + 4} Z",
               fill="#5FE39A", sw=1.1)
    curie(s, cx, cy, crown_on=False)


def hydrogen_star(s, cx=50, cy=42, r=21):
    s.ellipse(cx, cy, r * 1.08, r * 1.08, fill="accent", stroke="none", sw=0, extra='fill-opacity="0.18"')
    star(s, cx, cy, r)
    s.ellipse(cx, cy + 1, r * 0.32, r * 0.32, fill="base", sw=1.2)
    s.add(f'<text x="{cx}" y="{cy + r * 0.2 + 1.2:.2f}" font-family="DejaVu Sans" font-weight="bold" '
          f'font-size="{r * 0.5:.1f}" text-anchor="middle" fill="{s.p["line"]}">H</text>')


# ------------------------------------------------------------------ pieces

def bust(kind, color):
    s = Svg(PALETTES[color])
    g = GLYPHS[kind[0]]
    if kind == "P":
        s.path("M26,95 Q26,90 32,89 L68,89 Q74,90 74,95 Z", fill="shade")
        s.path("M34,89 L37,78 L63,78 L66,89 Z", fill="base")
        s.path("M44,78 L46,64 L54,64 L56,78 Z", fill="shade")
        s.text(50, 94.5, g, 9)
        hydrogen_star(s, 50, 42, 21)
        return s
    if kind == "K":
        shoulders(s, "shade", "v")
        s.ellipse(50, 66, 2.6, 2.6, fill="accent", sw=1.0)  # brooch
        neck(s, 48, 59, 6)
        s.group(HEAD_ZOOM)
        meitner(s, 50, 35)
        s.end()
        plinth(s, g)
    elif kind == "Q":
        shoulders(s, "shade", None)
        # Mandarin collar of a qipao, fastened at the side.
        s.path("M41,54 Q50,58 59,54 L60,61 Q50,65 40,61 Z", fill="light")
        s.line("M53,62 Q58,64 62,70", stroke="detail", sw=1.0)
        s.group(HEAD_ZOOM)
        wu(s, 50, 34)
        s.end()
        plinth(s, g)
    elif kind == "R":
        shoulders(s, "shade", "v")
        neck(s, 48, 58, 5.5)
        s.group(HEAD_ZOOM)
        rubin(s, 50, 35)
        s.end()
        plinth(s, g, tower=True)
    elif kind == "B":
        shoulders(s, "shade", "high")
        neck(s, 48, 58, 5.5)
        s.group(HEAD_ZOOM)
        goeppert_mayer(s, 50, 34)
        s.end()
        plinth(s, g)
    elif kind == "N":
        shoulders(s, "shade", "high")
        neck(s, 48, 58, 5.5)
        s.group(HEAD_ZOOM)
        curie_radium(s, 50, 34)
        s.end()
        plinth(s, g)
    elif kind == "A":
        shoulders(s, "shade", "v")
        neck(s, 48, 58, 5.5)
        s.group(HEAD_ZOOM)
        noether(s, 50, 35)
        s.end()
        plinth(s, g)
    elif kind == "Q2":
        shoulders(s, "shade", "high")
        neck(s, 48, 58, 5.5)
        s.group(HEAD_ZOOM)
        curie_queen(s, 50, 34)
        s.end()
        plinth(s, g)
    elif kind == "N2":
        shoulders(s, "shade", None)
        s.path("M41,54 Q50,58 59,54 L60,61 Q50,65 40,61 Z", fill="light")
        s.line("M53,62 Q58,64 62,70", stroke="detail", sw=1.0)
        s.group(HEAD_ZOOM)
        wu_knight(s, 50, 34)
        s.end()
        plinth(s, g)
    return s


def head(kind, color):
    s = Svg(PALETTES[color])
    s.ellipse(50, 52, 45, 45, fill="shade", sw=2.4)
    s.ellipse(50, 52, 39, 39, fill="none", stroke="deep", sw=1.2)
    s.group(MEDAL_ZOOM)
    draw = {"K": (meitner, 51), "Q": (wu, 51), "R": (rubin, 51), "B": (goeppert_mayer, 51),
            "N": (curie_radium, 52), "A": (noether, 53), "Q2": (curie_queen, 52), "N2": (wu_knight, 51)}
    if kind == "P":
        hydrogen_star(s, 50, 50, 18)
    else:
        fn, cy = draw[kind]
        fn(s, 50, cy)
    s.end()
    s.ellipse(80, 82, 11, 11, fill="base", sw=1.8)
    s.text(80, 87 if kind != "A" else 85.5, GLYPHS[kind[0]], 13 if kind != "A" else 8.5, fill="detail")
    return s


def main():
    os.makedirs(OUT_RES, exist_ok=True)
    os.makedirs(OUT_SVG, exist_ok=True)
    for style, fn in (("physwbust", bust), ("physwhead", head)):
        for color in "wb":
            # Q2 / N2: Marie Curie as the queen and Wu as the knight (a choice in Settings).
            for kind in ["K", "Q", "R", "B", "N", "P", "A", "Q2", "N2"]:
                name = f"{style}_{color}{kind.lower()}"
                svg_path = os.path.join(OUT_SVG, name + ".svg")
                with open(svg_path, "w") as f:
                    f.write(fn(kind, color).render())
                subprocess.run(["rsvg-convert", "-w", str(SIZE), "-h", str(SIZE), svg_path, "-o",
                                os.path.join(OUT_RES, f"piece_{name}.png")], check=True)
    print("done")


if __name__ == "__main__":
    sys.exit(main())
