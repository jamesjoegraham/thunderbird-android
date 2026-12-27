package com.fsck.k9.contacts

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Draws a cut-out logo (a mark on a transparent background) into a square that gets clipped to a
 * circle. The mark fills the square, but shrinks a little when its corners would otherwise be cut
 * off by the circular crop.
 *
 * A bare mark keeps a transparent background (like National Bank's red ribbon) as long as the whole
 * mark stands out against the dark message list. Only when a large part of the mark is dark enough
 * to disappear into that background (LeetCode's black bracket, RobotShop's grey gear) is the square
 * filled with the same white the other logos use as their own disc background, so the avatar still
 * reads as a full circle and nothing is lost.
 */
internal object BrandLogoCutOutRenderer {
    private const val ALPHA_VISIBLE = 16
    private const val FIT_RADIUS_RATIO = 0.98f
    private const val MIN_ZOOM = 0.5f
    private const val BACKDROP_COLOUR = 0xFFFCFCFC.toInt()
    private const val ALPHA_ART = 128

    /** The dark surface the avatar sits on in the app's dark theme. */
    private const val SURFACE_COLOUR = 0xFF111113.toInt()
    private const val LOW_CONTRAST_LIMIT = 2.0f
    private const val LOW_CONTRAST_SHARE_LIMIT = 0.25f

    private const val CHANNEL_MAX = 255f
    private const val SRGB_LINEAR_THRESHOLD = 0.04045f
    private const val SRGB_LINEAR_DIVISOR = 12.92f
    private const val SRGB_OFFSET = 0.055f
    private const val SRGB_GAMMA_DIVISOR = 1.055f
    private const val SRGB_EXPONENT = 2.4f
    private const val RED_WEIGHT = 0.2126f
    private const val GREEN_WEIGHT = 0.7152f
    private const val BLUE_WEIGHT = 0.0722f
    private const val CONTRAST_OFFSET = 0.05f

    fun render(square: Bitmap, size: Int): Bitmap {
        val zoom = fitZoom(square)
        val backdrop = if (needsBackdrop(square)) BACKDROP_COLOUR else Color.TRANSPARENT
        return if (zoom >= 1f) {
            drawCentred(square, size, size, backdrop)
        } else {
            drawCentred(square, size, (size * zoom).roundToInt(), backdrop)
        }
    }

    /** True when too much of the mark is too close to the list background's brightness. */
    private fun needsBackdrop(square: Bitmap): Boolean {
        val pixels = IntArray(square.width * square.height)
        square.getPixels(pixels, 0, square.width, 0, 0, square.width, square.height)
        val surface = relativeLuminance(SURFACE_COLOUR)
        var visible = 0
        var lowContrast = 0
        for (pixel in pixels) {
            if (Color.alpha(pixel) >= ALPHA_ART) {
                visible++
                if (contrastRatio(relativeLuminance(pixel), surface) < LOW_CONTRAST_LIMIT) lowContrast++
            }
        }
        return visible > 0 && lowContrast.toFloat() / visible > LOW_CONTRAST_SHARE_LIMIT
    }

    /** WCAG contrast ratio between two relative luminances. */
    private fun contrastRatio(first: Float, second: Float): Float {
        val lighter = max(first, second)
        val darker = min(first, second)
        return (lighter + CONTRAST_OFFSET) / (darker + CONTRAST_OFFSET)
    }

    private fun relativeLuminance(colour: Int): Float {
        return RED_WEIGHT * toLinear(Color.red(colour)) +
            GREEN_WEIGHT * toLinear(Color.green(colour)) +
            BLUE_WEIGHT * toLinear(Color.blue(colour))
    }

    private fun toLinear(channel: Int): Float {
        val value = channel / CHANNEL_MAX
        return if (value <= SRGB_LINEAR_THRESHOLD) {
            value / SRGB_LINEAR_DIVISOR
        } else {
            ((value + SRGB_OFFSET) / SRGB_GAMMA_DIVISOR).pow(SRGB_EXPONENT)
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
