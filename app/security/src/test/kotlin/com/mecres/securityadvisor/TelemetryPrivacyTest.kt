package com.mecres.securityadvisor

import com.google.common.truth.Truth.assertThat
import io.sentry.Breadcrumb
import io.sentry.SentryEvent
import io.sentry.protocol.Device
import io.sentry.protocol.Message
import io.sentry.protocol.SentryException
import io.sentry.protocol.User
import org.junit.Test

/** Plain objects only: no SDK is initialised, so nothing is sent anywhere. */
class TelemetryPrivacyTest {
    private fun dirtyEvent() = SentryEvent().apply {
        user = User().apply { id = "install-id" }
        serverName = "host"
        breadcrumbs = mutableListOf(Breadcrumb("opened com.bank.app"))
        exceptions = mutableListOf(SentryException().apply { type = "IllegalStateException"; value = "com.whatsapp" })
        message = Message().apply { formatted = "call +91 98765 43210" }
        contexts.setDevice(Device().apply { id = "device-id"; name = "Someone's phone" })
    }

    @Test fun sentryEventsLoseEverythingThatCouldIdentifyTheUser() {
        val e = SentryScrub.clean(dirtyEvent(), internal = false)

        assertThat(e.user).isNull()
        assertThat(e.serverName).isNull()
        assertThat(e.breadcrumbs.orEmpty()).isEmpty()
        assertThat(e.exceptions!!.single().value).isNull()
        assertThat(e.exceptions!!.single().type).isEqualTo("IllegalStateException")
        assertThat(e.message!!.formatted).isEqualTo("call [number]")
        assertThat(e.contexts.device!!.id).isNull()
        assertThat(e.contexts.device!!.name).isNull()
        assertThat(e.environment).isEqualTo("production")
        assertThat(e.getTag("internal")).isEqualTo("false")
    }

    @Test fun internalDevicesAreMarkedInBothServices() {
        val e = SentryScrub.clean(dirtyEvent(), internal = true)
        assertThat(e.environment).isEqualTo("internal")
        assertThat(e.getTag("internal")).isEqualTo("true")

        val props = TelemetryMarks.postHogProperties(mapOf("count" to 1), internal = true)
        assertThat(props).containsEntry("internal_device", true)
        assertThat(props).containsEntry("count", 1)
    }

    @Test fun postHogIsToldNotToLocateOrKeepTheAddress() {
        val props = TelemetryMarks.postHogProperties(emptyMap(), internal = false)
        assertThat(props).containsEntry("\$geoip_disable", true)
        assertThat(props).containsEntry("\$ip", "0.0.0.0")
        assertThat(props).containsEntry("internal_device", false)
    }

    @Test fun theHiddenSequenceNeedsTheRightKeysInTime() {
        val seq = SecretSequence(listOf(1, 1, 2), windowMillis = 1000)
        assertThat(seq.onKey(1, 0)).isFalse()
        assertThat(seq.onKey(1, 100)).isFalse()
        assertThat(seq.onKey(2, 2000)).isFalse() // too slow
        assertThat(seq.onKey(2, 2100)).isFalse() // wrong order
        seq.onKey(1, 3000)
        seq.onKey(1, 3100)
        assertThat(seq.onKey(2, 3200)).isTrue()
        assertThat(seq.onKey(2, 3300)).isFalse()
    }
}
