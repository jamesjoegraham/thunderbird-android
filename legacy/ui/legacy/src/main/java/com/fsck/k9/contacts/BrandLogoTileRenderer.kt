package com.fsck.k9.contacts

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect

/**
 * Draws a full tile logo (a fully opaque square, like LinkedIn or Amex) into a square that gets
 * clipped to a circle. The canvas is filled with the tile's own background colour and the tile is
 * inset, so its rounded corners cannot show up as a rim inside the circle.
 */
internal object BrandLogoTileRenderer {
    private const val TILE_INSET_RATIO = 0.16f

    fun render(image: Bitmap, size: Int): Bitmap {
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.drawColor(BrandLogoBackground.backgroundColour(image))

        val inset = (size * TILE_INSET_RATIO).toInt()
        val destination = Rect(inset, inset, size - inset, size - inset)
        canvas.drawBitmap(image, null, destination, Paint(Paint.FILTER_BITMAP_FLAG))
        return output
    }
}
