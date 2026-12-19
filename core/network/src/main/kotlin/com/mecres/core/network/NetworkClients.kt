package com.mecres.core.network

import okhttp3.CertificatePinner
import okhttp3.OkHttpClient
import java.time.Duration

object NetworkClients {
    private val timeout: Duration = Duration.ofSeconds(20)

    /** Client for tests and debug builds: host allowlist, no pinning. */
    fun plain(allowedHosts: Set<String>): OkHttpClient = OkHttpClient.Builder()
        .addInterceptor(HostAllowlistInterceptor(allowedHosts))
        .callTimeout(timeout)
        .build()

    /**
     * Release client for our Worker (S11): pins the intermediate CA key plus one backup CA,
     * and refuses every other host.
     */
    fun pinned(workerHost: String, pins: List<String>): OkHttpClient {
        require(pins.size >= 2) { "Pin the intermediate CA and at least one backup CA" }
        val pinner = CertificatePinner.Builder().apply { pins.forEach { add(workerHost, it) } }.build()
        return OkHttpClient.Builder()
            .addInterceptor(HostAllowlistInterceptor(setOf(workerHost)))
            .certificatePinner(pinner)
            .callTimeout(timeout)
            .build()
    }
}
