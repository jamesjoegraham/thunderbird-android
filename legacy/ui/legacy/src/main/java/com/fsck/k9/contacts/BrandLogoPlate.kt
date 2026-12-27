package com.fsck.k9.contacts

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import kotlin.math.abs
import kotlin.math.min

/**
 * Handles a logo that is a coloured rounded square with artwork printed on it (Jane, Dental
 * Monitoring). The circle is filled with the plate's own background colour so the rounded corners
 * merge into the fill instead of leaving a dark ring, and the logo is drawn over it, scaled down
 * when its artwork would otherwise be cut off by the circle.
 */
internal object BrandLogoPlate {
    private const val ALPHA_OPAQUE = 200
    private const val OPAQUE_MIN_FRACTION = 0.5f
    private const val DOMINANT_MIN_SHARE = 0.45f
    private const val DOMINANT_MAX_SHARE = 0.95f
    private const val ARTWORK_MIN_SHARE = 0.05f
    private const val ARTWORK_DISTANCE = 40
    private const val FIT_RADIUS_RATIO = 0.98f
    private const val MIN_ZOOM = 0.5f
    private const val COLOUR_QUANTISE_BITS = 3
    private const val CHANNEL_MAX = 0xFF
    private const val RED_SHIFT = 16
    private const val GREEN_SHIFT = 8

    /**
     * The plate's colour, or 0 when the logo is not a plate. A plate is mostly one colour, but has
     * a noticeable amount of a different colour printed on it; a bare mark is one colour only and a
     * multi-coloured logo has no single dominant plate colour.
     */
    fun colourOf(logo: Bitmap): Int {
        val opaque = opaquePixels(logo)
        return if (opaque.size < logo.width * logo.height * OPAQUE_MIN_FRACTION) {
            0
        } else {
            colourFromOpaque(opaque)
        }
    }

    private fun colourFromOpaque(opaque: List<Int>): Int {
        val counts = HashMap<Int, Int>()
        for (pixel in opaque) {
            val bucket = quantise(pixel)
            counts[bucket] = (counts[bucket] ?: 0) + 1
        }
        val dominant = counts.maxByOrNull { it.value }?.key ?: return 0
        val share = counts.getValue(dominant).toFloat() / opaque.size
        val colour = unquantise(dominant)
        return if (share in DOMINANT_MIN_SHARE..DOMINANT_MAX_SHARE && hasArtwork(opaque, colour)) colour else 0
    }

    private fun hasArtwork(opaque: List<Int>, colour: Int): Boolean {
        val artwork = opaque.count { distance(it, colour) > ARTWORK_DISTANCE }
        return artwork.toFloat() / opaque.size >= ARTWORK_MIN_SHARE
    }

    /**
     * Fills the circle with the plate's own background colour, then draws the logo over it,
     * scaled down when the artwork runs to the tile's edge so the circle does not cut it off.
     *
     * The fill is the plate's background (the colour around the artwork), not its dominant colour:
     * Dental Monitoring's dominant colour is the teal arrow itself, so filling with it would make
     * the arrow merge into the fill and the pale-blue square would read as a squashed chevron.
     */
    fun render(logo: Bitmap, size: Int): Bitmap {
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val fill = BrandLogoBackground.backgroundColour(logo)
        canvas.drawColor(fill)
        val zoom = fitZoom(logo, fill)
        val side = (size * zoom).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(logo, side, side, true)
        val offset = ((size - side) / 2).toFloat()
        canvas.drawBitmap(scaled, offset, offset, Paint(Paint.FILTER_BITMAP_FLAG))
        return output
    }

    /**
     * How much the logo has to shrink so the artwork printed on the plate stays inside the circle.
     * Dental Monitoring's pale-blue mark runs to the edge of its tile; drawn full size the circle
     * cuts its outer corners off and the mark reads as squashed.
     */
    private fun fitZoom(logo: Bitmap, colour: Int): Float {
        val extent = artworkExtent(logo, colour)
        val radius = logo.width / 2f
        return if (extent <= 0f) 1f else minOf(1f, radius * FIT_RADIUS_RATIO / extent).coerceAtLeast(MIN_ZOOM)
    }

    private fun artworkExtent(logo: Bitmap, colour: Int): Float {
        val centre = (logo.width - 1) / 2f
        var extent = 0f
        for (y in 0 until logo.height) {
            for (x in 0 until logo.width) {
                val pixel = logo.getPixel(x, y)
                if (Color.alpha(pixel) >= ALPHA_OPAQUE && distance(pixel, colour) > ARTWORK_DISTANCE) {
                    extent = maxOf(extent, kotlin.math.hypot(x - centre, y - centre))
                }
            }
        }
        return extent
    }

    private fun opaquePixels(logo: Bitmap): List<Int> {
        val pixels = IntArray(logo.width * logo.height)
        logo.getPixels(pixels, 0, logo.width, 0, 0, logo.width, logo.height)
        return pixels.filter { Color.alpha(it) >= ALPHA_OPAQUE }
    }

    private fun distance(pixel: Int, colour: Int): Int {
        return abs(Color.red(pixel) - Color.red(colour)) +
            abs(Color.green(pixel) - Color.green(colour)) +
            abs(Color.blue(pixel) - Color.blue(colour))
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
        return Color.rgb(min(red, CHANNEL_MAX), min(green, CHANNEL_MAX), min(blue, CHANNEL_MAX))
    }
}
