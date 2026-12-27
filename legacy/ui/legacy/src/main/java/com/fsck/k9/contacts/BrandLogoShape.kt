package com.fsck.k9.contacts

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.cos
import kotlin.math.sin

/**
 * Decides whether a trimmed logo already carries its own background and can therefore be scaled to
 * fill the avatar circle outright.
 *
 * A logo that fills the circle needs no inset and no seam: its own background reaches the edge of
 * the circle. Two shapes qualify — a full square tile (LinkedIn, BMO) and artwork that already is a
 * disc (Google, Spotify). A third, a coloured plate with a mark printed on it (Jane, Dental
 * Monitoring), is handled by [BrandLogoPlate]. Only bare marks on a transparent background have to
 * be fitted inside the circle by [BrandLogoCutOutRenderer].
 */
internal object BrandLogoShape {
    private const val ALPHA_SOLID = 128
    private const val TRANSPARENT_CORNER_LIMIT = 200
    private const val RIM_SAMPLE_FRACTION = 0.95f
    private const val RIM_SAMPLES = 72
    private const val RIM_SOLID_LIMIT = 0.85f

    /** True for full tiles (LinkedIn, BMO) and logos that already are a disc (Google). */
    fun fillsCircle(logo: Bitmap): Boolean {
        return BrandLogoBackground.isOpaqueTile(logo) || isDisc(logo)
    }

    /**
     * A logo whose transparent corners surround artwork that runs right round the circle. Shrinking
     * it to keep those corners clear would leave a dark ring around the artwork.
     */
    private fun isDisc(logo: Bitmap): Boolean {
        return hasTransparentCorners(logo) && solidRimFraction(logo) >= RIM_SOLID_LIMIT
    }

    private fun hasTransparentCorners(logo: Bitmap): Boolean {
        val lastX = logo.width - 1
        val lastY = logo.height - 1
        return listOf(0 to 0, lastX to 0, 0 to lastY, lastX to lastY).all { (x, y) ->
            Color.alpha(logo.getPixel(x, y)) <= TRANSPARENT_CORNER_LIMIT
        }
    }

    /** Share of sample points just inside the inscribed circle that are opaque. */
    private fun solidRimFraction(logo: Bitmap): Float {
        val centreX = (logo.width - 1) / 2f
        val centreY = (logo.height - 1) / 2f
        val radius = minOf(logo.width, logo.height) / 2f * RIM_SAMPLE_FRACTION
        var solid = 0
        var sampled = 0

        for (index in 0 until RIM_SAMPLES) {
            val angle = 2.0 * Math.PI * index / RIM_SAMPLES
            val x = (centreX + radius * cos(angle)).toInt()
            val y = (centreY + radius * sin(angle)).toInt()
            if (x in 0 until logo.width && y in 0 until logo.height) {
                sampled++
                if (Color.alpha(logo.getPixel(x, y)) >= ALPHA_SOLID) solid++
            }
        }
        return if (sampled == 0) 0f else solid.toFloat() / sampled
    }
}
