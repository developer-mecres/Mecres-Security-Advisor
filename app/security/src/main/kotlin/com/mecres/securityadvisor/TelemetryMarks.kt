package com.mecres.securityadvisor

/**
 * How events from the owner's devices and debug builds are told apart from real users, and what
 * PostHog is told so it doesn't keep the IP address or work out a location.
 */
object TelemetryMarks {
    const val INTERNAL_TAG = "internal"
    const val INTERNAL_PROPERTY = "internal_device"

    fun environment(internal: Boolean): String = if (internal) "internal" else "production"

    /** Added to every PostHog event. These override anything of the same name. */
    fun postHogProperties(props: Map<String, Any>, internal: Boolean): Map<String, Any> = props + mapOf(
        "\$geoip_disable" to true,
        // PostHog takes this instead of the connection's address.
        "\$ip" to "0.0.0.0",
        INTERNAL_PROPERTY to internal,
        "environment" to environment(internal),
    )
}
