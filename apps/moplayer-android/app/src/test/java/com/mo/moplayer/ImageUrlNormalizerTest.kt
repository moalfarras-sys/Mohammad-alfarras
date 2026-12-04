package com.mo.moplayer

import com.mo.moplayer.data.util.ImageUrlNormalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ImageUrlNormalizerTest {

    @Test
    fun normalize_validHttpUrl_staysDirectForProviderPrivacyAndRateLimits() {
        val url = "http://example.com/logo.png"
        assertEquals(url, ImageUrlNormalizer.normalize(url))
    }

    @Test
    fun normalize_protocolRelativeUrl_prefixesHttps() {
        assertEquals(
            "https://cdn.example.com/logo.png",
            ImageUrlNormalizer.normalize("//cdn.example.com/logo.png")
        )
    }

    @Test
    fun normalize_tmdbPoster_optimizesPosterSizeDirectly() {
        assertEquals(
            "https://image.tmdb.org/t/p/w500/poster.jpg",
            ImageUrlNormalizer.normalize("https://image.tmdb.org/t/p/w600_and_h900_bestv2/poster.jpg")
        )
    }

    @Test
    fun tmdbProxyFallbackUrl_onlyProxiesPublicTmdbArtwork() {
        assertEquals(
            "https://moalfarras.de/api/app/image?url=https%3A%2F%2Fimage.tmdb.org%2Ft%2Fp%2Fw500%2Fposter.jpg",
            ImageUrlNormalizer.tmdbProxyFallbackUrl("https://image.tmdb.org/t/p/w500/poster.jpg")
        )
        assertNull(ImageUrlNormalizer.tmdbProxyFallbackUrl("http://example.com/logo.png"))
        assertNull(ImageUrlNormalizer.tmdbProxyFallbackUrl("https://panel.example/poster.jpg?token=secret"))
    }

    @Test
    fun normalize_invalidOrEmpty_returnsNull() {
        assertNull(ImageUrlNormalizer.normalize(null))
        assertNull(ImageUrlNormalizer.normalize(""))
        assertNull(ImageUrlNormalizer.normalize("null"))
        assertNull(ImageUrlNormalizer.normalize("ftp://example.com/logo.png"))
    }
}
