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
 *
 * The square is filled with the same white the other logos use as their own disc background
 * (Google, Affirm), so a bare mark reads as a full avatar rather than a floating shape and looks
 * consistent next to logos that carry their own background. A dark mark on the app's dark
 * background would otherwise be barely visible. A mark that is itself mostly white would vanish
 * on that backdrop, so it is left on a transparent background instead.
 */
internal object BrandLogoCutOutRenderer {
    private const val ALPHA_VISIBLE = 16
    private const val FIT_RADIUS_RATIO = 0.98f
    private const val MIN_ZOOM = 0.5f
    private const val BACKDROP_COLOUR = 0xFFFCFCFC.toInt()
    private const val ALPHA_ART = 128
    private const val LIGHT_ART_LIMIT = 200
    private const val LIGHT_ART_SHARE = 0.5f
    private const val COLOUR_CHANNELS = 3

    fun render(square: Bitmap, size: Int): Bitmap {
        val zoom = fitZoom(square)
        val backdrop = if (isLightArtwork(square)) Color.TRANSPARENT else BACKDROP_COLOUR
        return if (zoom >= 1f) {
            drawCentred(square, size, size, backdrop)
        } else {
            drawCentred(square, size, (size * zoom).roundToInt(), backdrop)
        }
    }

    /** True when most of the visible mark is light enough to disappear on the white backdrop. */
    private fun isLightArtwork(square: Bitmap): Boolean {
        val pixels = IntArray(square.width * square.height)
        square.getPixels(pixels, 0, square.width, 0, 0, square.width, square.height)
        var visible = 0
        var light = 0
        for (pixel in pixels) {
            if (Color.alpha(pixel) >= ALPHA_ART) {
                visible++
                val brightness = (Color.red(pixel) + Color.green(pixel) + Color.blue(pixel)) / COLOUR_CHANNELS
                if (brightness > LIGHT_ART_LIMIT) light++
            }
        }
        return visible == 0 || light.toFloat() / visible > LIGHT_ART_SHARE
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

    private fun drawCentred(image: Bitmap, size: Int, scaledSide: Int, backdrop: Int): Bitmap {
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        if (backdrop != Color.TRANSPARENT) {
            canvas.drawColor(backdrop)
        }
        val scaled = Bitmap.createScaledBitmap(image, scaledSide, scaledSide, true)
        val offset = ((size - scaledSide) / 2).toFloat()
        canvas.drawBitmap(scaled, offset, offset, Paint(Paint.FILTER_BITMAP_FLAG))
        return output
    }
}
