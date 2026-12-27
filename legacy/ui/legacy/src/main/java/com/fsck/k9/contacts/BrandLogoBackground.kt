package com.fsck.k9.contacts

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import kotlin.math.abs
import kotlin.math.max

/**
 * Shared pixel analysis for brand logos: the tile's background colour, whether a logo is a full
 * tile, and the bounding box of its artwork.
 */
internal object BrandLogoBackground {
    private const val ALPHA_OPAQUE = 200
    private const val TILE_OPAQUE_RATIO = 0.9f
    private const val BORDER_BAND_PIXELS = 2
    private const val COLOUR_QUANTISE_BITS = 3
    private const val CHANNEL_MAX = 0xFF
    private const val BACKGROUND_DISTANCE = 40
    private const val RED_SHIFT = 16
    private const val GREEN_SHIFT = 8

    /** A tile covers (almost) its whole square; a circular or shaped cut-out covers noticeably less. */
    fun isOpaqueTile(logo: Bitmap): Boolean {
        val opaque = pixelsOf(logo).count { Color.alpha(it) >= ALPHA_OPAQUE }
        return opaque >= logo.width * logo.height * TILE_OPAQUE_RATIO
    }

    /**
     * The tile's own background colour: the most common colour in a thin band around the border,
     * bucketed so slightly varying pixels (antialiasing, gradients) still count together. Averages
     * are deliberately avoided — logos whose lettering touches an edge (Amex) would be averaged
     * with the lettering and the fill would visibly mismatch the logo.
     */
    fun backgroundColour(logo: Bitmap): Int {
        val counts = HashMap<Int, Int>()
        forEachBorderPixel(logo) { colour ->
            val bucket = quantise(colour)
            counts[bucket] = (counts[bucket] ?: 0) + 1
        }
        val dominant = counts.maxByOrNull { it.value }?.key ?: Color.BLACK
        return unquantise(dominant)
    }

    /** Bounding box of all artwork that differs from the tile's background colour. */
    fun foregroundBounds(logo: Bitmap): Rect? {
        val background = backgroundColour(logo)
        val width = logo.width
        val height = logo.height
        val bounds = Rect(width, height, -1, -1)

        for (y in 0 until height) {
            for (x in 0 until width) {
                val pixel = logo.getPixel(x, y)
                if (Color.alpha(pixel) >= ALPHA_OPAQUE && isDifferent(pixel, background)) {
                    bounds.left = minOf(bounds.left, x)
                    bounds.top = minOf(bounds.top, y)
                    bounds.right = maxOf(bounds.right, x + 1)
                    bounds.bottom = maxOf(bounds.bottom, y + 1)
                }
            }
        }
        return if (bounds.width() <= 0 || bounds.height() <= 0) null else bounds
    }

    /** How square a bounding box is, as short side / long side. */
    fun aspectOf(bounds: Rect): Float {
        val longSide = max(bounds.width(), bounds.height()).toFloat()
        return minOf(bounds.width(), bounds.height()) / longSide
    }

    private fun isDifferent(pixel: Int, background: Int): Boolean {
        val distance = abs(Color.red(pixel) - Color.red(background)) +
            abs(Color.green(pixel) - Color.green(background)) +
            abs(Color.blue(pixel) - Color.blue(background))
        return distance > BACKGROUND_DISTANCE
    }

    private fun forEachBorderPixel(logo: Bitmap, action: (Int) -> Unit) {
        val width = logo.width
        val height = logo.height
        for (y in 0 until height) {
            val onHorizontalBand = y < BORDER_BAND_PIXELS || y >= height - BORDER_BAND_PIXELS
            for (x in 0 until width) {
                val onVerticalBand = x < BORDER_BAND_PIXELS || x >= width - BORDER_BAND_PIXELS
                if (onHorizontalBand || onVerticalBand) {
                    val colour = logo.getPixel(x, y)
                    if (Color.alpha(colour) >= ALPHA_OPAQUE) action(colour)
                }
            }
        }
    }

    private fun quantise(colour: Int): Int {
        val red = Color.red(colour) shr COLOUR_QUANTISE_BITS
        val green = Color.green(colour) shr COLOUR_QUANTISE_BITS
        val blue = Color.blue(colour) shr COLOUR_QUANTISE_BITS
        return (red shl RED_SHIFT) or (green shl GREEN_SHIFT) or blue
    }

    private fun unquantise(bucket: Int): Int {
        val half = 1 shl (COLOUR_QUANTISE_BITS - 1)
        val red = ((bucket shr RED_SHIFT) and CHANNEL_MAX) shl COLOUR_QUANTISE_BITS or half
        val green = ((bucket shr GREEN_SHIFT) and CHANNEL_MAX) shl COLOUR_QUANTISE_BITS or half
        val blue = (bucket and CHANNEL_MAX) shl COLOUR_QUANTISE_BITS or half
        return Color.rgb(
            red.coerceAtMost(CHANNEL_MAX),
            green.coerceAtMost(CHANNEL_MAX),
            blue.coerceAtMost(CHANNEL_MAX),
        )
    }

    private fun pixelsOf(logo: Bitmap): IntArray {
        val pixels = IntArray(logo.width * logo.height)
        logo.getPixels(pixels, 0, logo.width, 0, 0, logo.width, logo.height)
        return pixels
    }
}
