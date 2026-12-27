package com.fsck.k9.contacts

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.abs
import kotlin.math.min

/**
 * Handles a logo that is a coloured rounded square with a mark printed on it (Jane, Dental
 * Monitoring). Shrinking such a logo to keep its rounded corners clear of the avatar circle would
 * leave a dark ring around it, so instead the circle is filled with the plate's own colour and the
 * plate is drawn over it at full size.
 */
internal object BrandLogoPlate {
    private const val ALPHA_OPAQUE = 200
    private const val OPAQUE_MIN_FRACTION = 0.5f
    private const val DOMINANT_MIN_SHARE = 0.45f
    private const val DOMINANT_MAX_SHARE = 0.95f
    private const val ARTWORK_MIN_SHARE = 0.05f
    private const val ARTWORK_DISTANCE = 40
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

    /** Fills the canvas with the plate colour, then draws the logo at full size over it. */
    fun render(logo: Bitmap, size: Int, colour: Int): Bitmap {
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(output)
        canvas.drawColor(colour)
        val scaled = Bitmap.createScaledBitmap(logo, size, size, true)
        canvas.drawBitmap(scaled, 0f, 0f, null)
        return output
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
