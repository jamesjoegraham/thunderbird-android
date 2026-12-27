package com.fsck.k9.contacts

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.min

/**
 * Samples a tile's background as a vertical gradient: the most common colour along the left and
 * right edge of every row, plus the gradient's slope near the top and bottom of the tile.
 *
 * Renderers use this to continue the tile's own gradient outward past its edges, so a gradient
 * background (BMO's blue) does not step to a flat colour at the tile's edge. The slope is measured
 * across a window of rows rather than two neighbouring rows, because a few rows are often identical
 * after quantisation and would otherwise give a slope of zero.
 */
internal object BrandLogoGradient {
    private const val ALPHA_OPAQUE = 200
    private const val QUANTISE_BITS = 3
    private const val CHANNEL_MAX = 0xFF
    private const val RED_SHIFT = 16
    private const val GREEN_SHIFT = 8
    private const val MIN_ROWS_FOR_SLOPE = 4
    private const val CHANNELS = 3

    /** The tile's row colours and the gradient slopes at its top and bottom edges. */
    class Palette(val rows: IntArray, val topSlope: FloatArray, val bottomSlope: FloatArray)

    fun paletteOf(image: Bitmap): Palette {
        val rows = rowColours(image)
        val window = (rows.size / SLOPE_WINDOW_DIVISOR).coerceAtLeast(1)
        return Palette(
            rows = rows,
            topSlope = slope(rows, 0, min(window, rows.size - 1)),
            bottomSlope = slope(rows, rows.size - 1 - min(window, rows.size - 1), rows.size - 1),
        )
    }

    /**
     * Colour at [position] in the tile's row space: 0 is the tile's first row, `rows.size - 1` its
     * last. Negative or larger values extrapolate the tile's own gradient.
     */
    fun colourAt(palette: Palette, position: Float): Int {
        val rows = palette.rows
        if (rows.size < MIN_ROWS_FOR_SLOPE) return rows.firstOrNull() ?: Color.BLACK
        val lastIndex = rows.size - 1
        return when {
            position < 0f -> extrapolate(rows[0], palette.topSlope, -position)
            position > lastIndex -> extrapolate(rows[lastIndex], palette.bottomSlope, position - lastIndex)
            else -> interpolate(rows, position)
        }
    }

    private fun interpolate(rows: IntArray, position: Float): Int {
        val lower = position.toInt().coerceIn(0, rows.size - 1)
        val upper = min(lower + 1, rows.size - 1)
        val fraction = position - lower
        return Color.rgb(
            lerp(Color.red(rows[lower]).toFloat(), Color.red(rows[upper]).toFloat(), fraction),
            lerp(Color.green(rows[lower]).toFloat(), Color.green(rows[upper]).toFloat(), fraction),
            lerp(Color.blue(rows[lower]).toFloat(), Color.blue(rows[upper]).toFloat(), fraction),
        )
    }

    private fun extrapolate(edge: Int, slope: FloatArray, steps: Float): Int {
        return Color.rgb(
            lerp(Color.red(edge).toFloat(), Color.red(edge) - slope[0] * steps, 1f),
            lerp(Color.green(edge).toFloat(), Color.green(edge) - slope[1] * steps, 1f),
            lerp(Color.blue(edge).toFloat(), Color.blue(edge) - slope[2] * steps, 1f),
        )
    }

    private fun lerp(from: Float, to: Float, amount: Float): Int {
        return (from + (to - from) * amount).toInt().coerceIn(0, CHANNEL_MAX)
    }

    /** Per-channel change in colour per row, over a run of rows. */
    private fun slope(rows: IntArray, from: Int, to: Int): FloatArray {
        val span = (to - from).coerceAtLeast(1).toFloat()
        return FloatArray(CHANNELS) { channel ->
            (channelOf(rows[to], channel) - channelOf(rows[from], channel)) / span
        }
    }

    private fun channelOf(colour: Int, channel: Int): Int = when (channel) {
        0 -> Color.red(colour)
        1 -> Color.green(colour)
        else -> Color.blue(colour)
    }

    /** The left and right edge colour of every row of the tile, in order. */
    private fun rowColours(image: Bitmap): IntArray {
        val width = image.width
        return IntArray(image.height) { row -> unquantise(dominantEdgeBucket(image, row, width)) }
    }

    private fun dominantEdgeBucket(image: Bitmap, row: Int, width: Int): Int {
        val counts = HashMap<Int, Int>()
        for (x in listOf(0, 1, width - 2, width - 1)) {
            if (x in 0 until width) {
                val colour = image.getPixel(x, row)
                if (Color.alpha(colour) >= ALPHA_OPAQUE) {
                    val bucket = quantise(colour)
                    counts[bucket] = (counts[bucket] ?: 0) + 1
                }
            }
        }
        return counts.maxByOrNull { it.value }?.key ?: Color.BLACK
    }

    private fun quantise(colour: Int): Int {
        val red = Color.red(colour) shr QUANTISE_BITS
        val green = Color.green(colour) shr QUANTISE_BITS
        val blue = Color.blue(colour) shr QUANTISE_BITS
        return (red shl RED_SHIFT) or (green shl GREEN_SHIFT) or blue
    }

    private fun unquantise(bucket: Int): Int {
        val half = 1 shl (QUANTISE_BITS - 1)
        val red = ((bucket shr RED_SHIFT) and CHANNEL_MAX) shl QUANTISE_BITS or half
        val green = ((bucket shr GREEN_SHIFT) and CHANNEL_MAX) shl QUANTISE_BITS or half
        val blue = (bucket and CHANNEL_MAX) shl QUANTISE_BITS or half
        return Color.rgb(min(red, CHANNEL_MAX), min(green, CHANNEL_MAX), min(blue, CHANNEL_MAX))
    }

    private const val SLOPE_WINDOW_DIVISOR = 4
}
