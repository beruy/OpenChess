#!/usr/bin/env python3
"""
Prepares the Nobel laureate pieces. With 230 laureates, a picture for every person, role and
colour would be far too big, so only the busts are shipped: the app puts the crown on the
head and the emblem on the plinth while it runs (see data/Nobel.kt).

Input:
  tools/nobel_parts/bust_ivory_<id>.png, bust_bronze_<id>.png   (ids from nobel_laureates.csv)
  tools/nobel_parts/pawn_{ivory|bronze}_{medal|nobel|star|atom}.png, crown_*.png, emblem_*.png
                          (optional; the source pictures are not kept in git, see README.md there)
  tools/collector_parts/  crowns, emblems, atom pawns, and the busts of Einstein, Curie, Bohr
                          and Goeppert Mayer, used when the Nobel folder has none for them.
Output:
  app/src/main/res/drawable-nodpi/nobel_*.webp
  app/src/main/java/com/berna/openchess/data/NobelArt.kt  (pictures plus where each head is)
"""
import csv
import glob
import json
import os

import numpy as np
from PIL import Image
from scipy import ndimage

import collector_pieces as cp

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
NOBEL_PARTS = os.path.join(ROOT, "tools", "nobel_parts")
COLLECTOR_PARTS = os.path.join(ROOT, "tools", "collector_parts")
OUT = os.path.join(ROOT, "app", "src", "main", "res", "drawable-nodpi")
KOTLIN = os.path.join(ROOT, "app", "src", "main", "java", "com", "berna", "openchess", "data", "NobelArt.kt")

# Laureates already drawn for the collector sets.
FALLBACK = {"albert_einstein": "einstein", "marie_curie": "curie", "niels_bohr": "bohr",
            "maria_goeppert_mayer": "goeppert"}


# Short names that fit two laureates: the better known one is meant (the other is drawn
# with a longer name, such as "pierrecurie" or "aagebohr").
PREFERRED = {"curie": "marie_curie", "bohr": "niels_bohr",
             # The first part of a two-part surname on its own.
             "goeppert": "maria_goeppert_mayer", "kamerlingh": "heike_kamerlingh_onnes"}


def laureates():
    with open(os.path.join(ROOT, "tools", "nobel_laureates.csv"), encoding="utf-8") as f:
        return [(row["id"], row["name"]) for row in csv.DictReader(f)]


def laureate_ids():
    return [i for i, _ in laureates()]


def letters(s):
    import unicodedata
    s = unicodedata.normalize("NFKD", s).encode("ascii", "ignore").decode().lower()
    return "".join(ch for ch in s if ch.isalnum())


def name_keys():
    """Every short form a laureate's picture might be named by: id, full name, surname, first name + surname."""
    keys = {}
    for pid, name in laureates():
        words = [w for w in name.replace(".", " ").split() if w and w not in ("Jr",)]
        forms = {pid, letters(pid), letters(name), letters(words[-1]), letters(words[0] + words[-1])}

        # Surnames of more than one word: "van der Waals", "de Broglie", "Goeppert Mayer", "Kamerlingh Onnes".
        for k in range(2, min(4, len(words)) + 1):
            forms.add(letters("".join(words[-k:])))
        for f in forms:
            keys.setdefault(f, set()).add(pid)
    return keys


def resolve(raw, keys):
    """The laureate id a file name means, or None (with the reason)."""
    k = letters(raw)
    if raw in dict(laureates()):
        return raw, None
    if k in PREFERRED:
        return PREFERRED[k], None
    found = keys.get(k, set())
    if len(found) == 1:
        return next(iter(found)), None
    return None, ("several laureates: " + ", ".join(sorted(found))) if found else "no laureate by that name"


def manifest_files():
    """Bust files listed in tools/nobel_parts/manifest.json, matched to laureate ids by prize year
    and name (the package writes names in full, such as "Albert Abraham Michelson")."""
    path = os.path.join(NOBEL_PARTS, "manifest.json")
    if not os.path.exists(path):
        return {}, []
    with open(path, encoding="utf-8") as f:
        manifest = json.load(f)
    by_year = {}
    with open(os.path.join(ROOT, "tools", "nobel_laureates.csv"), encoding="utf-8") as f:
        for row in csv.DictReader(f):
            for year in row["nobel_year"].replace(" and ", ",").split(","):
                by_year.setdefault(year.strip(), {})[row["id"]] = row["name"]

    def score(full, name):
        words = [w for w in name.replace(".", " ").split() if w != "Jr"]
        return 4 * (letters(name) == full) + 2 * (letters(words[-1]) in full) + full.startswith(letters(words[0]))

    out, problems = {}, []
    for entry in manifest.get("laureates", []):
        full = letters(entry["name"])
        found = {}
        for year in entry.get("physicsYears", [entry.get("physicsYear")]):
            found.update(by_year.get(str(year), {}))
        ranked = sorted(found.items(), key=lambda kv: score(full, kv[1]), reverse=True)
        best = [score(full, name) for _, name in ranked[:2]]
        if not ranked or best[0] < 2 or (len(best) > 1 and best[0] == best[1]):
            problems.append(f"{entry['name']} ({entry.get('physicsYears')}): no single laureate matches")
            continue
        for material in ("ivory", "bronze"):
            file = os.path.join(NOBEL_PARTS, entry.get(material, ""))
            if entry.get(material) and os.path.exists(file):
                out.setdefault(ranked[0][0], {})[material] = file
    return out, problems


def nobel_files():
    """Bust files in tools/nobel_parts, by laureate id: {id: {"ivory": path, "bronze": path}}."""
    out, problems = manifest_files()
    if not os.path.isdir(NOBEL_PARTS):
        return out, problems
    listed = {p for m in out.values() for p in m.values()}
    keys = name_keys()
    for path in sorted(glob.glob(os.path.join(NOBEL_PARTS, "bust_*_*.png"))):
        if path in listed:
            continue
        stem = os.path.basename(path)[:-4]
        _, material, raw = stem.split("_", 2)
        pid, why = resolve(raw, keys)
        if pid is None:
            problems.append(f"{os.path.basename(path)}: {why}")
            continue
        out.setdefault(pid, {}).setdefault(material, path)
    return out, problems


def find_bust(pid, material, files):
    if material in files.get(pid, {}):
        return files[pid][material]
    if pid in FALLBACK:
        return os.path.join(COLLECTOR_PARTS, f"bust_{material}_{FALLBACK[pid]}.png")
    return None


def find_pawn(material):
    """A Nobel medal if drawn, else a star or an atom from the Nobel parts, else the collector atom."""
    # "nobel" is the name the medal pawns came with.
    for kind, name in (("medal", "medal"), ("medal", "nobel"), ("star", "star"), ("atom", "atom")):
        p = os.path.join(NOBEL_PARTS, f"pawn_{material}_{name}.png")
        if os.path.exists(p):
            return p, kind
    return os.path.join(COLLECTOR_PARTS, f"pawn_{material}_atom.png"), "atom"


def part(name):
    """A crown or emblem drawn for the Nobel series, else the collector one."""
    p = os.path.join(NOBEL_PARTS, name + ".png")
    return Image.open(p).convert("RGBA") if os.path.exists(p) else cp.part(name)


def main_body(img):
    """The bust alone, without the medal (upper left) or the person's sign (upper right),
    which are drawn as separate shapes: only the largest shape is kept, for measuring."""
    rgba = np.array(img)
    a = rgba[:, :, 3] > 24
    labels, n = ndimage.label(a)
    if n <= 1:
        return img
    sizes = ndimage.sum(a, labels, range(1, n + 1))
    keep = ndimage.binary_dilation(labels == int(np.argmax(sizes)) + 1, iterations=3)
    rgba[~keep] = 0
    return Image.fromarray(rgba)


def save_webp(img, name, size=None):
    if size:
        img = img.resize(size, Image.LANCZOS)
    img.save(os.path.join(OUT, name + ".webp"), "WEBP", quality=88, method=6)


def cropped(img, max_side):
    img = img.crop(img.getchannel("A").getbbox())
    k = max_side / max(img.size)
    return img.resize((round(img.width * k), round(img.height * k)), Image.LANCZOS)


def main():
    for old in glob.glob(os.path.join(OUT, "nobel_*.webp")):
        os.remove(old)
    files, unknown = nobel_files()
    busts = []
    for pid in laureate_ids():
        paths = [find_bust(pid, m, files) for m in ("ivory", "bronze")]
        if not all(paths):
            continue
        geo = []
        for colour, path in zip("wb", paths):
            img = Image.open(path).convert("RGBA").resize((512, 512), Image.LANCZOS)
            top, cx, width = cp.head_geometry(main_body(img))
            save_webp(img, f"nobel_bust_{colour}_{pid}", (256, 256))
            geo.append((top, cx, width))
        busts.append((pid, geo))
    half = [pid for pid, m in files.items() if len(m) < 2]

    for role, name in (("k", "crown_king"), ("q", "crown_queen"), ("a", "crown_super")):
        save_webp(cropped(part(name), 240), f"nobel_crown_{role}")
    for role in "kqrbnap":
        save_webp(cropped(part("emblem_" + role), 128), f"nobel_emblem_{role}")
    pawn_kinds = []
    for colour, material in (("w", "ivory"), ("b", "bronze")):
        path, kind = find_pawn(material)
        pawn_kinds.append(kind)
        pawn = Image.open(path).convert("RGBA").resize((512, 512), Image.LANCZOS)
        cp.emblem_on_plinth(pawn, "p")
        save_webp(pawn, f"nobel_pawn_{colour}", (256, 256))
    medal = pawn_kinds == ["medal", "medal"]

    with open(KOTLIN, "w", encoding="utf-8") as f:
        f.write("package com.berna.openchess.data\n\nimport com.berna.openchess.R\n\n")
        f.write("/**\n * Generated by tools/nobel_pieces.py: the Nobel busts that have been drawn, with the top of\n")
        f.write(" * each head, its centre and its width (in a 512-pixel square), for placing the crown.\n */\n")
        f.write("object NobelArt {\n")
        f.write("    class Bust(val res: Int, val top: Float, val cx: Float, val width: Float)\n\n")
        f.write("    private val busts: Map<String, Array<Bust>> = mapOf(\n")
        rows = []
        for pid, geo in busts:
            parts = [f"Bust(R.drawable.nobel_bust_{c}_{pid}, {g[0]}f, {g[1]:.1f}f, {g[2]}f)" for c, g in zip("wb", geo)]
            rows.append(f'        "{pid}" to arrayOf({parts[0]}, {parts[1]})')
        f.write(",\n".join(rows))
        f.write("\n    )\n\n")
        f.write("    /** Ids of the laureates that have pictures, in the order of the list (by year). */\n")
        f.write("    val available: List<String> = NobelLaureates.all.map { it.id }.filter { it in busts }\n\n")
        f.write("    fun has(id: String): Boolean = id in busts\n\n")
        f.write("    /** [color] 0 = White (ivory), 1 = Black (bronze). */\n")
        f.write("    fun bust(id: String, color: Int): Bust? = busts[id]?.get(color)\n\n")
        f.write("    fun crown(role: Char): Int = when (role) {\n")
        f.write("        'k' -> R.drawable.nobel_crown_k\n        'q' -> R.drawable.nobel_crown_q\n        else -> R.drawable.nobel_crown_a\n    }\n\n")
        f.write("    fun emblem(role: Char): Int = when (role) {\n")
        for r in "kqrbna":
            f.write(f"        '{r}' -> R.drawable.nobel_emblem_{r}\n")
        f.write("        else -> R.drawable.nobel_emblem_p\n    }\n\n")
        f.write("    fun pawn(color: Int): Int = if (color == 0) R.drawable.nobel_pawn_w else R.drawable.nobel_pawn_b\n")
        f.write(f"\n    /** What the pawns show, White then Black: medal, star or atom. */\n")
        f.write(f'    val PAWNS = listOf("{pawn_kinds[0]}", "{pawn_kinds[1]}")\n}}\n')
    total = sum(os.path.getsize(p) for p in glob.glob(os.path.join(OUT, "nobel_*.webp")))
    print(f"{len(busts)} laureates with pictures, pawns {pawn_kinds}, {total / 1e6:.2f} MB")
    if half:
        print("only one colour drawn (left out):", ", ".join(sorted(half)))
    if unknown:
        print("files not matched to a laureate:")
        for u in unknown:
            print("  " + u)


if __name__ == "__main__":
    main()
