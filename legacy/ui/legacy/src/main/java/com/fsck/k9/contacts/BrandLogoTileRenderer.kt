package com.fsck.k9.contacts

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect

/**
 * Draws a full tile logo (a fully opaque square, like LinkedIn, Amex or BMO) into a square that
 * gets clipped to a circle. The tile is inset and the area outside it is filled with the tile's own
 * background, so its edges cannot show up as a rim inside the circle.
 *
 * A tile whose background is a vertical gradient (BMO's blue) has no single matching colour. Its
 * own row colours are extrapolated outward with [BrandLogoGradient], so the fill continues the
 * tile's gradient instead of stepping to a flat colour at the tile's edge.
 */
internal object BrandLogoTileRenderer {
    private const val TILE_INSET_RATIO = 0.16f
    private const val ALPHA_OPAQUE = 200

    fun render(image: Bitmap, size: Int): Bitmap {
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
