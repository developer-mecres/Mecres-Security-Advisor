package com.mecres.core.network

import okhttp3.CertificatePinner
import okhttp3.OkHttpClient
import java.time.Duration

/**
 * How long a call to our Worker may take. A captive portal or a weak signal can leave a socket
 * open for minutes; these bound every call so a screen or a background job never waits on it.
 */
data class Timeouts(
    val connect: Duration = Duration.ofSeconds(10),
    val read: Duration = Duration.ofSeconds(15),
    val write: Duration = Duration.ofSeconds(15),
    val call: Duration = Duration.ofSeconds(20),
)

object NetworkClients {
    /** Client for tests and debug builds: host allowlist, no pinning. */
    fun plain(allowedHosts: Set<String>, timeouts: Timeouts = Timeouts()): OkHttpClient =
        base(HostAllowlistInterceptor(allowedHosts), timeouts).build()

    /**
     * Release client for our Worker (S11): pins the intermediate CA key plus one backup CA,
     * and refuses every other host.
     */
    fun pinned(workerHost: String, pins: List<String>, timeouts: Timeouts = Timeouts()): OkHttpClient {
        require(pins.size >= 2) { "Pin the intermediate CA and at least one backup CA" }
        val pinner = CertificatePinner.Builder().apply { pins.forEach { add(workerHost, it) } }.build()
        return base(HostAllowlistInterceptor(setOf(workerHost)), timeouts).certificatePinner(pinner).build()
    }

    /**
     * Redirects are never followed. Our Worker doesn't redirect, so a redirect means something in
     * between (a hotel or airport Wi-Fi sign-in page, a proxy) answered instead. Following it would
     * send the request, and for a 307 its body with the integrity token, to a host we don't know,
     * past the allowlist (which only sees the first request) and past the pins. The 3xx comes back
     * as a failed call, and the background job retries later.
     *
     * The allowlist also runs as a network interceptor, so no hop can reach another host.
     */
    private fun base(allowlist: HostAllowlistInterceptor, t: Timeouts): OkHttpClient.Builder = OkHttpClient.Builder()
        .addInterceptor(allowlist)
        .addNetworkInterceptor(allowlist)
        .followRedirects(false)
        .followSslRedirects(false)
        .connectTimeout(t.connect)
        .readTimeout(t.read)
        .writeTimeout(t.write)
        .callTimeout(t.call)
}
