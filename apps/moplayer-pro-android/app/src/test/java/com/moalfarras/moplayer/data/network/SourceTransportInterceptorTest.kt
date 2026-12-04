package com.moalfarras.moplayer.data.network

import java.io.IOException
import java.lang.reflect.Proxy
import okhttp3.Call
import okhttp3.Interceptor
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class SourceTransportInterceptorTest {
    @Test
    fun httpsRedirectCannotTransmitCleartextCredentials() {
        var transmissions = 0
        val chain = exchange(
            "https://panel.example/get.php?password=private",
            "http://panel.example/get.php?password=private",
        ) { transmissions++ }
        val error = assertThrows(IOException::class.java) { SourceTransportInterceptor.intercept(chain) }
        assertEquals(0, transmissions)
        assertFalse(error.message.orEmpty().contains("private"))
        assertFalse(error.message.orEmpty().contains("panel.example"))
    }

    @Test
    fun secureRedirectAndExplicitHttpSourceStillProceed() {
        var transmissions = 0
        for ((original, current) in listOf(
            "https://panel.example/list.m3u" to "https://cdn.example/list.m3u",
            "http://panel.example/list.m3u" to "http://panel.example/list.m3u",
            "http://panel.example/list.m3u" to "https://panel.example/list.m3u",
        )) {
            SourceTransportInterceptor.intercept(exchange(original, current) { transmissions++ }).close()
        }
        assertEquals(3, transmissions)
    }

    @Test
    fun allSharedNetworkClientsRetainTheRedirectGuard() {
        assertSame(SourceTransportInterceptor, NetworkModule.okHttp.networkInterceptors.single())
        assertTrue(NetworkModule.playbackOkHttp.networkInterceptors.contains(SourceTransportInterceptor))
        assertTrue(NetworkModule.imageOkHttp.networkInterceptors.contains(SourceTransportInterceptor))
    }

    // Model the redirect exchange without any DNS/network connection. Reaching proceed means
    // request transmission would be allowed; blocking must happen before that boundary.
    private fun exchange(original: String, current: String, onProceed: () -> Unit): Interceptor.Chain {
        val originalRequest = Request.Builder().url(original).build()
        val currentRequest = Request.Builder().url(current).build()
        val call = Proxy.newProxyInstance(Call::class.java.classLoader, arrayOf(Call::class.java)) { _, method, _ ->
            when (method.name) {
                "request" -> originalRequest
                else -> error("Unexpected Call method: ${method.name}")
            }
        } as Call
        return Proxy.newProxyInstance(Interceptor.Chain::class.java.classLoader, arrayOf(Interceptor.Chain::class.java)) { _, method, _ ->
            when (method.name) {
                "call" -> call
                "request" -> currentRequest
                "proceed" -> {
                    onProceed()
                    Response.Builder().request(currentRequest).protocol(Protocol.HTTP_1_1)
                        .code(200).message("OK").body("".toResponseBody()).build()
                }
                else -> error("Unexpected Chain method: ${method.name}")
            }
        } as Interceptor.Chain
    }
}
