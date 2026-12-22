# Nobel laureate busts

Put the drawings here, named with the ids in `../nobel_laureates.csv`:

    bust_ivory_<id>.png   bust_bronze_<id>.png   (512×512, transparent, no crown, plain plinth)
    pawn_ivory_medal.png  pawn_bronze_medal.png  (optional: a Nobel medal on the plinth)

Then run `python3 tools/nobel_pieces.py`. Laureates without drawings are left out of the
picker; Einstein, Curie, Bohr and Goeppert Mayer fall back to the collector busts.
