package com.mecres.core.network

import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException

class UnexpectedHostException(host: String) : IOException("Blocked request to a host that is not allowed: $host")

/**
 * Refuses any request to a host that is not on the list, before it leaves the phone.
 * Part of the "app list never leaves your phone" promise (threat model, section 17).
 */
class HostAllowlistInterceptor(private val allowed: Set<String>) : Interceptor {
    fun isAllowed(host: String): Boolean = host.lowercase() in allowed.map { it.lowercase() }

    override fun intercept(chain: Interceptor.Chain): Response {
        val host = chain.request().url.host
        if (!isAllowed(host)) throw UnexpectedHostException(host)
        return chain.proceed(chain.request())
    }
}
