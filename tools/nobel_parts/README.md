# Nobel laureate busts

The drawings come from `OpenChess-Nobel-1901-2026.zip` (230 laureates, 1901–2026). Unzip it here
to rebuild the pieces; the PNGs are not kept in git because only the WebP files the script makes
go into the app. `manifest.json` from the package is kept, for the names and years behind each file.

    bust_ivory_<name>.png  bust_bronze_<name>.png   (512×512, transparent; medal upper left, sign upper right)
    pawn_{ivory|bronze}_{nobel|star|atom}.png      (the medal pawn is used when present)
    crown_*.png  emblem_*.png                       (used instead of the collector ones when present)

File names may be a laureate's id from `../nobel_laureates.csv` or their name written without
spaces (such as `wilhelmconradrontgen`). Then run `python3 tools/nobel_pieces.py`; it lists any
file it cannot match to a laureate. Laureates without drawings are left out of the picker.
