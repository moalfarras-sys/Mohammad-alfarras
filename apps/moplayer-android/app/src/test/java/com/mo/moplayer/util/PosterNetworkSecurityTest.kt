package com.mo.moplayer.util

import okhttp3.Request
import org.junit.AfterClass
import org.junit.Assert.*
import org.junit.BeforeClass
import org.junit.Test
import java.io.File
import java.net.InetAddress
import java.nio.file.Files
import java.security.KeyStore
import java.util.concurrent.TimeUnit
import javax.net.ssl.*

/** Real local TLS handshakes; generated keys never leave a disposable test directory. */
class PosterNetworkSecurityTest {
    companion object {
        private lateinit var directory: File
        private lateinit var keyStore: KeyStore
        private lateinit var serverContext: SSLContext
        private lateinit var trustedClientContext: SSLContext
        private lateinit var trustedTestManager: X509TrustManager

        @BeforeClass @JvmStatic fun createLocalCertificate() {
            directory = Files.createTempDirectory("classic-poster-tls-").toFile()
            val file = File(directory, "test-only.p12")
            val password = "local-test-only".toCharArray()
            val executable = File(System.getProperty("java.home"), "bin/keytool" + if (System.getProperty("os.name").startsWith("Windows")) ".exe" else "")
            val process = ProcessBuilder(executable.path, "-genkeypair", "-alias", "local-qa", "-keystore", file.path,
                "-storetype", "PKCS12", "-storepass", String(password), "-keypass", String(password),
                "-keyalg", "RSA", "-keysize", "2048", "-validity", "2", "-dname", "CN=localhost",
                "-ext", "SAN=DNS:localhost", "-noprompt").redirectErrorStream(true).start()
            check(process.waitFor(20, TimeUnit.SECONDS)) { "Local test key generation timed out" }
            check(process.exitValue() == 0) { "Local test key generation failed" }
            keyStore = KeyStore.getInstance("PKCS12").apply { file.inputStream().use { load(it, password) } }
            val keys = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm()).apply { init(keyStore, password) }
            serverContext = SSLContext.getInstance("TLS").apply { init(keys.keyManagers, null, null) }
            val trusts = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm()).apply { init(keyStore) }
            trustedTestManager = trusts.trustManagers.filterIsInstance<X509TrustManager>().single()
            trustedClientContext = SSLContext.getInstance("TLS").apply { init(null, arrayOf(trustedTestManager), null) }
        }

        @AfterClass @JvmStatic fun removeLocalCertificate() {
            if (::directory.isInitialized) directory.deleteRecursively()
        }
    }

    @Test fun postersRejectUntrustedServerCertificates() = serve { port ->
        val client = posterHttpClient().newBuilder().callTimeout(5, TimeUnit.SECONDS).build()
        try {
            client.newCall(Request.Builder().url("https://localhost:$port/cover.jpg").build()).execute().close()
            fail("Poster loader accepted an untrusted self-signed certificate")
        } catch (_: SSLHandshakeException) { }
    }

    @Test fun trustingTheTestIssuerStillRequiresTheCorrectHostname() {
        val client = posterHttpClient().newBuilder()
            .sslSocketFactory(trustedClientContext.socketFactory, trustedTestManager)
            .callTimeout(5, TimeUnit.SECONDS).build()
        serve { port ->
            client.newCall(Request.Builder().url("https://localhost:$port/cover.jpg").build()).execute().use {
                assertEquals("A trusted matching host must keep working", 200, it.code)
            }
        }
        serve { port ->
            try {
                client.newCall(Request.Builder().url("https://127.0.0.1:$port/cover.jpg").build()).execute().close()
                fail("Poster loader ignored the certificate hostname")
            } catch (_: SSLPeerUnverifiedException) { }
        }
    }

    private fun serve(block: (Int) -> Unit) {
        val server = serverContext.serverSocketFactory.createServerSocket(0, 1, InetAddress.getByName("127.0.0.1")) as SSLServerSocket
        val worker = Thread {
            try {
                (server.accept() as SSLSocket).use { socket ->
                    socket.soTimeout = 5_000
                    socket.startHandshake()
                    val reader = socket.inputStream.bufferedReader()
                    while (!reader.readLine().isNullOrEmpty()) { }
                    socket.outputStream.write("HTTP/1.1 200 OK\r\nContent-Length: 2\r\nConnection: close\r\n\r\nok".toByteArray())
                    socket.outputStream.flush()
                }
            } catch (_: java.io.IOException) { /* The rejecting client closes its handshake. */ }
        }.apply { isDaemon = true; start() }
        try { block(server.localPort) } finally { server.close(); worker.join(6_000) }
    }
}
