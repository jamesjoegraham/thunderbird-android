package com.fsck.k9.contacts

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Draws a full tile logo (a fully opaque square, like LinkedIn) into a square that gets clipped to
 * a circle. The canvas is filled with the tile's own background colour and the tile is inset, so
 * its rounded corners cannot show up as a rim inside the circle.
 *
 * A tile that is mostly a wordmark next to a small mark (BMO's "BMO" + roundel) is cropped to the
 * dominant mark first: text is unreadable at avatar size and only makes the mark smaller.
 */
internal object BrandLogoTileRenderer {
    private const val ALPHA_OPAQUE = 200
    private const val TILE_INSET_RATIO = 0.16f
    private const val WORDMARK_ASPECT_LIMIT = 0.5f
    private const val WORDMARK_DOMINANCE = 3.0
    private const val COLOR_DISTANCE_THRESHOLD = 40
    private const val CROP_PADDING_RATIO = 0.1f

    fun render(image: Bitmap, size: Int): Bitmap {
        val background = backgroundColour(image)
        val wordmark = wordmarkCrop(image, background)
        val (source, insetRatio) = wordmark?.let { it to 0f } ?: (image to TILE_INSET_RATIO)

        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.drawColor(background)

        val inset = (size * insetRatio).toInt()
        val destination = Rect(inset, inset, size - inset, size - inset)
        canvas.drawBitmap(source, null, destination, Paint(Paint.FILTER_BITMAP_FLAG))
        return output
    }

    /** Crops a wordmark-plus-mark tile to the mark; returns null when the tile is not one. */
    private fun wordmarkCrop(image: Bitmap, background: Int): Bitmap? {
        val foreground = foregroundBounds(image, background)
        val isWide = foreground != null && aspectOf(foreground) < WORDMARK_ASPECT_LIMIT

        val components = components(image, background)
        val largest = components.firstOrNull()
        val secondSize = components.getOrNull(1)?.size ?: 0
        val isDominantMark = largest != null && largest.size >= secondSize * WORDMARK_DOMINANCE

        return if (isWide && isDominantMark) cropAround(image, largest!!.bounds) else null
    }

    private fun aspectOf(bounds: Rect): Float {
        val longSide = max(bounds.width(), bounds.height()).toFloat()
        return minOf(bounds.width(), bounds.height()) / longSide
    }

    private fun cropAround(image: Bitmap, bounds: Rect): Bitmap? {
        val side = max(bounds.width(), bounds.height())
        val padded = (side * (1f + 2 * CROP_PADDING_RATIO)).roundToInt()
        if (padded >= image.width) return null

        val centreX = (bounds.left + bounds.right) / 2
        val centreY = (bounds.top + bounds.bottom) / 2
        val left = (centreX - padded / 2).coerceIn(0, image.width - padded)
        val top = (centreY - padded / 2).coerceIn(0, image.height - padded)
        return Bitmap.createBitmap(image, left, top, padded, padded)
    }

    /** Bounding box of all pixels that differ from [background]. */
    private fun foregroundBounds(image: Bitmap, background: Int): Rect? {
        val width = image.width
        val height = image.height
        val pixels = pixelsOf(image)
        val bounds = Rect(width, height, -1, -1)

        for (y in 0 until height) {
            for (x in 0 until width) {
                if (isForeground(pixels[y * width + x], background)) {
                    bounds.left = minOf(bounds.left, x)
                    bounds.top = minOf(bounds.top, y)
                    bounds.right = maxOf(bounds.right, x + 1)
                    bounds.bottom = maxOf(bounds.bottom, y + 1)
                }
            }
        }
        return if (bounds.width() <= 0 || bounds.height() <= 0) null else bounds
    }

    /** Connected foreground regions, largest first. */
    private fun components(image: Bitmap, background: Int): List<Component> {
        val width = image.width
        val height = image.height
        val pixels = pixelsOf(image)
        val visited = BooleanArray(width * height)
        val found = mutableListOf<Component>()

        for (y in 0 until height) {
            for (x in 0 until width) {
                val start = y * width + x
                if (!visited[start] && isForeground(pixels[start], background)) {
                    found.add(floodFill(pixels, visited, width, height, start, background))
                }
            }
        }
        return found.sortedByDescending { it.size }
    }

    private fun floodFill(
        pixels: IntArray,
        visited: BooleanArray,
        width: Int,
        height: Int,
        start: Int,
        background: Int,
    ): Component {
        val stack = ArrayDeque<Int>()
        val bounds = Rect(width, height, -1, -1)
        var size = 0
        stack.addLast(start)
        visited[start] = true

        while (stack.isNotEmpty()) {
            val index = stack.removeLast()
            val x = index % width
            val y = index / width
            size++
            bounds.left = minOf(bounds.left, x)
            bounds.top = minOf(bounds.top, y)
            bounds.right = maxOf(bounds.right, x + 1)
            bounds.bottom = maxOf(bounds.bottom, y + 1)

            if (x > 0) visit(y * width + x - 1, pixels, visited, stack, background)
            if (x < width - 1) visit(y * width + x + 1, pixels, visited, stack, background)
            if (y > 0) visit((y - 1) * width + x, pixels, visited, stack, background)
            if (y < height - 1) visit((y + 1) * width + x, pixels, visited, stack, background)
        }
        return Component(size, bounds)
    }

    private fun visit(index: Int, pixels: IntArray, visited: BooleanArray, stack: ArrayDeque<Int>, background: Int) {
        if (!visited[index] && isForeground(pixels[index], background)) {
            visited[index] = true
            stack.addLast(index)
        }
    }

    private fun isForeground(pixel: Int, background: Int): Boolean {
        if (Color.alpha(pixel) < ALPHA_OPAQUE) return false
        val distance = abs(Color.red(pixel) - Color.red(background)) +
            abs(Color.green(pixel) - Color.green(background)) +
            abs(Color.blue(pixel) - Color.blue(background))
        return distance > COLOR_DISTANCE_THRESHOLD
    }

    /** A tile's own background colour, sampled at the middle of each edge. */
    private fun backgroundColour(image: Bitmap): Int {
        val midX = image.width / 2
        val midY = image.height / 2
        val samples = listOf(
            image.getPixel(1, midY),
            image.getPixel(image.width - 2, midY),
            image.getPixel(midX, 1),
            image.getPixel(midX, image.height - 2),
        )
        val colours = samples.filter { Color.alpha(it) >= ALPHA_OPAQUE }.ifEmpty { samples }
        val red = colours.sumOf { Color.red(it) } / colours.size
        val green = colours.sumOf { Color.green(it) } / colours.size
        val blue = colours.sumOf { Color.blue(it) } / colours.size
        return Color.rgb(red, green, blue)
    }

    private fun pixelsOf(image: Bitmap): IntArray {
        val pixels = IntArray(image.width * image.height)
        image.getPixels(pixels, 0, image.width, 0, 0, image.width, image.height)
        return pixels
    }

    private data class Component(val size: Int, val bounds: Rect)
}
