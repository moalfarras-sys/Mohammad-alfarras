package com.mo.moplayer.util

import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

internal fun posterHttpClient(): OkHttpClient {
    // Keep Android's configured trust anchors and OkHttp's hostname validation.
    return OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .header("Accept", "image/jpeg,image/png,image/webp,image/*;q=0.8,*/*;q=0.5")
                .header("Accept-Language", "en-US,en;q=0.9,ar;q=0.8")
                .header("User-Agent", "Mozilla/5.0 (Linux; Android TV; MoPlayer Classic) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120 Safari/537.36")
                .build()
            chain.proceed(request)
        }
        .build()
}
