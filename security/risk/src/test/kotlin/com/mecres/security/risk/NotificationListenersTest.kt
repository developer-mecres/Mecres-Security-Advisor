package com.mecres.security.risk

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class NotificationListenersTest {
    @Test fun `parses the settings value into package names`() {
        val v = "com.fitwatch/com.fitwatch.NotifService:com.torch.bright/.Listener"
        assertThat(NotificationListeners.parse(v)).containsExactly("com.fitwatch", "com.torch.bright")
    }

    @Test fun `empty or missing value is no listeners`() {
        assertThat(NotificationListeners.parse(null)).isEmpty()
        assertThat(NotificationListeners.parse("")).isEmpty()
    }

    @Test fun `ignores malformed entries`() {
        assertThat(NotificationListeners.parse("::com.a/com.a.S:garbage")).containsExactly("com.a")
    }
}
