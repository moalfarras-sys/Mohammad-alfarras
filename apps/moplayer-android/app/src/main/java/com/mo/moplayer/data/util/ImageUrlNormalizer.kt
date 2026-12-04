package com.mo.moplayer.data.util

import androidx.annotation.VisibleForTesting
import com.mo.moplayer.BuildConfig
import java.net.URI
import java.net.URLEncoder
import java.util.Locale

object ImageUrlNormalizer {
    private val PUBLIC_TMDB_PATH =
        Regex("/t/p/(?:original|w[0-9]+(?:_and_h[0-9]+_[A-Za-z0-9]+)?)/[A-Za-z0-9]+\\.(?:jpg|jpeg|png|webp)")

    fun normalize(raw: String?): String? {
        val input = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val lowered = input.lowercase(Locale.US)
        if (lowered == "null" || lowered == "n/a" || lowered == "none") return null
        val sanitized = input.replace(" ", "%20")
        val absoluteUrl = if (sanitized.startsWith("//")) "https:$sanitized" else sanitized
        return try {
            val uri = URI(absoluteUrl)
            if (uri.scheme.equals("http", true) || uri.scheme.equals("https", true)) {
                optimizePosterSize(uri.toString())
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Only public artwork on TMDB's exact image host may fall back through the website proxy.
     * Provider artwork stays direct so private tokens/hostnames never route through moalfarras.de
     * and real IPTV catalogs do not hit the 60 req/min proxy rate limit.
     */
    @VisibleForTesting
    fun tmdbProxyFallbackUrl(
        directUrl: String,
        base: String = BuildConfig.WEB_API_BASE_URL,
    ): String? {
        val normalized = directUrl.trim()
        val uri = runCatching { URI(normalized) }.getOrNull() ?: return null
        if (!uri.scheme.equals("https", ignoreCase = true) ||
            !uri.host.equals("image.tmdb.org", ignoreCase = true)
        ) {
            return null
        }
        if (uri.rawUserInfo != null || uri.rawQuery != null || uri.rawFragment != null ||
            uri.port !in setOf(-1, 443)
        ) {
            return null
        }
        if (!PUBLIC_TMDB_PATH.matches(uri.rawPath.orEmpty())) return null
        val root = base.trimEnd('/').ifBlank { "https://moalfarras.de" }
        return "$root/api/app/image?url=${URLEncoder.encode(normalized, Charsets.UTF_8.name())}"
    }

    private fun optimizePosterSize(url: String): String =
        url.replace("/w600_and_h900_bestv2/", "/w500/")
            .replace("/w780/", "/w500/")
}
