package com.mo.moplayer.util

import android.content.Context
import com.bumptech.glide.Glide
import com.bumptech.glide.GlideBuilder
import com.bumptech.glide.Registry
import com.bumptech.glide.annotation.GlideModule
import com.bumptech.glide.integration.okhttp3.OkHttpUrlLoader
import com.bumptech.glide.load.DecodeFormat
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.bumptech.glide.load.engine.cache.InternalCacheDiskCacheFactory
import com.bumptech.glide.load.engine.cache.LruResourceCache
import com.bumptech.glide.load.model.GlideUrl
import com.bumptech.glide.module.AppGlideModule
import com.bumptech.glide.request.RequestOptions
import java.io.InputStream

/**
 * Custom Glide module for optimized image loading and caching
 * Configured for TV apps with large screens and limited memory
 */
@GlideModule
class MoPlayerGlideModule : AppGlideModule() {
    
    companion object {
        // 500MB disk cache for IPTV posters/thumbnails
        private const val DISK_CACHE_SIZE = 500L * 1024 * 1024
    }
    
    override fun applyOptions(context: Context, builder: GlideBuilder) {
        // Set disk cache size with custom cache name
        builder.setDiskCache(
            InternalCacheDiskCacheFactory(
                context,
                "moplayer_image_cache",
                DISK_CACHE_SIZE
            )
        )
        
        val isLowMemoryTier = DevicePerformance.isLow(context)

        // Set memory cache and bitmap pool scaled appropriately for TV RAM limits
        val calculator = com.bumptech.glide.load.engine.cache.MemorySizeCalculator.Builder(context)
            .setMemoryCacheScreens(if (isLowMemoryTier) 1.5f else 2.5f)
            .setBitmapPoolScreens(if (isLowMemoryTier) 2f else 3f)
            .build()
        
        builder.setMemoryCache(LruResourceCache(calculator.memoryCacheSize.toLong()))
        builder.setBitmapPool(com.bumptech.glide.load.engine.bitmap_recycle.LruBitmapPool(calculator.bitmapPoolSize.toLong()))
        
        // Default request options for all image loads
        builder.setDefaultRequestOptions(
            RequestOptions()
                .diskCacheStrategy(DiskCacheStrategy.ALL) // Cache original + transformed
                .format(DecodeFormat.PREFER_RGB_565) // Save memory (vs ARGB_8888)
                .timeout(4000) // Fail fast on unreachable poster hosts
                .skipMemoryCache(false) // Always use memory cache
        )
        
        // Set log level to ERROR in production
        builder.setLogLevel(android.util.Log.ERROR)
    }

    override fun registerComponents(context: Context, glide: Glide, registry: Registry) {
        val client = posterHttpClient()
        registry.replace(GlideUrl::class.java, InputStream::class.java, OkHttpUrlLoader.Factory(client))
    }
    
    override fun isManifestParsingEnabled(): Boolean = false

}
