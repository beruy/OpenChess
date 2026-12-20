#!/usr/bin/env python3
"""
Draws the "Physicists" piece sets as SVG and renders them to PNG for the app.

  King   = Albert Einstein (small crown)
  Queen  = Marie Curie (coronet)
  Rook   = Nikola Tesla (tower plinth, lightning)
  Bishop = Galileo Galilei (telescope)
  Knight = Isaac Newton (apple)
  Pawn   = an atom
  Super queen (Amazon, queen + knight) = Emmy Noether (coronet with a star, glasses)

Two styles: "bust" (head and shoulders on a plinth, like a statue) and "head"
(head only, on a round medallion). White pieces are marble, black pieces are bronze.
Every piece carries a small chess symbol so the piece type is always readable.

Run from the project folder:  python3 tools/physicists.py
Needs rsvg-convert (librsvg) for the PNG step.
"""
import math
import os
import subprocess
import sys

OUT_RES = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "res", "drawable-nodpi")
OUT_SVG = os.path.join(os.path.dirname(__file__), "physicists_svg")
SIZE = 256

PALETTES = {
    "w": dict(base="#F8F4EC", shade="#DCD3C4", deep="#B9AE9C", light="#FFFFFF", line="#2E2A26",
              detail="#2E2A26", hair="#ECE5D8", hairdark="#C9BFAE", accent="#E2B33C", glyph="#7A6F60"),
    "b": dict(base="#55463A", shade="#3E332A", deep="#2A221C", light="#7A6656", line="#0D0A08",
              detail="#F0E2CC", hair="#8A7A6A", hairdark="#6A5A4B", accent="#D9A632", glyph="#F0E2CC"),
}

GLYPHS = {"K": "\u265A", "Q": "\u265B", "R": "\u265C", "B": "\u265D", "N": "\u265E", "P": "\u265F",
          "A": "\u265B\u265E"}


def bumpy(cx, cy, rx, ry, a0, a1, n, out, rot=0.0):
    """Path through n bumps along an ellipse arc from angle a0 to a1 (degrees, 0 = right, CCW up)."""
    pts = []
    for i in range(n + 1):
        a = math.radians(a0 + (a1 - a0) * i / n + rot)
        pts.append((cx + rx * math.cos(a), cy - ry * math.sin(a)))
    d = f"M{pts[0][0]:.2f},{pts[0][1]:.2f} "
    for i in range(n):
        x0, y0 = pts[i]
        x1, y1 = pts[i + 1]
        mx, my = (x0 + x1) / 2, (y0 + y1) / 2
        vx, vy = mx - cx, my - cy
        ln = math.hypot(vx, vy) or 1
        k = out[i % len(out)] if isinstance(out, (list, tuple)) else out
        qx, qy = mx + vx / ln * k, my + vy / ln * k
        d += f"Q{qx:.2f},{qy:.2f} {x1:.2f},{y1:.2f} "
    return d


class Svg:
    def __init__(self, pal):
        self.p = pal
        self.parts = []

    def add(self, s):
        self.parts.append(s)

    def path(self, d, fill="base", stroke="line", sw=2.0, extra=""):
        f = self.p.get(fill, fill)
        s = self.p.get(stroke, stroke)
        self.add(f'<path d="{d}" fill="{f}" stroke="{s}" stroke-width="{sw}" '
                 f'stroke-linejoin="round" stroke-linecap="round" {extra}/>')

    def line(self, d, stroke="detail", sw=1.4):
        self.path(d, fill="none", stroke=stroke, sw=sw)

    def ellipse(self, cx, cy, rx, ry, fill="base", stroke="line", sw=2.0, extra=""):
        f = self.p.get(fill, fill)
        s = self.p.get(stroke, stroke)
        self.add(f'<ellipse cx="{cx}" cy="{cy}" rx="{rx}" ry="{ry}" fill="{f}" stroke="{s}" stroke-width="{sw}" {extra}/>')

    def group(self, transform):
        self.add(f'<g transform="{transform}">')

    def end(self):
        self.add('</g>')

    def text(self, x, y, txt, size, fill="glyph"):
        f = self.p.get(fill, fill)
        self.add(f'<text x="{x}" y="{y}" font-family="DejaVu Sans" font-size="{size}" '
                 f'text-anchor="middle" fill="{f}">{txt}</text>')

    def render(self):
        return ('<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100">' + "".join(self.parts) + "</svg>")


# ------------------------------------------------------------------ shared parts

def plinth(s, glyph, tower=False):
    """Statue plinth with an engraved chess symbol."""
    if tower:
        # Crenellated tower plinth for the rook.
        s.path("M24,97 L76,97 L74,88 L72,78 L28,78 L26,88 Z", fill="shade")
        s.path("M25,78 L25,70 L32,70 L32,74 L39,74 L39,70 L46,70 L46,74 L54,74 L54,70 L61,70 L61,74 "
               "L68,74 L68,70 L75,70 L75,78 Z", fill="base")
        s.line("M30,84 L70,84 M30,90 L70,90", stroke="deep", sw=1.0)
    else:
        s.path("M20,97 Q20,92 26,91 L74,91 Q80,92 80,97 Z", fill="shade")
        s.path("M28,91 L30,79 L70,79 L72,91 Z", fill="base")
        s.path("M24,79 Q24,75 30,75 L70,75 Q76,75 76,79 Z", fill="shade")
    s.text(50, 90 if not tower else 92, glyph, 12 if len(glyph) == 1 else 9.5)


def shoulders(s, fill="shade", collar=None):
    s.path("M18,78 Q18,62 34,59 L42,57 Q50,62 58,57 L66,59 Q82,62 82,78 Z", fill=fill)
    if collar == "v":
        s.path("M42,57 L50,70 L58,57 Q50,62 42,57 Z", fill="base")
    elif collar == "high":
        s.path("M41,55 Q50,61 59,55 L60,62 Q50,67 40,62 Z", fill="base")


def neck(s, y0=50, y1=60, w=7):
    s.path(f"M{50 - w},{y0} L{50 - w},{y1} Q50,{y1 + 4} {50 + w},{y1} L{50 + w},{y0} Z", fill="base")


def eyes(s, y, dx=5.2, cx=50):
    for x in (cx - dx, cx + dx):
        s.ellipse(x, y, 1.25, 1.05, fill="detail", stroke="none", sw=0)


def crown(s, cx, y, w=16, h=8):
    """Small king's crown with a cross."""
    x0, x1 = cx - w / 2, cx + w / 2
    s.path(f"M{x0},{y} L{x0 - 1},{y - h} L{cx - w / 4},{y - h / 2} L{cx},{y - h - 2} L{cx + w / 4},{y - h / 2} "
           f"L{x1 + 1},{y - h} L{x1},{y} Z", fill="accent", sw=1.6)
    s.line(f"M{cx},{y - h - 2} L{cx},{y - h - 7} M{cx - 2.4},{y - h - 4.8} L{cx + 2.4},{y - h - 4.8}", stroke="line", sw=1.8)


def coronet(s, cx, y, w=18, h=6):
    """Queen's coronet: points tipped with pearls."""
    x0, x1 = cx - w / 2, cx + w / 2
    pts = []
    for i in range(5):
        x = x0 + w * i / 4
        pts.append(x)
    d = f"M{x0},{y} "
    for i, x in enumerate(pts):
        d += f"L{x},{y - h} "
        if i < 4:
            d += f"L{x + w / 8},{y - h / 2.4} "
    d += f"L{x1},{y} Z"
    s.path(d, fill="accent", sw=1.4)
    for x in pts:
        s.ellipse(x, y - h - 1.2, 1.4, 1.4, fill="light", stroke="line", sw=0.9)


# ------------------------------------------------------------------ heads (drawn around a head centre)

def einstein(s, cx=50, cy=36, crown_on=True):
    # Wild hair behind the face.
    hair = bumpy(cx, cy - 2, 22, 19, -25, 205, 14, [5, 3, 6, 2, 5, 4, 3, 6, 2, 5, 4, 6, 3, 5]) + "Z"
    s.path(hair, fill="hair")
    # Face.
    s.path(f"M{cx - 12},{cy - 4} Q{cx - 13},{cy + 14} {cx},{cy + 17} Q{cx + 13},{cy + 14} {cx + 12},{cy - 4} "
           f"Q{cx},{cy - 14} {cx - 12},{cy - 4} Z", fill="base")
    # Ears.
    s.ellipse(cx - 12.5, cy + 2, 2.4, 4, fill="base", sw=1.4)
    s.ellipse(cx + 12.5, cy + 2, 2.4, 4, fill="base", sw=1.4)
    # Wisps of hair at the temples, leaving the high forehead free.
    s.path(f"M{cx - 12.4},{cy + 1} Q{cx - 13},{cy - 6} {cx - 7},{cy - 9} Q{cx - 9},{cy - 5} {cx - 8},{cy - 2} "
           f"Q{cx - 10},{cy - 2} {cx - 12.4},{cy + 1} Z", fill="hair", sw=1.2)
    s.path(f"M{cx + 12.4},{cy + 1} Q{cx + 13},{cy - 6} {cx + 7},{cy - 9} Q{cx + 9},{cy - 5} {cx + 8},{cy - 2} "
           f"Q{cx + 10},{cy - 2} {cx + 12.4},{cy + 1} Z", fill="hair", sw=1.2)
    s.line(f"M{cx - 16},{cy - 10} q-3,-2 -5,1 M{cx + 16},{cy - 10} q3,-2 5,1 M{cx - 6},{cy - 17} q-2,-3 -5,-2 "
           f"M{cx + 6},{cy - 17} q2,-3 5,-2 M{cx},{cy - 19} q0,-3 -2,-4", stroke="hairdark", sw=0.9)
    # Forehead lines, bushy brows.
    s.line(f"M{cx - 6},{cy - 1} Q{cx},{cy - 2.6} {cx + 6},{cy - 1}", sw=0.9)
    s.path(f"M{cx - 9.5},{cy + 3} Q{cx - 5},{cy + 0.2} {cx - 1.8},{cy + 2.6} Q{cx - 5},{cy + 2} {cx - 9.5},{cy + 3} Z",
           fill="hairdark", stroke="detail", sw=1.0)
    s.path(f"M{cx + 9.5},{cy + 3} Q{cx + 5},{cy + 0.2} {cx + 1.8},{cy + 2.6} Q{cx + 5},{cy + 2} {cx + 9.5},{cy + 3} Z",
           fill="hairdark", stroke="detail", sw=1.0)
    eyes(s, cy + 5.6, 4.8, cx)
    # Kind eye bags.
    s.line(f"M{cx - 7},{cy + 7.6} Q{cx - 4.8},{cy + 8.6} {cx - 2.6},{cy + 7.6} "
           f"M{cx + 7},{cy + 7.6} Q{cx + 4.8},{cy + 8.6} {cx + 2.6},{cy + 7.6}", sw=0.8)
    # Nose.
    s.line(f"M{cx - 0.4},{cy + 6} Q{cx - 2.2},{cy + 10.5} {cx - 2.6},{cy + 11} Q{cx},{cy + 12.2} {cx + 2.6},{cy + 11}", sw=1.1)
    # Big mustache.
    s.path(f"M{cx - 9},{cy + 15} Q{cx - 7},{cy + 10.6} {cx},{cy + 11.8} Q{cx + 7},{cy + 10.6} {cx + 9},{cy + 15} "
           f"Q{cx + 4},{cy + 13.4} {cx},{cy + 14.6} Q{cx - 4},{cy + 13.4} {cx - 9},{cy + 15} Z", fill="hair", sw=1.2)
    s.line(f"M{cx - 5},{cy + 12.6} L{cx - 6},{cy + 14.2} M{cx - 2},{cy + 12.4} L{cx - 2.4},{cy + 14} "
           f"M{cx + 2},{cy + 12.4} L{cx + 2.4},{cy + 14} M{cx + 5},{cy + 12.6} L{cx + 6},{cy + 14.2}", stroke="hairdark", sw=0.8)
    s.line(f"M{cx - 2.6},{cy + 16} Q{cx},{cy + 16.8} {cx + 2.6},{cy + 16}", sw=0.9)
    if crown_on:
        crown(s, cx, cy - 17, 13, 6)


def curie(s, cx=50, cy=36, crown_on=True):
    # Bun on top.
    s.ellipse(cx, cy - 17, 8.5, 6, fill="hair", sw=1.8)
    s.line(f"M{cx - 5.5},{cy - 17} Q{cx},{cy - 21.5} {cx + 5.5},{cy - 17} M{cx - 4},{cy - 14.5} Q{cx},{cy - 18} {cx + 4},{cy - 14.5}",
           stroke="hairdark", sw=0.9)
    # Hair volume around the face.
    s.path(f"M{cx - 15},{cy + 8} Q{cx - 19},{cy - 6} {cx - 9},{cy - 12} Q{cx},{cy - 16} {cx + 9},{cy - 12} "
           f"Q{cx + 19},{cy - 6} {cx + 15},{cy + 8} Q{cx + 13},{cy + 12} {cx + 11},{cy + 8} L{cx - 11},{cy + 8} "
           f"Q{cx - 13},{cy + 12} {cx - 15},{cy + 8} Z", fill="hair")
    # Face.
    s.path(f"M{cx - 10.5},{cy - 2} Q{cx - 11.5},{cy + 13} {cx},{cy + 16.5} Q{cx + 11.5},{cy + 13} {cx + 10.5},{cy - 2} "
           f"Q{cx},{cy - 9} {cx - 10.5},{cy - 2} Z", fill="base")
    # Centre parting and waves falling to both sides.
    s.path(f"M{cx},{cy - 10.5} Q{cx - 6},{cy - 10} {cx - 11},{cy + 1} Q{cx - 9},{cy - 5} {cx},{cy - 7} "
           f"Q{cx + 9},{cy - 5} {cx + 11},{cy + 1} Q{cx + 6},{cy - 10} {cx},{cy - 10.5} Z", fill="hair", sw=1.3)
    s.line(f"M{cx - 3},{cy - 9.4} Q{cx - 8},{cy - 7} {cx - 10},{cy - 1} M{cx + 3},{cy - 9.4} Q{cx + 8},{cy - 7} {cx + 10},{cy - 1} "
           f"M{cx - 14},{cy - 3} Q{cx - 16},{cy + 2} {cx - 13},{cy + 6} M{cx + 14},{cy - 3} Q{cx + 16},{cy + 2} {cx + 13},{cy + 6}",
           stroke="hairdark", sw=0.9)
    # Brows, eyes, nose, mouth.
    s.line(f"M{cx - 8},{cy + 2.2} Q{cx - 5},{cy + 0.8} {cx - 2.2},{cy + 2} M{cx + 8},{cy + 2.2} Q{cx + 5},{cy + 0.8} {cx + 2.2},{cy + 2}", sw=1.0)
    eyes(s, cy + 4.8, 4.6, cx)
    s.line(f"M{cx - 0.3},{cy + 5.5} Q{cx - 1.8},{cy + 9.4} {cx - 1.6},{cy + 10} Q{cx},{cy + 10.8} {cx + 1.6},{cy + 10}", sw=1.0)
    s.line(f"M{cx - 3.4},{cy + 13} Q{cx},{cy + 14.2} {cx + 3.4},{cy + 13}", sw=1.1)
    if crown_on:
        coronet(s, cx, cy - 10.5, 13, 4.6)


def newton(s, cx=50, cy=36, crown_on=True):
    # Long curly wig falling to the shoulders.
    curls_r = bumpy(cx + 15, cy + 8, 6, 16, 95, -95, 7, 3.2)
    curls_l = bumpy(cx - 15, cy + 8, 6, 16, -85, -275, 7, 3.2)
    s.path(f"M{cx - 13},{cy - 10} Q{cx},{cy - 21} {cx + 13},{cy - 10} Q{cx + 20},{cy - 4} {cx + 21},{cy + 6} "
           f"L{cx + 20},{cy + 22} Q{cx + 16},{cy + 27} {cx + 11},{cy + 22} L{cx - 11},{cy + 22} "
           f"Q{cx - 16},{cy + 27} {cx - 20},{cy + 22} L{cx - 21},{cy + 6} Q{cx - 20},{cy - 4} {cx - 13},{cy - 10} Z", fill="hair")
    s.path(curls_r, fill="hair", sw=1.3)
    s.path(curls_l, fill="hair", sw=1.3)
    for i in range(4):
        y = cy - 2 + i * 6.5
        s.line(f"M{cx + 13},{y} q3,-3 6,0 M{cx - 13},{y} q-3,-3 -6,0", stroke="hairdark", sw=0.9)
    # Face (long).
    s.path(f"M{cx - 10},{cy - 3} Q{cx - 11},{cy + 14} {cx},{cy + 18} Q{cx + 11},{cy + 14} {cx + 10},{cy - 3} "
           f"Q{cx},{cy - 10} {cx - 10},{cy - 3} Z", fill="base")
    # Wig top over the forehead.
    s.path(f"M{cx - 11},{cy - 1} Q{cx - 9},{cy - 10} {cx},{cy - 11} Q{cx + 9},{cy - 10} {cx + 11},{cy - 1} "
           f"Q{cx + 6},{cy - 6} {cx},{cy - 6} Q{cx - 6},{cy - 6} {cx - 11},{cy - 1} Z", fill="hair", sw=1.3)
    s.line(f"M{cx - 6},{cy - 8.6} q2,-2 4,0 M{cx + 2},{cy - 8.6} q2,-2 4,0", stroke="hairdark", sw=0.8)
    # Features: arched brows, sharp nose, firm mouth.
    s.line(f"M{cx - 8},{cy + 2.4} Q{cx - 5},{cy + 0.4} {cx - 2},{cy + 2} M{cx + 8},{cy + 2.4} Q{cx + 5},{cy + 0.4} {cx + 2},{cy + 2}", sw=1.0)
    eyes(s, cy + 5, 4.6, cx)
    s.line(f"M{cx},{cy + 5} L{cx - 2.4},{cy + 11} Q{cx},{cy + 12} {cx + 1.8},{cy + 11}", sw=1.1)
    s.line(f"M{cx - 3.6},{cy + 14.2} L{cx + 3.6},{cy + 14.2}", sw=1.1)
    if crown_on:
        apple(s, cx + 15, cy - 15, 4.4)


def apple(s, x, y, r):
    s.path(f"M{x},{y - r * 0.6} Q{x + r * 1.2},{y - r * 1.4} {x + r * 1.1},{y + r * 0.2} Q{x + r},{y + r * 1.2} {x},{y + r} "
           f"Q{x - r},{y + r * 1.2} {x - r * 1.1},{y + r * 0.2} Q{x - r * 1.2},{y - r * 1.4} {x},{y - r * 0.6} Z",
           fill="#C8423A", stroke="line", sw=1.2)
    s.line(f"M{x},{y - r * 0.6} Q{x + 0.4},{y - r * 1.3} {x + 1},{y - r * 1.6}", stroke="line", sw=1.1)
    s.path(f"M{x + 0.6},{y - r * 1.2} Q{x + r},{y - r * 1.9} {x + r * 1.3},{y - r * 1.1} Q{x + r * 0.8},{y - r * 0.9} {x + 0.6},{y - r * 1.2} Z",
           fill="#5E9A3C", stroke="line", sw=0.8)


def galileo(s, cx=50, cy=36, crown_on=True, telescope=True):
    if telescope and crown_on:
        # Telescope behind the head, pointing up to the right (a bishop moves diagonally).
        s.path(f"M{cx - 20},{cy + 27} L{cx + 17},{cy - 10} L{cx + 20.5},{cy - 6.5} L{cx - 16.5},{cy + 30.5} Z", fill="#8A5A2E", sw=1.2)
        s.path(f"M{cx + 16},{cy - 11} L{cx + 22},{cy - 17} L{cx + 27},{cy - 12} L{cx + 21},{cy - 6} Z", fill="accent", sw=1.2)
        s.path(f"M{cx + 21.5},{cy - 17.5} L{cx + 24},{cy - 20} L{cx + 29},{cy - 15} L{cx + 26.5},{cy - 12.5} Z", fill="deep", sw=1.2)
    # Hair at sides and back, bald crown.
    s.path(f"M{cx - 13},{cy + 6} Q{cx - 16},{cy - 6} {cx - 9},{cy - 11} Q{cx},{cy - 15} {cx + 9},{cy - 11} "
           f"Q{cx + 16},{cy - 6} {cx + 13},{cy + 6} Z", fill="hairdark")
    # Face.
    s.path(f"M{cx - 11},{cy - 3} Q{cx - 12},{cy + 10} {cx},{cy + 13} Q{cx + 12},{cy + 10} {cx + 11},{cy - 3} "
           f"Q{cx},{cy - 15} {cx - 11},{cy - 3} Z", fill="base")
    s.line(f"M{cx - 5},{cy - 6} Q{cx},{cy - 7.5} {cx + 5},{cy - 6}", sw=0.8)
    # Side hair over the ears.
    s.path(f"M{cx - 11},{cy - 3} Q{cx - 15},{cy + 2} {cx - 12},{cy + 8} Q{cx - 10},{cy + 3} {cx - 10},{cy - 1} Z", fill="hairdark", sw=1.1)
    s.path(f"M{cx + 11},{cy - 3} Q{cx + 15},{cy + 2} {cx + 12},{cy + 8} Q{cx + 10},{cy + 3} {cx + 10},{cy - 1} Z", fill="hairdark", sw=1.1)
    # Full pointed beard.
    s.path(f"M{cx - 11},{cy + 4} Q{cx - 12},{cy + 16} {cx - 5},{cy + 22} Q{cx},{cy + 28} {cx + 5},{cy + 22} "
           f"Q{cx + 12},{cy + 16} {cx + 11},{cy + 4} Q{cx + 8},{cy + 12} {cx + 4},{cy + 12.5} Q{cx},{cy + 11} "
           f"{cx - 4},{cy + 12.5} Q{cx - 8},{cy + 12} {cx - 11},{cy + 4} Z", fill="hairdark")
    s.line(f"M{cx - 6},{cy + 16} q1,3 0,6 M{cx},{cy + 17} q1,3 0,7 M{cx + 6},{cy + 16} q-1,3 0,6", stroke="detail", sw=0.8)
    # Mustache.
    s.path(f"M{cx - 7},{cy + 10.8} Q{cx - 3},{cy + 8} {cx},{cy + 9.2} Q{cx + 3},{cy + 8} {cx + 7},{cy + 10.8} "
           f"Q{cx + 3},{cy + 10} {cx},{cy + 11} Q{cx - 3},{cy + 10} {cx - 7},{cy + 10.8} Z", fill="hairdark", sw=1.0)
    s.line(f"M{cx - 8},{cy + 1.6} Q{cx - 5},{cy - 0.4} {cx - 2},{cy + 1.2} M{cx + 8},{cy + 1.6} Q{cx + 5},{cy - 0.4} {cx + 2},{cy + 1.2}", sw=1.1)
    eyes(s, cy + 4, 4.6, cx)
    s.line(f"M{cx},{cy + 4} L{cx - 1.8},{cy + 8} Q{cx},{cy + 8.8} {cx + 1.6},{cy + 8}", sw=1.0)


def tesla(s, cx=50, cy=36, crown_on=True):
    if crown_on:
        # Lightning bolt beside the head.
        s.path(f"M{cx + 20},{cy - 22} L{cx + 13},{cy - 9} L{cx + 18},{cy - 9} L{cx + 12},{cy + 3} "
               f"L{cx + 24},{cy - 12} L{cx + 19},{cy - 12} L{cx + 25},{cy - 22} Z", fill="accent", sw=1.2)
    # Dark hair swept back, full on top.
    s.path(f"M{cx - 11.6},{cy + 3} Q{cx - 14},{cy - 9} {cx - 7},{cy - 14} Q{cx},{cy - 17.5} {cx + 7},{cy - 14} "
           f"Q{cx + 14},{cy - 9} {cx + 11.6},{cy + 3} Z", fill="hairdark")
    # Long narrow face with a middle-parted hairline.
    s.path(f"M{cx - 10.5},{cy - 1} Q{cx - 11},{cy + 14} {cx},{cy + 18} Q{cx + 11},{cy + 14} {cx + 10.5},{cy - 1} "
           f"Q{cx + 8},{cy - 7} {cx + 3.5},{cy - 7.4} Q{cx + 1},{cy - 7.6} {cx},{cy - 9.6} Q{cx - 1},{cy - 7.6} {cx - 3.5},{cy - 7.4} "
           f"Q{cx - 8},{cy - 7} {cx - 10.5},{cy - 1} Z", fill="base")
    s.line(f"M{cx},{cy - 9.6} L{cx},{cy - 15.6} M{cx - 2},{cy - 10} Q{cx - 7},{cy - 13} {cx - 10},{cy - 6} "
           f"M{cx + 2},{cy - 10} Q{cx + 7},{cy - 13} {cx + 10},{cy - 6}", stroke="deep", sw=0.9)
    s.ellipse(cx - 11, cy + 3.5, 2, 3.6, fill="base", sw=1.3)
    s.ellipse(cx + 11, cy + 3.5, 2, 3.6, fill="base", sw=1.3)
    # Deep-set eyes, straight brows, long nose, thin mustache.
    s.line(f"M{cx - 8},{cy + 2} L{cx - 2},{cy + 2.4} M{cx + 8},{cy + 2} L{cx + 2},{cy + 2.4}", sw=1.3)
    eyes(s, cy + 5, 4.6, cx)
    s.line(f"M{cx - 0.2},{cy + 4} L{cx - 1.8},{cy + 11} Q{cx},{cy + 12} {cx + 1.6},{cy + 11}", sw=1.0)
    s.path(f"M{cx - 6},{cy + 14} Q{cx - 3},{cy + 12} {cx},{cy + 13} Q{cx + 3},{cy + 12} {cx + 6},{cy + 14} "
           f"Q{cx + 3},{cy + 13.4} {cx},{cy + 14} Q{cx - 3},{cy + 13.4} {cx - 6},{cy + 14} Z", fill="hairdark", sw=0.9)
    s.line(f"M{cx - 2.6},{cy + 16.2} L{cx + 2.6},{cy + 16.2}", sw=0.9)


def noether(s, cx=50, cy=36, crown_on=True):
    # Low bun behind the head, showing at the back.
    s.ellipse(cx + 11, cy - 8, 6.5, 5.5, fill="hairdark", sw=1.6)
    # Dark hair, parted in the middle and pulled back.
    s.path(f"M{cx - 13},{cy + 6} Q{cx - 15},{cy - 9} {cx - 6},{cy - 13} Q{cx},{cy - 15} {cx + 6},{cy - 13} "
           f"Q{cx + 15},{cy - 9} {cx + 13},{cy + 6} Z", fill="hairdark")
    # Round face.
    s.path(f"M{cx - 11.5},{cy - 1} Q{cx - 12.5},{cy + 13} {cx},{cy + 16} Q{cx + 12.5},{cy + 13} {cx + 11.5},{cy - 1} "
           f"Q{cx + 9},{cy - 8} {cx + 3},{cy - 8.6} Q{cx + 1},{cy - 9} {cx},{cy - 10.4} Q{cx - 1},{cy - 9} {cx - 3},{cy - 8.6} "
           f"Q{cx - 9},{cy - 8} {cx - 11.5},{cy - 1} Z", fill="base")
    s.line(f"M{cx},{cy - 10.4} L{cx},{cy - 14} M{cx - 2},{cy - 10.6} Q{cx - 8},{cy - 12} {cx - 11},{cy - 3} "
           f"M{cx + 2},{cy - 10.6} Q{cx + 8},{cy - 12} {cx + 11},{cy - 3}", stroke="deep", sw=0.9)
    # Round glasses.
    s.ellipse(cx - 4.9, cy + 4.4, 3.6, 3.3, fill="light", stroke="line", sw=1.2, extra='fill-opacity="0.35"')
    s.ellipse(cx + 4.9, cy + 4.4, 3.6, 3.3, fill="light", stroke="line", sw=1.2, extra='fill-opacity="0.35"')
    s.line(f"M{cx - 1.3},{cy + 4} Q{cx},{cy + 3} {cx + 1.3},{cy + 4} M{cx - 8.5},{cy + 3.8} L{cx - 11.3},{cy + 2.6} "
           f"M{cx + 8.5},{cy + 3.8} L{cx + 11.3},{cy + 2.6}", stroke="line", sw=1.0)
    eyes(s, cy + 4.5, 4.9, cx)
    s.line(f"M{cx - 7.5},{cy + 0.2} Q{cx - 5},{cy - 0.8} {cx - 2.5},{cy + 0.2} M{cx + 7.5},{cy + 0.2} Q{cx + 5},{cy - 0.8} {cx + 2.5},{cy + 0.2}", sw=0.9)
    s.line(f"M{cx - 0.2},{cy + 6.5} Q{cx - 1.6},{cy + 10} {cx - 1.4},{cy + 10.4} Q{cx},{cy + 11} {cx + 1.4},{cy + 10.4}", sw=1.0)
    # Warm smile.
    s.line(f"M{cx - 4},{cy + 12.6} Q{cx},{cy + 15} {cx + 4},{cy + 12.6}", sw=1.2)
    if crown_on:
        coronet(s, cx, cy - 11, 13, 4.6)
        star(s, cx, cy - 20.5, 3.2)


def star(s, cx, cy, r):
    pts = []
    for i in range(10):
        a = math.radians(-90 + i * 36)
        rr = r if i % 2 == 0 else r * 0.45
        pts.append(f"{cx + rr * math.cos(a):.2f},{cy + rr * math.sin(a):.2f}")
    s.path("M" + " L".join(pts) + " Z", fill="accent", sw=1.0)


def atom(s, cx=50, cy=40, r=24):
    for rot in (0, 60, 120):
        s.add(f'<ellipse cx="{cx}" cy="{cy}" rx="{r}" ry="{r * 0.36:.2f}" fill="none" stroke="{s.p["line"]}" '
              f'stroke-width="4.2" transform="rotate({rot} {cx} {cy})"/>')
        s.add(f'<ellipse cx="{cx}" cy="{cy}" rx="{r}" ry="{r * 0.36:.2f}" fill="none" stroke="{s.p["shade"]}" '
              f'stroke-width="2.0" transform="rotate({rot} {cx} {cy})"/>')
    for rot in (0, 60, 120):
        a = math.radians(rot)
        ex = cx + r * math.cos(a)
        ey = cy + r * math.sin(a)
        s.ellipse(f"{ex:.2f}", f"{ey:.2f}", 2.8, 2.8, fill="accent", sw=1.2)
    s.ellipse(cx, cy, 7, 7, fill="base", sw=2.0)
    s.ellipse(cx - 2, cy - 2, 2.2, 2.2, fill="light", stroke="none", sw=0)


# ------------------------------------------------------------------ pieces

HEAD_ZOOM = "translate(50 43) scale(1.14) translate(-50 -40)"
MEDAL_ZOOM = "translate(50 50) scale(1.3) translate(-50 -50)"


def bust(kind, color):
    s = Svg(PALETTES[color])
    g = GLYPHS[kind]
    if kind == "P":
        # Small plinth with an atom on a short column.
        s.path("M26,95 Q26,90 32,89 L68,89 Q74,90 74,95 Z", fill="shade")
        s.path("M34,89 L37,78 L63,78 L66,89 Z", fill="base")
        s.path("M44,78 L46,64 L54,64 L56,78 Z", fill="shade")
        s.text(50, 94.5, g, 9)
        atom(s, 50, 44, 22)
        return s
    if kind == "K":
        shoulders(s, "shade", "v")
        neck(s, 48, 60, 6.5)
        s.group(HEAD_ZOOM)
        einstein(s, 50, 34)
        s.end()
        plinth(s, g)
    elif kind == "Q":
        shoulders(s, "shade", "high")
        neck(s, 48, 58, 5.5)
        s.group(HEAD_ZOOM)
        curie(s, 50, 34)
        s.end()
        plinth(s, g)
    elif kind == "A":
        shoulders(s, "shade", "v")
        # Brooch at the collar.
        neck(s, 48, 58, 5.5)
        s.group(HEAD_ZOOM)
        noether(s, 50, 35)
        s.end()
        plinth(s, g)
    elif kind == "N":
        shoulders(s, "shade", None)
        neck(s, 48, 58, 5.5)
        # Cravat.
        s.path("M43,56 Q50,60 57,56 L56,64 Q50,70 44,64 Z", fill="light")
        s.group(HEAD_ZOOM)
        newton(s, 50, 34)
        s.end()
        plinth(s, g)
    elif kind == "B":
        s.group(HEAD_ZOOM)
        galileo(s, 50, 34, telescope=True)
        s.end()
        shoulders(s, "shade", None)
        # Flat white collar (falling band) and the beard over it.
        s.path("M38,57 Q50,64 62,57 L64,64 Q50,70 36,64 Z", fill="light")
        s.group(HEAD_ZOOM)
        galileo(s, 50, 34, telescope=False)
        s.end()
        plinth(s, g)
    elif kind == "R":
        shoulders(s, "shade", "high")
        s.path("M47,62 L50,59 L53,62 L50,70 Z", fill="deep", sw=1.0)  # tie
        neck(s, 48, 57, 5.5)
        s.group(HEAD_ZOOM)
        tesla(s, 50, 34)
        s.end()
        plinth(s, g, tower=True)
    return s


def head(kind, color):
    s = Svg(PALETTES[color])
    # Medallion.
    s.ellipse(50, 52, 45, 45, fill="shade", sw=2.4)
    s.ellipse(50, 52, 39, 39, fill="none", stroke="deep", sw=1.2)
    s.group(MEDAL_ZOOM)
    if kind == "P":
        atom(s, 50, 50, 20)
    elif kind == "K":
        einstein(s, 50, 50)
    elif kind == "Q":
        curie(s, 50, 52)
    elif kind == "A":
        noether(s, 50, 53)
    elif kind == "N":
        newton(s, 50, 48)
    elif kind == "B":
        galileo(s, 50, 48)
    elif kind == "R":
        tesla(s, 50, 50)
    s.end()
    # Chess symbol badge.
    s.ellipse(80, 82, 11, 11, fill="base", sw=1.8)
    s.text(80, 87 if kind != "A" else 85.5, GLYPHS[kind], 13 if kind != "A" else 8.5, fill="detail")
    return s


def main():
    os.makedirs(OUT_RES, exist_ok=True)
    os.makedirs(OUT_SVG, exist_ok=True)
    for style, fn in (("physbust", bust), ("physhead", head)):
        for color in "wb":
            for kind in "KQRBNPA":
                svg = fn(kind, color).render()
                name = f"{style}_{color}{kind.lower()}"
                svg_path = os.path.join(OUT_SVG, name + ".svg")
                with open(svg_path, "w") as f:
                    f.write(svg)
                png = os.path.join(OUT_RES, f"piece_{name}.png")
                subprocess.run(["rsvg-convert", "-w", str(SIZE), "-h", str(SIZE), svg_path, "-o", png], check=True)
    print("done")


if __name__ == "__main__":
    sys.exit(main())
