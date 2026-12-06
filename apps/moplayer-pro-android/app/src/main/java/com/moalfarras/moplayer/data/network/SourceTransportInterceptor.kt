package com.moalfarras.moplayer.data.network

import java.io.IOException
import okhttp3.Interceptor
import okhttp3.Response

/** Runs on every network exchange, including redirects, before request headers are transmitted. */
internal object SourceTransportInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (chain.call().request().url.isHttps && !request.url.isHttps) {
            // Do not include a source URL or credentials in errors/logs.
            throw IOException("An HTTPS source cannot redirect to an insecure connection")
        }
        return chain.proceed(request)
    }
}
