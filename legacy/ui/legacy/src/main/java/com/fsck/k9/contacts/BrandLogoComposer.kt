package com.fsck.k9.contacts

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import kotlin.math.max

/**
 * Fits a brand logo into the square bitmap that is shown inside a circular avatar view.
 *
 * Favicons are inconsistent: some are a cut-out mark surrounded by transparent padding, some are a
 * full tile (often with rounded corners). Every logo is first trimmed to its visible content so
 * padding doesn't shrink the mark. Cut-out marks then fill the circle. Tiles — anything that is
 * almost entirely opaque — are redrawn on a canvas filled with their own background colour and
 * inset, so a rounded corner cannot show up as a rim once the avatar view clips it to a circle.
 */
internal object BrandLogoComposer {
    private const val ALPHA_VISIBLE = 16
    private const val ALPHA_OPAQUE = 200
    private const val TILE_INSET_RATIO = 0.16f
    private const val TILE_OPAQUE_RATIO = 0.9f
    private const val MIN_CONTENT_EDGE = 4

    fun compose(logo: Bitmap, size: Int): Bitmap {
        val square = squareOf(visibleContent(logo))
        return if (isOpaqueTile(square)) drawTile(square, size) else scaleToFill(square, size)
    }

    private fun scaleToFill(square: Bitmap, size: Int): Bitmap =
        Bitmap.createScaledBitmap(square, size, size, true)

    /** Crops away the transparent padding around the visible part of the logo. */
    private fun visibleContent(logo: Bitmap): Bitmap {
        val bounds = contentBounds(logo)
        return if (bounds == null) {
            logo
        } else {
            Bitmap.createBitmap(logo, bounds.left, bounds.top, bounds.width(), bounds.height())
        }
    }

    private fun contentBounds(logo: Bitmap): Rect? {
        val width = logo.width
        val height = logo.height
        val pixels = pixelsOf(logo)
        val bounds = Rect(width, height, -1, -1)

        for (y in 0 until height) {
            for (x in 0 until width) {
                if (Color.alpha(pixels[y * width + x]) >= ALPHA_VISIBLE) {
                    bounds.left = minOf(bounds.left, x)
                    bounds.top = minOf(bounds.top, y)
                    bounds.right = maxOf(bounds.right, x + 1)
                    bounds.bottom = maxOf(bounds.bottom, y + 1)
                }
            }
        }

        val tooSmall = bounds.width() < MIN_CONTENT_EDGE || bounds.height() < MIN_CONTENT_EDGE
        return if (tooSmall) null else bounds
    }

    /** Centres a non-square logo on a transparent square so scaling never distorts it. */
    private fun squareOf(image: Bitmap): Bitmap {
        val side = max(image.width, image.height)
        if (image.width == side && image.height == side) return image

        val output = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.drawBitmap(
            image,
            ((side - image.width) / 2).toFloat(),
            ((side - image.height) / 2).toFloat(),
            null,
        )
        return output
    }

    /** A tile covers (almost) its whole square; a circular or shaped cut-out covers noticeably less. */
    private fun isOpaqueTile(image: Bitmap): Boolean {
        val opaquePixels = pixelsOf(image).count { Color.alpha(it) >= ALPHA_OPAQUE }
        return opaquePixels >= image.width * image.height * TILE_OPAQUE_RATIO
    }

    private fun drawTile(image: Bitmap, size: Int): Bitmap {
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.drawColor(backgroundColour(image))

        val inset = (size * TILE_INSET_RATIO).toInt()
        val destination = Rect(inset, inset, size - inset, size - inset)
        canvas.drawBitmap(image, null, destination, Paint(Paint.FILTER_BITMAP_FLAG))
        return output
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
}
