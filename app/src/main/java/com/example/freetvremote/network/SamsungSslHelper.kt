package com.example.freetvremote.network

import android.annotation.SuppressLint
import okhttp3.OkHttpClient
import java.net.InetAddress
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

/**
 * Provides an OkHttpClient configured for local Samsung Smart TVs.
 * Modern Samsung TVs (2018+) serve wss://<local-ip>:8002 using a self-signed certificate.
 * Hostname verification is restricted strictly to local/private network addresses.
 */
object SamsungSslHelper {

    fun createLocalTvClient(
        connectTimeoutSeconds: Long = 5,
        readTimeoutSeconds: Long = 0,
        baseClient: OkHttpClient? = null,
        expectedCertificateSha256: String? = null,
        onFirstCertificate: ((String) -> Unit)? = null,
        allowUnpinnedCertificate: Boolean = false
    ): OkHttpClient {
        val trustManager = createTvTrustManager(
            expectedCertificateSha256,
            onFirstCertificate,
            allowUnpinnedCertificate
        )
        val sslContext = SSLContext.getInstance("TLS").apply {
            init(null, arrayOf<TrustManager>(trustManager), SecureRandom())
        }

        val builder = baseClient?.newBuilder() ?: OkHttpClient.Builder()
        return builder
            .sslSocketFactory(sslContext.socketFactory, trustManager)
            .hostnameVerifier { hostname, _ -> isLocalNetworkHost(hostname) }
            .connectTimeout(connectTimeoutSeconds, TimeUnit.SECONDS)
            .readTimeout(readTimeoutSeconds, TimeUnit.SECONDS)
            .pingInterval(20, TimeUnit.SECONDS)
            .build()
    }

    fun createProbeClient(): OkHttpClient {
        return OkHttpClient.Builder()
            .connectTimeout(1500, TimeUnit.MILLISECONDS)
            .readTimeout(1500, TimeUnit.MILLISECONDS)
            .writeTimeout(1500, TimeUnit.MILLISECONDS)
            .build()
    }

    // Samsung TVs use self-signed local certificates; pinning is the app's trust policy.
    @SuppressLint("CustomX509TrustManager")
    private fun createTvTrustManager(
        expectedCertificateSha256: String?,
        onFirstCertificate: ((String) -> Unit)?,
        allowUnpinnedCertificate: Boolean
    ): X509TrustManager = object : X509TrustManager {
        override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit

        override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
            val certificate = chain?.firstOrNull()
                ?: throw CertificateException("TV did not provide a certificate")
            val fingerprint = MessageDigest.getInstance("SHA-256")
                .digest(certificate.encoded)
                .joinToString("") { "%02X".format(it.toInt() and 0xFF) }
            if (expectedCertificateSha256 != null &&
                !expectedCertificateSha256.equals(fingerprint, ignoreCase = true)
            ) {
                throw CertificateException("TV certificate fingerprint changed")
            }
            if (expectedCertificateSha256 == null) {
                if (onFirstCertificate == null && !allowUnpinnedCertificate) {
                    throw CertificateException("TV certificate has not been pinned")
                }
                onFirstCertificate?.invoke(fingerprint)
            }
        }

        override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
    }

    private fun isLocalNetworkHost(host: String): Boolean {
        return try {
            if (!isValidIpv4Address(host)) return false
            val addressBytes = host.split('.').map { it.toInt().toByte() }.toByteArray()
            val addr = InetAddress.getByAddress(addressBytes)
            addr.isSiteLocalAddress || addr.isLinkLocalAddress || addr.isLoopbackAddress
        } catch (_: Exception) {
            false
        }
    }
}
