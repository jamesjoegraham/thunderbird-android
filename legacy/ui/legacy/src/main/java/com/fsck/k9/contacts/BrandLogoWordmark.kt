package com.fsck.k9.contacts

import android.graphics.Bitmap

/**
 * Detects tile logos whose artwork is a wide wordmark next to a much smaller mark (BMO's "BMO" plus
 * roundel). Google's favicon service serves a different, marks-only asset for some domains when
 * asked for a small size, so the loader refetches those at [SMALL_LOGO_SIZE] instead.
 */
internal object BrandLogoWordmark {
    const val SMALL_LOGO_SIZE = 48
    private const val WIDE_ASPECT_LIMIT = 0.5f

    fun isWordmarkTile(logo: Bitmap): Boolean {
        val bounds = BrandLogoBackground.foregroundBounds(logo) ?: return false
        val isWide = BrandLogoBackground.aspectOf(bounds) < WIDE_ASPECT_LIMIT
        return isWide && BrandLogoBackground.isOpaqueTile(logo)
    }
}
