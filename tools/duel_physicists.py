#!/usr/bin/env python3
"""
Draws the "Physicists' duel" pieces: women physicists against men physicists, where the
player chooses who stands for each piece. Every physicist is drawn in every role
(king, queen, rook, bishop, knight, super queen), both colours and both styles:

  res/drawable-nodpi/piece_duel_<style>_<person>_<role>_<colour>.webp (lossless, smaller than PNG)
      style  b = bust, h = head (medallion)
      role   k q r b n a
      colour w b

and app/src/main/java/com/berna/openchess/data/DuelArt.kt, which maps them to resources.
Each person keeps their own sign (Newton's apple, Tesla's lightning ...); the role adds a
crown (king), a coronet (queen), a coronet with a star (super queen) or a tower plinth
(rook), and every piece carries its chess symbol.

Run from the project folder: python3 tools/duel_physicists.py   (needs rsvg-convert and Pillow)
"""
import os
import subprocess
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from physicists import (GLYPHS, HEAD_ZOOM, MEDAL_ZOOM, OUT_RES, OUT_SVG, PALETTES, SIZE, Svg,  # noqa: E402
                        apple, bumpy, coronet, crown, curie, einstein, eyes, galileo, neck, newton, noether,
                        plinth, shoulders, star, tesla)
from women_physicists import face, galaxy, goeppert_mayer, meitner, rubin, shells, wu  # noqa: E402

KOTLIN = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "app", "src", "main", "java",
                      "com", "berna", "openchess", "data", "DuelArt.kt")


# ------------------------------------------------------------------ two more men

def bohr(s, cx=50, cy=36, crown_on=True):
    # Hair at the sides and a little on top, combed back from a high forehead.
    s.path(f"M{cx - 13},{cy + 6} Q{cx - 16},{cy - 6} {cx - 9},{cy - 12} Q{cx},{cy - 16} {cx + 9},{cy - 12} "
           f"Q{cx + 16},{cy - 6} {cx + 13},{cy + 6} Z", fill="hairdark")
    # Long face with full cheeks.
    s.path(f"M{cx - 11.5},{cy - 3} Q{cx - 13.5},{cy + 13} {cx - 4},{cy + 17.5} Q{cx},{cy + 18.5} {cx + 4},{cy + 17.5} "
           f"Q{cx + 13.5},{cy + 13} {cx + 11.5},{cy - 3} Q{cx},{cy - 14} {cx - 11.5},{cy - 3} Z", fill="base")
    s.line(f"M{cx - 6},{cy - 8} Q{cx},{cy - 10.5} {cx + 6},{cy - 8} M{cx - 4},{cy - 5.5} Q{cx},{cy - 6.8} {cx + 4},{cy - 5.5}", sw=0.7)
    s.ellipse(cx - 12, cy + 3.5, 2.2, 4, fill="base", sw=1.3)
    s.ellipse(cx + 12, cy + 3.5, 2.2, 4, fill="base", sw=1.3)
    # Heavy brows and kind, drooping eyes.
    s.path(f"M{cx - 9},{cy + 2} Q{cx - 5},{cy - 0.6} {cx - 1.6},{cy + 1.6} Q{cx - 5},{cy + 1.2} {cx - 9},{cy + 2} Z",
           fill="hairdark", stroke="detail", sw=1.1)
    s.path(f"M{cx + 9},{cy + 2} Q{cx + 5},{cy - 0.6} {cx + 1.6},{cy + 1.6} Q{cx + 5},{cy + 1.2} {cx + 9},{cy + 2} Z",
           fill="hairdark", stroke="detail", sw=1.1)
    eyes(s, cy + 4.8, 4.6, cx)
    s.line(f"M{cx - 7},{cy + 6.6} q2,1 4,0 M{cx + 7},{cy + 6.6} q-2,1 -4,0", sw=0.7)
    # Broad nose, full lips, jowls.
    s.line(f"M{cx - 0.5},{cy + 5} Q{cx - 2.8},{cy + 10.5} {cx - 2.6},{cy + 11.2} Q{cx},{cy + 12.6} {cx + 2.6},{cy + 11.2}", sw=1.1)
    s.path(f"M{cx - 4},{cy + 14} Q{cx},{cy + 13} {cx + 4},{cy + 14} Q{cx},{cy + 16} {cx - 4},{cy + 14} Z", fill="shade", sw=1.0)
    s.line(f"M{cx - 8.5},{cy + 11} q-0.5,3 1,5.5 M{cx + 8.5},{cy + 11} q0.5,3 -1,5.5", sw=0.7)


def maxwell(s, cx=50, cy=36, crown_on=True):
    # Thick wavy hair, parted on one side.
    s.path(bumpy(cx, cy - 2, 14.5, 14.5, -10, 190, 10, [2.2, 1.6]) + "Z", fill="hairdark")
    face(s, cx, cy, 10.8, top=-1, chin=14, crest=-7)
    s.path(f"M{cx - 11},{cy} Q{cx - 9},{cy - 11} {cx + 3},{cy - 11.5} Q{cx + 10},{cy - 11} {cx + 11.2},{cy + 1} "
           f"Q{cx + 7},{cy - 6} {cx - 3},{cy - 6.5} Q{cx - 8},{cy - 5} {cx - 11},{cy} Z", fill="hairdark", sw=1.1)
    s.line(f"M{cx - 3},{cy - 11} Q{cx - 1},{cy - 8} {cx + 4},{cy - 7}", stroke="detail", sw=0.7)
    s.line(f"M{cx - 8},{cy + 1.8} Q{cx - 5},{cy + 0.4} {cx - 2.2},{cy + 1.6} M{cx + 8},{cy + 1.8} Q{cx + 5},{cy + 0.4} {cx + 2.2},{cy + 1.6}", sw=1.0)
    eyes(s, cy + 4.4, 4.6, cx)
    s.line(f"M{cx - 0.3},{cy + 5} Q{cx - 1.8},{cy + 9} {cx - 1.6},{cy + 9.6} Q{cx},{cy + 10.4} {cx + 1.6},{cy + 9.6}", sw=1.0)
    # Full, rounded beard from ear to ear.
    s.path(f"M{cx - 11.5},{cy + 2} Q{cx - 14},{cy + 18} {cx - 4},{cy + 24} Q{cx},{cy + 26} {cx + 4},{cy + 24} "
           f"Q{cx + 14},{cy + 18} {cx + 11.5},{cy + 2} Q{cx + 9},{cy + 11} {cx + 4},{cy + 11.5} Q{cx},{cy + 10.4} "
           f"{cx - 4},{cy + 11.5} Q{cx - 9},{cy + 11} {cx - 11.5},{cy + 2} Z", fill="hairdark")
    s.line(f"M{cx - 7},{cy + 15} q1,3 0,6 M{cx - 2},{cy + 16} q1,3 0,6 M{cx + 3},{cy + 16} q-1,3 0,6 M{cx + 8},{cy + 14} q-1,3 0,6",
           stroke="detail", sw=0.7)
    s.path(f"M{cx - 6},{cy + 11.6} Q{cx - 3},{cy + 9.6} {cx},{cy + 10.6} Q{cx + 3},{cy + 9.6} {cx + 6},{cy + 11.6} "
           f"Q{cx + 3},{cy + 11} {cx},{cy + 11.8} Q{cx - 3},{cy + 11} {cx - 6},{cy + 11.6} Z", fill="hairdark", sw=0.9)


# ------------------------------------------------------------------ personal signs (upper right)

def cue_bolt(s, x, y):
    s.path(f"M{x + 1},{y - 7} L{x - 6},{y + 6} L{x - 1},{y + 6} L{x - 7},{y + 18} L{x + 5},{y + 3} L{x},{y + 3} L{x + 6},{y - 7} Z",
           fill="accent", sw=1.2)


def cue_telescope(s, x, y):
    s.path(f"M{x - 8},{y + 8} L{x + 3},{y - 3} L{x + 6},{y} L{x - 5},{y + 11} Z", fill="#8A5A2E", sw=1.1)
    s.path(f"M{x + 2},{y - 4} L{x + 6},{y - 8} L{x + 10},{y - 4} L{x + 6},{y} Z", fill="accent", sw=1.1)


def cue_radium(s, x, y):
    s.ellipse(x, y + 6, 6, 6, fill="#7CF2B0", stroke="none", sw=0, extra='fill-opacity="0.35"')
    s.path(f"M{x - 2.2},{y - 3} L{x - 2.2},{y + 9} Q{x},{y + 12} {x + 2.2},{y + 9} L{x + 2.2},{y - 3} Z", fill="light", sw=1.1)
    s.path(f"M{x - 2.2},{y + 4} L{x - 2.2},{y + 9} Q{x},{y + 12} {x + 2.2},{y + 9} L{x + 2.2},{y + 4} Z", fill="#5FE39A", sw=1.1)


def cue_mirror(s, x, y):
    s.path(f"M{x + 1.5},{y + 6} L{x + 4},{y + 13}", stroke="line", sw=2.6)
    s.ellipse(x, y, 5.2, 6.4, fill="accent", sw=1.2)
    s.ellipse(x, y, 3.6, 4.8, fill="light", sw=0.8)


def cue_wave(s, x, y):
    s.ellipse(x, y, 7.5, 7.5, fill="deep", sw=1.0)
    s.line(f"M{x - 6},{y} q1.5,-5 3,0 t3,0 t3,0 t3,0", stroke="accent", sw=1.4)


def cue_orbits(s, x, y):
    for k, r in enumerate((7, 4.5)):
        s.ellipse(x, y, r, r, fill="none", stroke="accent", sw=1.1)
    s.ellipse(x, y, 1.8, 1.8, fill="accent", stroke="none", sw=0)
    s.ellipse(x + 7, y, 1.2, 1.2, fill="light", sw=0.6)
    s.ellipse(x - 3.2, y - 3.2, 1.1, 1.1, fill="light", sw=0.6)


# person id -> (name, side, draw function, crown height above head centre, sign, clothes)
PEOPLE = {
    "einstein": ("Albert Einstein", "m", einstein, 17, None, "v"),
    "newton": ("Isaac Newton", "m", newton, 16, lambda s, x, y: apple(s, x, y, 4.4), "cravat"),
    "galileo": ("Galileo Galilei", "m", galileo, 13, cue_telescope, "band"),
    "tesla": ("Nikola Tesla", "m", tesla, 14, cue_bolt, "tie"),
    "bohr": ("Niels Bohr", "m", bohr, 13, cue_orbits, "tie"),
    "maxwell": ("James Clerk Maxwell", "m", maxwell, 14, cue_wave, "v"),
    "meitner": ("Lise Meitner", "w", meitner, 15, None, "brooch"),
    "wu": ("Chien-Shiung Wu", "w", wu, 13, cue_mirror, "mandarin"),
    "rubin": ("Vera Rubin", "w", rubin, 15, lambda s, x, y: galaxy(s, x, y, 7), "v"),
    "goeppert": ("Maria Goeppert Mayer", "w", goeppert_mayer, 13, lambda s, x, y: shells(s, x, y, 7.5), "high"),
    "curie": ("Marie Curie", "w", curie, 18, cue_radium, "high"),
    "noether": ("Emmy Noether", "w", noether, 12, None, "v"),
}
ROLES = "kqrbna"


def person_head(s, pid, role, cx, cy):
    name, side, fn, top, sign, _ = PEOPLE[pid]
    if sign:
        sign(s, cx + 19, cy - 15)
    fn(s, cx, cy, crown_on=False)
    if role == "k":
        crown(s, cx, cy - top + 2, 13, 6)
    elif role == "q":
        coronet(s, cx, cy - top + 4, 13, 4.6)
    elif role == "a":
        coronet(s, cx, cy - top + 4, 13, 4.6)
        star(s, cx, cy - top - 5.5, 3.2)


def clothes(s, kind):
    if kind == "cravat":
        shoulders(s, "shade", None)
        s.path("M43,56 Q50,60 57,56 L56,64 Q50,70 44,64 Z", fill="light")
    elif kind == "band":
        shoulders(s, "shade", None)
        s.path("M38,57 Q50,64 62,57 L64,64 Q50,70 36,64 Z", fill="light")
    elif kind == "tie":
        shoulders(s, "shade", "high")
        s.path("M47,62 L50,59 L53,62 L50,70 Z", fill="deep", sw=1.0)
    elif kind == "mandarin":
        shoulders(s, "shade", None)
        s.path("M41,54 Q50,58 59,54 L60,61 Q50,65 40,61 Z", fill="light")
    elif kind == "brooch":
        shoulders(s, "shade", "v")
        s.ellipse(50, 66, 2.6, 2.6, fill="accent", sw=1.0)
    else:
        shoulders(s, "shade", kind)
    if kind not in ("cravat", "band", "mandarin"):
        neck(s, 48, 58, 5.5)


def glyph(role):
    return GLYPHS[role.upper()]


def bust(pid, role, color):
    s = Svg(PALETTES[color])
    clothes(s, PEOPLE[pid][5])
    s.group(HEAD_ZOOM)
    person_head(s, pid, role, 50, 35)
    s.end()
    plinth(s, glyph(role), tower=(role == "r"))
    return s


def head(pid, role, color):
    s = Svg(PALETTES[color])
    s.ellipse(50, 52, 45, 45, fill="shade", sw=2.4)
    s.ellipse(50, 52, 39, 39, fill="none", stroke="deep", sw=1.2)
    s.group(MEDAL_ZOOM)
    person_head(s, pid, role, 50, 52)
    s.end()
    s.ellipse(80, 82, 11, 11, fill="base", sw=1.8)
    a = role == "a"
    s.text(80, 85.5 if a else 87, glyph(role), 8.5 if a else 13, fill="detail")
    return s


def main():
    os.makedirs(OUT_RES, exist_ok=True)
    os.makedirs(OUT_SVG, exist_ok=True)
    entries = []
    for style, fn in (("b", bust), ("h", head)):
        for pid in PEOPLE:
            for role in ROLES:
                for color in "wb":
                    name = f"duel_{style}_{pid}_{role}_{color}"
                    svg_path = os.path.join(OUT_SVG, name + ".svg")
                    with open(svg_path, "w") as f:
                        f.write(fn(pid, role, color).render())
                    png = os.path.join(OUT_SVG, name + ".png")
                    subprocess.run(["rsvg-convert", "-w", str(SIZE), "-h", str(SIZE), svg_path, "-o", png], check=True)
                    Image.open(png).save(os.path.join(OUT_RES, f"piece_{name}.webp"), "WEBP", lossless=True, method=6)
                    entries.append(name)
    lines = ["package com.berna.openchess.data", "", "import com.berna.openchess.R", "",
             "/** Generated by tools/duel_physicists.py: duel piece pictures by \"style_person_role_colour\". */",
             "object DuelArt {", "    private val pictures: Map<String, Int> = mapOf("]
    lines += [f'        "{n[5:]}" to R.drawable.piece_{n},' for n in entries]
    lines[-1] = lines[-1].rstrip(",")
    lines += ["    )", "",
              "    /** [style] 'b' (bust) or 'h' (head), [role] one of k q r b n a, [color] 'w' or 'b'. */",
              "    fun drawable(style: Char, person: String, role: Char, color: Char): Int =",
              '        pictures["${style}_${person}_${role}_$color"] ?: pictures.getValue("${style}_einstein_${role}_$color")',
              "}", ""]
    with open(KOTLIN, "w") as f:
        f.write("\n".join(lines))
    print("done", len(entries))


if __name__ == "__main__":
    sys.exit(main())
