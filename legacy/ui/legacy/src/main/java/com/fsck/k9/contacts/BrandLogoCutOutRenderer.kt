package com.fsck.k9.contacts

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Draws a cut-out logo (a mark on a transparent background) into a square that gets clipped to a
 * circle. The mark fills the square, but shrinks a little when its corners would otherwise be cut
 * off by the circular crop.
 */
internal object BrandLogoCutOutRenderer {
    private const val ALPHA_VISIBLE = 16
    private const val FIT_RADIUS_RATIO = 0.98f
    private const val MIN_ZOOM = 0.5f

    fun render(square: Bitmap, size: Int): Bitmap {
        val zoom = fitZoom(square)
        return if (zoom >= 1f) {
            Bitmap.createScaledBitmap(square, size, size, true)
        } else {
            drawCentred(square, size, (size * zoom).roundToInt())
        }
    }

    /** How much the trimmed square has to shrink so no visible pixel falls outside the circle. */
    private fun fitZoom(square: Bitmap): Float {
        val extent = maxRadialExtent(square)
        val radius = square.width / 2f
        return if (extent <= 0f) 1f else minOf(1f, radius * FIT_RADIUS_RATIO / extent).coerceAtLeast(MIN_ZOOM)
    }

    private fun maxRadialExtent(square: Bitmap): Float {
        val width = square.width
        val height = square.height
        val pixels = IntArray(width * height)
        square.getPixels(pixels, 0, width, 0, 0, width, height)
        val centreX = (width - 1) / 2f
        val centreY = (height - 1) / 2f
        var extent = 0f

        for (y in 0 until height) {
            for (x in 0 until width) {
                if (Color.alpha(pixels[y * width + x]) >= ALPHA_VISIBLE) {
                    extent = max(extent, hypot(x - centreX, y - centreY))
                }
            }
        }
        return extent
    }

    private fun drawCentred(image: Bitmap, size: Int, scaledSide: Int): Bitmap {
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val scaled = Bitmap.createScaledBitmap(image, scaledSide, scaledSide, true)
        val offset = ((size - scaledSide) / 2).toFloat()
        canvas.drawBitmap(scaled, offset, offset, Paint(Paint.FILTER_BITMAP_FLAG))
        return output
    }
}
