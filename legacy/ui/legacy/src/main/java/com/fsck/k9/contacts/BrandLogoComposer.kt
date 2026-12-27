package com.fsck.k9.contacts

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import kotlin.math.max

/**
 * Fits a brand logo into the square bitmap that is shown inside a circular avatar view.
 *
 * Favicons are inconsistent, so every logo is first trimmed to its visible content and then handed
 * to one of two renderers:
 *
 * - Full tiles (LinkedIn, BMO) go to [BrandLogoTileRenderer], which fills the circle with the
 *   tile's own background colour so its rounded corners cannot show up as a rim.
 * - Cut-out marks (Google, National Bank) go to [BrandLogoCutOutRenderer], which fills the circle
 *   and scales the mark down when its corners would otherwise be clipped.
 */
internal object BrandLogoComposer {
    private const val ALPHA_VISIBLE = 16
    private const val ALPHA_OPAQUE = 200
    private const val TILE_OPAQUE_RATIO = 0.9f
    private const val MIN_CONTENT_EDGE = 4

    fun compose(logo: Bitmap, size: Int): Bitmap {
        val square = squareOf(visibleContent(logo))
        return if (isOpaqueTile(square)) {
            BrandLogoTileRenderer.render(square, size)
        } else {
            BrandLogoCutOutRenderer.render(square, size)
        }
    }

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

    private fun pixelsOf(image: Bitmap): IntArray {
        val pixels = IntArray(image.width * image.height)
        image.getPixels(pixels, 0, image.width, 0, 0, image.width, image.height)
        return pixels
    }
}
