package com.fsck.k9.contacts

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import kotlin.math.max

/**
 * Fits a brand logo into the square bitmap that is shown inside a circular avatar view.
 *
 * Favicons are inconsistent, so every logo is first trimmed to its visible content. Then:
 *
 * - Logos that carry their own background (a full tile like LinkedIn or BMO, or artwork that is
 *   already a disc like Google) fill the avatar circle outright, so their artwork reaches the
 *   circle's edge with no ring around it. A flat-colour tile has its artwork re-centred and fitted
 *   by [BrandLogoTileRenderer] so a wordmark that touches the tile's edge is not clipped.
 * - A coloured plate with a mark printed on it goes to [BrandLogoPlate].
 * - Bare marks on a transparent background go to [BrandLogoCutOutRenderer], which shrinks the mark
 *   when its corners would otherwise be clipped by the circle.
 */
internal object BrandLogoComposer {
    private const val ALPHA_VISIBLE = 16
    private const val MIN_CONTENT_EDGE = 4

    fun compose(logo: Bitmap, size: Int): Bitmap {
        val square = squareOf(visibleContent(logo))
        return when {
            BrandLogoShape.fillsCircle(square) -> renderFilled(square, size)
            else -> renderPlate(square, size) ?: BrandLogoCutOutRenderer.render(square, size)
        }
    }

    private fun renderFilled(square: Bitmap, size: Int): Bitmap {
        val isTile = BrandLogoBackground.isOpaqueTile(square)
        return if (isTile && BrandLogoTileRenderer.hasFlatBackground(square)) {
            BrandLogoTileRenderer.render(square, size)
        } else {
            Bitmap.createScaledBitmap(square, size, size, true)
        }
    }

    private fun renderPlate(square: Bitmap, size: Int): Bitmap? {
        return if (BrandLogoPlate.colourOf(square) == 0) {
            null
        } else {
            BrandLogoPlate.render(square, size)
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

    private fun pixelsOf(image: Bitmap): IntArray {
        val pixels = IntArray(image.width * image.height)
        image.getPixels(pixels, 0, image.width, 0, 0, image.width, image.height)
        return pixels
    }
}
