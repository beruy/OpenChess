package com.berna.openchess.ui.components

import android.content.res.Resources
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.imageResource
import com.berna.openchess.data.PieceSet

/**
 * The one place that turns a piece into a picture: a drawable for ordinary sets, or a picture
 * drawn by the set's composer (the Nobel series). Recent pictures are kept.
 */
object PieceBitmaps {
    private val cache = LruCache<String, ImageBitmap>(96)

    fun get(res: Resources, set: PieceSet, piece: Int): ImageBitmap {
        val key = set.id + ":" + piece
        cache.get(key)?.let { return it }
        val composer = set.composer
        val bitmap = if (composer != null) composer.compose(res, piece).asImageBitmap()
        else ImageBitmap.imageResource(res, set.drawable(piece))
        cache.put(key, bitmap)
        return bitmap
    }
}
