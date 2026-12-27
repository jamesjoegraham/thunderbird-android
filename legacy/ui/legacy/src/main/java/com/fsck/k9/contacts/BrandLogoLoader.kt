package com.fsck.k9.contacts

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import net.thunderbird.core.preference.GeneralSettingsManager
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Resolves a brand logo (favicon) for the sender's email domain.
 *
 * The lookup is always keyed off the address domain, never off the display name, so a message that
 * merely claims to be from a brand in its display name doesn't get that brand's logo.
 */
internal class BrandLogoLoader(
    context: Context,
    private val generalSettingsManager: GeneralSettingsManager,
) {
    private val fetcher = BrandLogoFetcher(context)
    private val memoryCache = LruCache<String, Bitmap>(MEMORY_CACHE_ENTRIES)
    private val failedDomains = LruCache<String, Boolean>(FAILED_CACHE_ENTRIES)

    fun loadBrandLogo(emailAddress: String): Bitmap? {
        if (!generalSettingsManager.getConfig().privacy.isBrandLogoEnabled) return null

        val domain = domainOf(emailAddress)
        return if (domain == null || failedDomains.get(domain) == true) {
            null
        } else {
            loadFromCandidates(domain)
        }
    }

    private fun loadFromCandidates(domain: String): Bitmap? {
        val logo = memoryCache.get(domain) ?: candidateDomains(domain).firstNotNullOfOrNull { fetcher.fetch(it) }
        if (logo == null) {
            failedDomains.put(domain, true)
        } else {
            memoryCache.put(domain, logo)
        }
        return logo
    }

    /**
     * Sending subdomains (`alerts.spotify.com`, `tm.openai.com`) usually don't serve a favicon, so
     * try the domain itself and then each parent domain in turn.
     */
    private fun candidateDomains(domain: String): List<String> {
        val labels = domain.split('.')
        val candidates = mutableListOf<String>()
        for (startIndex in 0..labels.size - 2) {
            val candidate = labels.subList(startIndex, labels.size).joinToString(".")
            if (candidate !in PUBLIC_SUFFIXES) {
                candidates.add(candidate)
            }
        }
        return candidates
    }

    private fun domainOf(emailAddress: String): String? {
        val atIndex = emailAddress.lastIndexOf('@')
        val validAddress = atIndex > 0 && atIndex < emailAddress.length - 1
        val domain = if (validAddress) emailAddress.substring(atIndex + 1).trim().lowercase() else ""
        return domain.takeIf { '.' in it && it !in CONSUMER_DOMAINS }
    }

    companion object {
        private const val MEMORY_CACHE_ENTRIES = 64
        private const val FAILED_CACHE_ENTRIES = 512

        private val PUBLIC_SUFFIXES = setOf(
            "co.uk",
            "org.uk",
            "ac.uk",
            "gov.uk",
            "com.au",
            "net.au",
            "org.au",
            "co.nz",
            "co.jp",
            "ne.jp",
            "or.jp",
            "com.br",
            "com.cn",
            "com.mx",
            "com.sg",
            "com.hk",
            "com.tw",
            "co.in",
            "co.za",
            "com.tr",
        )

        /** Free mail providers: the domain says nothing about the sender, so don't show their logo. */
        private val CONSUMER_DOMAINS = setOf(
            "gmail.com",
            "googlemail.com",
            "outlook.com",
            "hotmail.com",
            "live.com",
            "msn.com",
            "yahoo.com",
            "ymail.com",
            "icloud.com",
            "me.com",
            "mac.com",
            "aol.com",
            "protonmail.com",
            "proton.me",
            "pm.me",
            "fastmail.com",
        )
    }
}

/** Downloads favicons and keeps a small disk cache so offline launches still show a logo. */
private class BrandLogoFetcher(context: Context) {
    private val cacheDirectory = File(context.cacheDir, CACHE_DIRECTORY_NAME).apply { mkdirs() }

    fun fetch(domain: String): Bitmap? {
        val cached = loadFromDisk(domain)?.takeUnless { BrandLogoWordmark.isWordmarkTile(it) }
        return cached ?: download(domain)?.also { storeOnDisk(domain, it) }
    }

    private fun loadFromDisk(domain: String): Bitmap? {
        val cachedFile = cachedLogoFile(domain)
        return if (cachedFile.isFile && cachedFile.length() > 0) {
            BitmapFactory.decodeFile(cachedFile.absolutePath)
        } else {
            null
        }
    }

    private fun storeOnDisk(domain: String, bitmap: Bitmap) {
        runCatching {
            cachedLogoFile(domain).outputStream().use {
                bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it)
            }
        }
    }

    @Suppress("SwallowedException")
    private fun download(domain: String): Bitmap? {
        return try {
            val logo = fetchAtSize(domain, LARGE_LOGO_SIZE)
            if (logo == null || BrandLogoWordmark.isWordmarkTile(logo)) {
                fetchAtSize(domain, BrandLogoWordmark.SMALL_LOGO_SIZE) ?: logo
            } else {
                logo
            }
        } catch (e: IOException) {
            null
        }
    }

    private fun fetchAtSize(domain: String, size: Int): Bitmap? {
        val connection = openConnection(domain, size)
        try {
            return readLogo(connection)
        } finally {
            connection.disconnect()
        }
    }

    private fun openConnection(domain: String, size: Int): HttpURLConnection {
        return (URL("$LOGO_ENDPOINT$domain&sz=$size").openConnection() as HttpURLConnection).apply {
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            instanceFollowRedirects = true
        }
    }

    private fun readLogo(connection: HttpURLConnection): Bitmap? {
        return if (connection.responseCode == HttpURLConnection.HTTP_OK) {
            val bytes = connection.inputStream.use { it.readBytes() }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                ?.takeIf { it.width >= MIN_LOGO_PIXELS && it.height >= MIN_LOGO_PIXELS }
        } else {
            null
        }
    }

    private fun cachedLogoFile(domain: String): File = File(cacheDirectory, "$domain.png")

    companion object {
        private const val LOGO_ENDPOINT = "https://www.google.com/s2/favicons?domain="
        private const val LARGE_LOGO_SIZE = 128
        private const val MIN_LOGO_PIXELS = 32
        private const val TIMEOUT_MS = 3000
        private const val PNG_QUALITY = 100
        private const val CACHE_DIRECTORY_NAME = "brand_logos"
    }
}
