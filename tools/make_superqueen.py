#!/usr/bin/env python3
"""
Makes the super queen (queen + knight) picture for each ready-made piece set:
the set's own queen with its knight on a small round badge, so the piece reads as
"a queen that also jumps like a knight". The Physics sets draw their own (Emmy Noether,
see physicists.py). Run from the project folder: python3 tools/make_superqueen.py
"""
import os

from PIL import Image, ImageDraw

RES = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "app", "src", "main", "res", "drawable-nodpi")
SETS = ["cburnett", "merida", "chessnut", "fantasy"]


def main():
    for s in SETS:
        for c in "wb":
            queen = Image.open(os.path.join(RES, f"piece_{s}_{c}q.png")).convert("RGBA")
            knight = Image.open(os.path.join(RES, f"piece_{s}_{c}n.png")).convert("RGBA")
            size = queen.size[0]
            out = queen.resize((int(size * 0.9), int(size * 0.9)), Image.LANCZOS)
            canvas = Image.new("RGBA", queen.size, (0, 0, 0, 0))
            canvas.alpha_composite(out, (0, int(size * 0.02)))
            # Badge with the knight at the lower right.
            b = int(size * 0.46)
            badge = Image.new("RGBA", (b, b), (0, 0, 0, 0))
            d = ImageDraw.Draw(badge)
            fill = (248, 244, 236, 255) if c == "w" else (60, 54, 48, 255)
            ring = (40, 36, 32, 255) if c == "w" else (230, 222, 210, 255)
            d.ellipse((2, 2, b - 3, b - 3), fill=fill, outline=ring, width=max(3, b // 22))
            k = knight.resize((int(b * 0.78), int(b * 0.78)), Image.LANCZOS)
            badge.alpha_composite(k, ((b - k.size[0]) // 2, (b - k.size[1]) // 2))
            canvas.alpha_composite(badge, (size - b, size - b))
            canvas.save(os.path.join(RES, f"piece_{s}_{c}a.png"))
    print("done")


if __name__ == "__main__":
    main()
