package com.fsck.k9.contacts

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Draws a full tile logo (an opaque square such as LinkedIn, Amex or BMO) into the square that
 * gets clipped to the avatar circle.
 *
 * The tile's artwork is re-centred on the tile's own background colour and scaled so its corners
 * stay inside the circle. A wordmark that runs right to the tile's edge (Amex's pre-cropped
 * "AMEX") would otherwise be cut off by the circle, and a mark that sits off-centre in its tile
 * (Best Buy) would otherwise look lopsided. Fitting by the artwork's diagonal — rather than by its
 * width or height alone — keeps a wide mark like jamesgrah.am's ">J" as large as the circle allows
 * while whole wordmarks like "AMEX" stay intact.
 *
 * A tile whose background is a gradient (Workable's teal, the small BMO tile) has no single colour
 * to fill behind the artwork, so it is drawn full-bleed instead and the circle's own edge does the
 * cropping.
 */
internal object BrandLogoTileRenderer {
    private const val CIRCLE_FILL = 0.92f
    private const val EDGE_SAMPLE = 1
    private const val OPAQUE_LIMIT = 200
    private const val FLAT_TOLERANCE = 24

    /**
     * True when the tile's background is a single flat colour. A gradient background (Workable's
     * teal, the small BMO tile) cannot be filled behind the artwork without a visible seam, so
     * those tiles are drawn full-bleed instead.
     */
    fun hasFlatBackground(logo: Bitmap): Boolean {
        return columnDelta(logo, EDGE_SAMPLE) <= FLAT_TOLERANCE &&
            columnDelta(logo, logo.width - 1 - EDGE_SAMPLE) <= FLAT_TOLERANCE
    }

    /** Colour change from the top to the bottom of one edge column; 0 when the column is empty. */
    private fun columnDelta(logo: Bitmap, x: Int): Int {
        var top = 0
        var bottom = 0
        for (y in 0 until logo.height) {
            val pixel = logo.getPixel(x, y)
            if (Color.alpha(pixel) >= OPAQUE_LIMIT) {
                if (top == 0) top = pixel
                bottom = pixel
            }
        }
        return if (top == 0 || bottom == 0) 0 else colourDistance(top, bottom)
    }

    fun render(logo: Bitmap, size: Int): Bitmap {
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val background = BrandLogoBackground.backgroundColour(logo)
        canvas.drawColor(background)

        val bounds = BrandLogoBackground.foregroundBounds(logo)
        if (bounds == null) {
            canvas.drawBitmap(Bitmap.createScaledBitmap(logo, size, size, true), 0f, 0f, null)
        } else {
            drawArtwork(canvas, logo, bounds, size)
        }
        return output
    }

    private fun drawArtwork(canvas: Canvas, logo: Bitmap, bounds: Rect, size: Int) {
        val artwork = Bitmap.createBitmap(logo, bounds.left, bounds.top, bounds.width(), bounds.height())
        val diagonal = hypot(artwork.width.toDouble(), artwork.height.toDouble())
        val scale = (size * CIRCLE_FILL / diagonal).toFloat()
        val width = (artwork.width * scale).toInt().coerceAtLeast(1)
        val height = (artwork.height * scale).toInt().coerceAtLeast(1)
        val left = (size - width) / 2
        val top = (size - height) / 2
        canvas.drawBitmap(artwork, null, Rect(left, top, left + width, top + height), Paint(Paint.FILTER_BITMAP_FLAG))
    }

    private fun colourDistance(first: Int, second: Int): Int {
        return abs(Color.red(first) - Color.red(second)) +
            abs(Color.green(first) - Color.green(second)) +
            abs(Color.blue(first) - Color.blue(second))
    }
}
