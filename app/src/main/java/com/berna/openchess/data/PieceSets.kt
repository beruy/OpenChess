package com.berna.openchess.data

import com.berna.openchess.R
import com.berna.openchess.chess.Piece

/** The files in res/drawable-nodpi (piece_<set>_<colour><piece>.png); the last one of each colour is the super queen. */
object PieceSets {
    /** King, queen, rook, bishop, knight, super queen. */
    private val PHYSICS_CAST = listOf("einstein", "curie", "tesla", "galileo", "newton", "noether")
    private val WOMEN_CAST = listOf("meitner", "wu", "rubin", "goeppert", "curie", "noether")
    private val WOMEN_CAST_CURIE_QUEEN = listOf("meitner", "curie", "rubin", "goeppert", "wu", "noether")

    val all: List<PieceSet> = listOf(
        PieceSet(
            id = "classic", name = "Classic", author = "Colin M.L. Burnett", license = "GPLv2+",
            white = intArrayOf(R.drawable.piece_cburnett_wp, R.drawable.piece_cburnett_wn, R.drawable.piece_cburnett_wb, R.drawable.piece_cburnett_wr, R.drawable.piece_cburnett_wq, R.drawable.piece_cburnett_wk, R.drawable.piece_cburnett_wa),
            black = intArrayOf(R.drawable.piece_cburnett_bp, R.drawable.piece_cburnett_bn, R.drawable.piece_cburnett_bb, R.drawable.piece_cburnett_br, R.drawable.piece_cburnett_bq, R.drawable.piece_cburnett_bk, R.drawable.piece_cburnett_ba)
        ),
        PieceSet(
            id = "merida", name = "Merida", author = "Armando Hernandez Marroquin", license = "GPLv2+",
            white = intArrayOf(R.drawable.piece_merida_wp, R.drawable.piece_merida_wn, R.drawable.piece_merida_wb, R.drawable.piece_merida_wr, R.drawable.piece_merida_wq, R.drawable.piece_merida_wk, R.drawable.piece_merida_wa),
            black = intArrayOf(R.drawable.piece_merida_bp, R.drawable.piece_merida_bn, R.drawable.piece_merida_bb, R.drawable.piece_merida_br, R.drawable.piece_merida_bq, R.drawable.piece_merida_bk, R.drawable.piece_merida_ba)
        ),
        PieceSet(
            id = "chessnut", name = "Chessnut", author = "Alexis Luengas", license = "Apache-2.0",
            white = intArrayOf(R.drawable.piece_chessnut_wp, R.drawable.piece_chessnut_wn, R.drawable.piece_chessnut_wb, R.drawable.piece_chessnut_wr, R.drawable.piece_chessnut_wq, R.drawable.piece_chessnut_wk, R.drawable.piece_chessnut_wa),
            black = intArrayOf(R.drawable.piece_chessnut_bp, R.drawable.piece_chessnut_bn, R.drawable.piece_chessnut_bb, R.drawable.piece_chessnut_br, R.drawable.piece_chessnut_bq, R.drawable.piece_chessnut_bk, R.drawable.piece_chessnut_ba)
        ),
        PieceSet(
            id = "fantasy", name = "Fantasy", author = "Maurizio Monge", license = "MIT",
            white = intArrayOf(R.drawable.piece_fantasy_wp, R.drawable.piece_fantasy_wn, R.drawable.piece_fantasy_wb, R.drawable.piece_fantasy_wr, R.drawable.piece_fantasy_wq, R.drawable.piece_fantasy_wk, R.drawable.piece_fantasy_wa),
            black = intArrayOf(R.drawable.piece_fantasy_bp, R.drawable.piece_fantasy_bn, R.drawable.piece_fantasy_bb, R.drawable.piece_fantasy_br, R.drawable.piece_fantasy_bq, R.drawable.piece_fantasy_bk, R.drawable.piece_fantasy_ba)
        ),
        PieceSet(
            id = "physbust", name = "Physicists (busts)", author = "OpenChess", license = "GPL-3.0",
            white = intArrayOf(R.drawable.piece_physbust_wp, R.drawable.piece_physbust_wn, R.drawable.piece_physbust_wb, R.drawable.piece_physbust_wr, R.drawable.piece_physbust_wq, R.drawable.piece_physbust_wk, R.drawable.piece_physbust_wa),
            black = intArrayOf(R.drawable.piece_physbust_bp, R.drawable.piece_physbust_bn, R.drawable.piece_physbust_bb, R.drawable.piece_physbust_br, R.drawable.piece_physbust_bq, R.drawable.piece_physbust_bk, R.drawable.piece_physbust_ba)
        ),
        PieceSet(
            id = "physhead", name = "Physicists (heads)", author = "OpenChess", license = "GPL-3.0",
            white = intArrayOf(R.drawable.piece_physhead_wp, R.drawable.piece_physhead_wn, R.drawable.piece_physhead_wb, R.drawable.piece_physhead_wr, R.drawable.piece_physhead_wq, R.drawable.piece_physhead_wk, R.drawable.piece_physhead_wa),
            black = intArrayOf(R.drawable.piece_physhead_bp, R.drawable.piece_physhead_bn, R.drawable.piece_physhead_bb, R.drawable.piece_physhead_br, R.drawable.piece_physhead_bq, R.drawable.piece_physhead_bk, R.drawable.piece_physhead_ba)
        ),
        PieceSet(
            id = "physwbust", name = "Women in Physics (busts)", author = "OpenChess", license = "GPL-3.0",
            white = intArrayOf(R.drawable.piece_physwbust_wp, R.drawable.piece_physwbust_wn, R.drawable.piece_physwbust_wb, R.drawable.piece_physwbust_wr, R.drawable.piece_physwbust_wq, R.drawable.piece_physwbust_wk, R.drawable.piece_physwbust_wa),
            black = intArrayOf(R.drawable.piece_physwbust_bp, R.drawable.piece_physwbust_bn, R.drawable.piece_physwbust_bb, R.drawable.piece_physwbust_br, R.drawable.piece_physwbust_bq, R.drawable.piece_physwbust_bk, R.drawable.piece_physwbust_ba)
        ),
        PieceSet(
            id = "physwhead", name = "Women in Physics (heads)", author = "OpenChess", license = "GPL-3.0",
            white = intArrayOf(R.drawable.piece_physwhead_wp, R.drawable.piece_physwhead_wn, R.drawable.piece_physwhead_wb, R.drawable.piece_physwhead_wr, R.drawable.piece_physwhead_wq, R.drawable.piece_physwhead_wk, R.drawable.piece_physwhead_wa),
            black = intArrayOf(R.drawable.piece_physwhead_bp, R.drawable.piece_physwhead_bn, R.drawable.piece_physwhead_bb, R.drawable.piece_physwhead_br, R.drawable.piece_physwhead_bq, R.drawable.piece_physwhead_bk, R.drawable.piece_physwhead_ba)
        ),
        Duel.pieceSet("duelbust", "Physicists' duel: women vs men (busts)", 'b', true, Duel.DEFAULT_WOMEN, Duel.DEFAULT_MEN),
        Duel.pieceSet("duelhead", "Physicists' duel: women vs men (heads)", 'h', true, Duel.DEFAULT_WOMEN, Duel.DEFAULT_MEN),
        // Collector sets: ivory and bronze busts assembled from parts drawn with ChatGPT.
        Duel.collectorSet("colphys", "Physicists (collector busts)", 'b', PHYSICS_CAST, "atom"),
        Duel.collectorSet("colphyshead", "Physicists (collector medallions)", 'h', PHYSICS_CAST, "atom"),
        Duel.collectorSet("colwomen", "Women in Physics (collector busts)", 'b', WOMEN_CAST, "star"),
        Duel.collectorSet("colwomenhead", "Women in Physics (collector medallions)", 'h', WOMEN_CAST, "star"),
        Duel.pieceSet("duelcbust", "Physicists' duel (collector busts)", 'c', true, Duel.DEFAULT_WOMEN, Duel.DEFAULT_MEN),
        Duel.pieceSet("duelchead", "Physicists' duel (collector medallions)", 'm', true, Duel.DEFAULT_WOMEN, Duel.DEFAULT_MEN),
        // Opens after three wins at level 5 (see AppSettings.nobelUnlocked).
        Nobel.pieceSet(Nobel.DEFAULT_WHITE, Nobel.DEFAULT_BLACK)
    )

    fun byId(id: String): PieceSet = all.firstOrNull { it.id == id } ?: all[0]

    private val curieQueenSets: Map<String, PieceSet> by lazy {
        mapOf(
            "physwbust" to byId("physwbust")
                .replacing("physwbust-curie", Piece.QUEEN, R.drawable.piece_physwbust_wq2, R.drawable.piece_physwbust_bq2)
                .replacing("physwbust-curie", Piece.KNIGHT, R.drawable.piece_physwbust_wn2, R.drawable.piece_physwbust_bn2),
            "physwhead" to byId("physwhead")
                .replacing("physwhead-curie", Piece.QUEEN, R.drawable.piece_physwhead_wq2, R.drawable.piece_physwhead_bq2)
                .replacing("physwhead-curie", Piece.KNIGHT, R.drawable.piece_physwhead_wn2, R.drawable.piece_physwhead_bn2),
            "colwomen" to Duel.collectorSet("colwomen-curie", byId("colwomen").name, 'b', WOMEN_CAST_CURIE_QUEEN, "star"),
            "colwomenhead" to Duel.collectorSet("colwomenhead-curie", byId("colwomenhead").name, 'h', WOMEN_CAST_CURIE_QUEEN, "star")
        )
    }

    /** The set to draw: in Women in Physics, [curieQueen] makes Marie Curie the queen and Wu the knight. */
    fun resolve(id: String, curieQueen: Boolean): PieceSet =
        (if (curieQueen) curieQueenSets[id] else null) ?: byId(id)
}
