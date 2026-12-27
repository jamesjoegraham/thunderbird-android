package com.fsck.k9.contacts

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import kotlin.math.abs

/**
 * Draws a full tile logo (a fully opaque square, like LinkedIn, Amex or BMO) into a square that
 * gets clipped to a circle.
 *
 * Normally the tile is inset and the area outside it is filled with the tile's own background, so
 * its edges cannot show up as a rim inside the circle. A tile whose background is a vertical
 * gradient (BMO's blue) has no single matching colour, so its own row colours are extrapolated
 * outward with [BrandLogoGradient] instead.
 *
 * A tile whose artwork runs right to its edge (Amex's pre-cropped wordmark) is the exception: the
 * tile boundary would cut through the lettering, so the tile is drawn full-bleed and the circle
 * itself provides the edge.
 */
internal object BrandLogoTileRenderer {
    private const val TILE_INSET_RATIO = 0.16f
    private const val ALPHA_OPAQUE = 200
    private const val EDGE_BAND = 2
    private const val EDGE_ARTWORK_DISTANCE = 40
    private const val EDGE_ARTWORK_LIMIT = 0.10f

    fun render(image: Bitmap, size: Int): Bitmap {
        if (shouldBleed(image)) {
            return Bitmap.createScaledBitmap(image, size, size, true)
        }

        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val inset = (size * TILE_INSET_RATIO).toInt()
        val inner = size - 2 * inset

        if (hasOpaqueCorners(image)) {
            drawGradientBackground(canvas, image, size, inset, inner)
        } else {
            canvas.drawColor(BrandLogoBackground.backgroundColour(image))
        }

        canvas.drawBitmap(image, null, Rect(inset, inset, size - inset, size - inset), Paint(Paint.FILTER_BITMAP_FLAG))
        return output
    }

    /** Only tiles with square, opaque corners have edge colours that represent the whole fill. */
    private fun hasOpaqueCorners(image: Bitmap): Boolean {
        val lastX = image.width - 1
        val lastY = image.height - 1
        return listOf(0 to 0, lastX to 0, 0 to lastY, lastX to lastY).all { (x, y) ->
            Color.alpha(image.getPixel(x, y)) >= ALPHA_OPAQUE
        }
    }

    /**
     * A square tile whose artwork reaches the tile's border. Insetting such a tile would draw the
     * tile's boundary across the artwork, so it is drawn full-bleed instead.
     */
    private fun shouldBleed(image: Bitmap): Boolean {
        return hasOpaqueCorners(image) && edgeArtworkFraction(image) > EDGE_ARTWORK_LIMIT
    }

    /** Share of the tile's border pixels that are artwork rather than background. */
    private fun edgeArtworkFraction(image: Bitmap): Float {
        val rows = BrandLogoGradient.paletteOf(image).rows
        val width = image.width
        val height = image.height
        var artwork = 0
        var total = 0

        for (y in 0 until height) {
            val reference = rows.getOrElse(y) { rows.lastOrNull() ?: Color.BLACK }
            val onBand = y < EDGE_BAND || y >= height - EDGE_BAND
            for (x in 0 until width) {
                val atEdge = onBand || x < EDGE_BAND || x >= width - EDGE_BAND
                if (atEdge) {
                    total++
                    if (isArtwork(image.getPixel(x, y), reference)) artwork++
                }
            }
        }
        return if (total == 0) 0f else artwork.toFloat() / total
    }

    private fun isArtwork(pixel: Int, reference: Int): Boolean {
        if (Color.alpha(pixel) < ALPHA_OPAQUE) return true
        val distance = abs(Color.red(pixel) - Color.red(reference)) +
            abs(Color.green(pixel) - Color.green(reference)) +
            abs(Color.blue(pixel) - Color.blue(reference))
        return distance > EDGE_ARTWORK_DISTANCE
    }

    /** Fills the whole canvas with the tile's edge gradient, continued past the tile's edges. */
    private fun drawGradientBackground(canvas: Canvas, image: Bitmap, size: Int, inset: Int, inner: Int) {
        val palette = BrandLogoGradient.paletteOf(image)
        val fill = Paint()
        val rowSpan = (palette.rows.size - 1).coerceAtLeast(1)
        val scale = rowSpan / (inner - 1).coerceAtLeast(1).toFloat()
        for (y in 0 until size) {
            fill.color = BrandLogoGradient.colourAt(palette, (y - inset) * scale)
            canvas.drawRect(0f, y.toFloat(), size.toFloat(), (y + 1).toFloat(), fill)
        }
    }
}
