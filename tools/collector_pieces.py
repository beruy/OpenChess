#!/usr/bin/env python3
"""
Builds the "collector" physicist pieces from the 40 parts in tools/collector_parts/
(busts without crowns, pawns, crowns and plinth emblems, drawn with ChatGPT).

For every physicist, role and colour it puts the right crown on the head and the right
emblem on the plinth, then makes a round medallion version from the same bust.

Output:
  app/src/main/res/drawable-nodpi/piece_col_<style>_<person>_<role>_<w|b>.webp
  app/src/main/res/drawable-nodpi/piece_col_<style>_<star|atom>_<w|b>.webp
  app/src/main/java/com/berna/openchess/data/CollectorArt.kt
style: b = bust, h = medallion (head). role: k q r b n a.

Usage: python3 tools/collector_pieces.py [--preview sheet.png]
"""
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter
from scipy import ndimage

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PARTS = os.path.join(ROOT, "tools", "collector_parts")
OUT = os.path.join(ROOT, "app", "src", "main", "res", "drawable-nodpi")
KOTLIN = os.path.join(ROOT, "app", "src", "main", "java", "com", "berna", "openchess", "data", "CollectorArt.kt")

PEOPLE = ["meitner", "wu", "rubin", "goeppert", "curie", "noether", "bellburnell",
          "einstein", "newton", "galileo", "tesla", "bohr", "maxwell"]
ROLES = "kqrbna"
CROWN = {"k": "crown_king", "q": "crown_queen", "a": "crown_super"}
FINAL = 256

_cache = {}


def part(name):
    if name not in _cache:
        _cache[name] = Image.open(os.path.join(PARTS, name + ".png")).convert("RGBA")
    return _cache[name]


def material(colour):
    return "ivory" if colour == "w" else "bronze"


# ------------------------------------------------------------------ measuring a bust

def split_sign(bust):
    """Separates the person's small sign (upper right) from the bust. Returns (body, sign or None, sign box)."""
    a = np.array(bust)[:, :, 3] > 24
    labels, n = ndimage.label(a)
    if n <= 1:
        return bust, None, None
    sizes = ndimage.sum(a, labels, range(1, n + 1))
    main = int(np.argmax(sizes)) + 1
    body = np.array(bust).copy()
    sign = np.zeros_like(body)
    box = None
    for i in range(1, n + 1):
        if i == main:
            continue
        ys, xs = np.where(labels == i)
        # Only blobs in the upper right are signs; tiny specks elsewhere stay with the body.
        if xs.mean() < 330 or ys.mean() > 300 or sizes[i - 1] < 30:
            continue
        mask = labels == i
        # Take the soft edge around the blob too.
        mask = ndimage.binary_dilation(mask, iterations=3)
        sign[mask] = body[mask]
        body[mask] = 0
        b = (xs.min(), ys.min(), xs.max(), ys.max())
        box = b if box is None else (min(box[0], b[0]), min(box[1], b[1]), max(box[2], b[2]), max(box[3], b[3]))
    if box is None:
        return bust, None, None
    return Image.fromarray(body), Image.fromarray(sign), box


def head_geometry(body):
    """Top of the head and its centre and width a little below the top."""
    a = np.array(body)[:, :, 3] > 128
    rows = np.where(a[:, 90:390].any(axis=1))[0]
    top = int(rows.min())
    y = top + 45
    xs = np.where(a[y, 90:390])[0] + 90
    cx = (xs.min() + xs.max()) / 2
    width = xs.max() - xs.min()
    return top, cx, width


# ------------------------------------------------------------------ pieces

def paste_scaled(canvas, img, box_w, box_h, cx, cy=None, bottom=None):
    """Scales img (cropped to its alpha box) to fit box_w x box_h and pastes it centred on cx."""
    bb = img.getchannel("A").getbbox()
    img = img.crop(bb)
    s = min(box_w / img.width, box_h / img.height)
    img = img.resize((max(1, round(img.width * s)), max(1, round(img.height * s))), Image.LANCZOS)
    x = round(cx - img.width / 2)
    y = round(bottom - img.height) if bottom is not None else round(cy - img.height / 2)
    canvas.alpha_composite(img, (x, y))
    return img.size


def crown_on(canvas, role, top, cx, width):
    if role not in CROWN:
        return
    crown = part(CROWN[role])
    w = float(np.clip(width * 0.78, 128, 172))
    bb = crown.getchannel("A").getbbox()
    c = crown.crop(bb)
    s = w / c.width
    c = c.resize((round(c.width * s), round(c.height * s)), Image.LANCZOS)
    # The crown sits on the hair: its rim a little below the top of the head.
    canvas.alpha_composite(c, (round(cx - c.width / 2), round(top + 30 - c.height)))


def emblem_on_plinth(canvas, role):
    paste_scaled(canvas, part("emblem_" + role), 76, 54, 256, cy=440)


def bust_piece(person, role, colour):
    bust = part(f"bust_{material(colour)}_{person}")
    body, sign, _ = split_sign(bust)
    top, cx, width = head_geometry(body)
    canvas = Image.new("RGBA", (512, 512), (0, 0, 0, 0))
    canvas.alpha_composite(bust)
    crown_on(canvas, role, top, cx, width)
    emblem_on_plinth(canvas, role)
    return canvas


def pawn_piece(kind, colour):
    canvas = part(f"pawn_{material(colour)}_{kind}").copy()
    emblem_on_plinth(canvas, "p")
    return canvas


# ------------------------------------------------------------------ medallions

GOLD = [(0.00, (110, 78, 32)), (0.18, (196, 150, 72)), (0.42, (255, 226, 160)),
        (0.62, (186, 132, 62)), (0.82, (239, 207, 138)), (1.00, (120, 88, 40))]


def gold_at(t):
    for (t0, c0), (t1, c1) in zip(GOLD, GOLD[1:]):
        if t <= t1:
            f = (t - t0) / (t1 - t0)
            return tuple(round(a + (b - a) * f) for a, b in zip(c0, c1))
    return GOLD[-1][1]


def ring(size, centre, r_out, r_in):
    """A gold ring with a diagonal sheen, drawn at twice the size and scaled down."""
    k = 2
    img = Image.new("RGBA", (size * k, size * k), (0, 0, 0, 0))
    yy, xx = np.mgrid[0:size * k, 0:size * k].astype(np.float32) / k
    d = np.hypot(xx - centre[0], yy - centre[1])
    mask = (d <= r_out) & (d >= r_in)
    t = np.clip(((xx - centre[0]) + (yy - centre[1]) + 2 * r_out) / (4 * r_out), 0, 1)
    # Bevel: brighter in the middle of the band.
    band = 1 - np.abs((d - (r_in + r_out) / 2) / ((r_out - r_in) / 2))
    arr = np.zeros((size * k, size * k, 4), np.uint8)
    lut = np.array([gold_at(i / 255) for i in range(256)], np.float32)
    col = lut[(t * 255).astype(int)] * (0.72 + 0.38 * np.clip(band, 0, 1))[..., None]
    arr[..., :3] = np.clip(col, 0, 255).astype(np.uint8)
    arr[..., 3] = np.where(mask, 255, 0).astype(np.uint8)
    return Image.fromarray(arr).resize((size, size), Image.LANCZOS)


DISC = {"w": ((238, 230, 212), (206, 194, 168)), "b": ((74, 62, 52), (40, 33, 28))}


def disc(size, centre, r, colour):
    yy, xx = np.mgrid[0:size, 0:size].astype(np.float32)
    d = np.hypot(xx - centre[0], yy - centre[1])
    inner, outer = DISC[colour]
    t = np.clip(d / r, 0, 1)[..., None]
    rgb = np.array(inner, np.float32) * (1 - t) + np.array(outer, np.float32) * t
    arr = np.zeros((size, size, 4), np.uint8)
    arr[..., :3] = rgb.astype(np.uint8)
    arr[..., 3] = np.where(d <= r + 0.5, 255, 0)
    return Image.fromarray(arr).filter(ImageFilter.GaussianBlur(0.6))


MC = (256, 286)   # medallion centre
MR = 176          # outer radius of the ring
MRI = 154         # inner radius


def medallion_base(colour):
    canvas = Image.new("RGBA", (512, 512), (0, 0, 0, 0))
    shadow = Image.new("RGBA", (512, 512), (0, 0, 0, 0))
    ImageDraw.Draw(shadow).ellipse((MC[0] - MR, MC[1] - MR + 8, MC[0] + MR, MC[1] + MR + 8), fill=(0, 0, 0, 90))
    canvas.alpha_composite(shadow.filter(ImageFilter.GaussianBlur(8)))
    canvas.alpha_composite(disc(512, MC, MRI + 2, colour))
    return canvas


def circle_mask(size, centre, r):
    m = Image.new("L", (size * 2, size * 2), 0)
    ImageDraw.Draw(m).ellipse(((centre[0] - r) * 2, (centre[1] - r) * 2, (centre[0] + r) * 2, (centre[1] + r) * 2), fill=255)
    return m.resize((size, size), Image.LANCZOS)


def medallion_finish(canvas, role, portrait):
    """Portrait (already placed on a 512 canvas) is clipped to the disc, then ring, crown and emblem."""
    clip = circle_mask(512, MC, MRI)
    a = np.minimum(np.array(portrait.getchannel("A")), np.array(clip))
    portrait.putalpha(Image.fromarray(a))
    canvas.alpha_composite(portrait)
    canvas.alpha_composite(ring(512, MC, MR, MRI))
    if role in CROWN:
        crown = part(CROWN[role])
        c = crown.crop(crown.getchannel("A").getbbox())
        s = 190 / c.width
        c = c.resize((round(c.width * s), round(c.height * s)), Image.LANCZOS)
        canvas.alpha_composite(c, (round(MC[0] - c.width / 2), round(MC[1] - MR + 26 - c.height)))
    # Emblem badge at the bottom of the ring, on a small dark plate so it reads on both colours.
    plate = Image.new("RGBA", (512, 512), (0, 0, 0, 0))
    by = MC[1] + MR - 12
    ImageDraw.Draw(plate).ellipse((MC[0] - 44, by - 44, MC[0] + 44, by + 44), fill=(36, 30, 24, 255))
    canvas.alpha_composite(plate.filter(ImageFilter.GaussianBlur(0.8)))
    canvas.alpha_composite(ring(512, (MC[0], by), 46, 40))
    paste_scaled(canvas, part("emblem_" + role), 58, 58, MC[0], cy=by)
    return canvas


def medallion_piece(person, role, colour):
    bust = part(f"bust_{material(colour)}_{person}")
    body, sign, sbox = split_sign(bust)
    top, cx, width = head_geometry(body)
    # Head and shoulders, enlarged so the face fills the disc.
    s = 1.25
    focus = (cx, top + 120)
    big = body.resize((round(512 * s), round(512 * s)), Image.LANCZOS)
    portrait = Image.new("RGBA", (512, 512), (0, 0, 0, 0))
    portrait.alpha_composite(big, (round(MC[0] - focus[0] * s), round(MC[1] + 10 - focus[1] * s)))
    canvas = medallion_finish(medallion_base(colour), role, portrait)
    if sign is not None:
        # The person's sign on a small badge on the ring, upper right.
        sc = sign.crop((sbox[0] - 4, sbox[1] - 4, sbox[2] + 5, sbox[3] + 5))
        bx, by = MC[0] + 140, MC[1] - 84
        plate = Image.new("RGBA", (512, 512), (0, 0, 0, 0))
        ImageDraw.Draw(plate).ellipse((bx - 40, by - 40, bx + 40, by + 40), fill=DISC[colour][0] + (255,))
        canvas.alpha_composite(plate.filter(ImageFilter.GaussianBlur(0.8)))
        canvas.alpha_composite(ring(512, (bx, by), 42, 36))
        paste_scaled(canvas, sc, 54, 54, bx, cy=by)
    return canvas


def medallion_pawn(kind, colour):
    pawn = part(f"pawn_{material(colour)}_{kind}")
    # Only the symbol, not its plinth.
    sym = pawn.crop((0, 0, 512, 262 if kind == "star" else 272))
    portrait = Image.new("RGBA", (512, 512), (0, 0, 0, 0))
    paste_scaled(portrait, sym, 220, 230, MC[0], cy=MC[1] - 8)
    return medallion_finish(medallion_base(colour), "p", portrait)


# ------------------------------------------------------------------ output

def save(img, name):
    img = img.resize((FINAL, FINAL), Image.LANCZOS)
    img.save(os.path.join(OUT, name + ".webp"), "WEBP", quality=88, method=6)
    return img


def main():
    preview = sys.argv[sys.argv.index("--preview") + 1] if "--preview" in sys.argv else None
    entries = []
    shown = []
    for style, make, makepawn in (("b", bust_piece, pawn_piece), ("h", medallion_piece, medallion_pawn)):
        for person in PEOPLE:
            for role in ROLES:
                for colour in "wb":
                    name = f"piece_col_{style}_{person}_{role}_{colour}"
                    img = save(make(person, role, colour), name)
                    entries.append((f"{style}_{person}_{role}_{colour}", name))
                    if person in ("einstein", "curie", "noether", "newton") and colour == ("w" if person != "newton" else "b"):
                        shown.append(img)
        for kind in ("star", "atom"):
            for colour in "wb":
                name = f"piece_col_{style}_{kind}_{colour}"
                img = save(makepawn(kind, colour), name)
                entries.append((f"{style}_{kind}_p_{colour}", name))
                shown.append(img)
    with open(KOTLIN, "w") as f:
        f.write("package com.berna.openchess.data\n\nimport com.berna.openchess.R\n\n")
        f.write("/** Generated by tools/collector_pieces.py: collector pieces by \"style_person_role_colour\" (pawns: star or atom). */\n")
        f.write("object CollectorArt {\n    private val pictures: Map<String, Int> = mapOf(\n")
        f.write(",\n".join(f'        "{k}" to R.drawable.{v}' for k, v in entries))
        f.write("\n    )\n\n")
        f.write("    fun drawable(style: Char, person: String, role: Char, colour: Char): Int =\n")
        f.write("        pictures[\"${style}_${person}_${role}_${colour}\"] ?: pictures.getValue(\"${style}_einstein_${role}_${colour}\")\n}\n")
    total = sum(os.path.getsize(os.path.join(OUT, v + ".webp")) for _, v in entries)
    print(f"{len(entries)} pictures, {total / 1e6:.1f} MB")
    if preview:
        cols = 12
        rows = (len(shown) + cols - 1) // cols
        sheet = Image.new("RGBA", (cols * 160, rows * 160), (52, 104, 92, 255))
        for i, im in enumerate(shown):
            sheet.alpha_composite(im.resize((160, 160), Image.LANCZOS), ((i % cols) * 160, (i // cols) * 160))
        sheet.save(preview)


if __name__ == "__main__":
    main()
