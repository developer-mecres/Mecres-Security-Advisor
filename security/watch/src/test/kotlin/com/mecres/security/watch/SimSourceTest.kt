package com.mecres.security.watch

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SimSourceTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test fun `without the phone permission nothing is read and nothing is decided`() = runTest {
        assertThat(AndroidSimSource(context).read()).isEmpty()
    }

    private fun withOneSim() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        org.robolectric.Shadows.shadowOf(app).grantPermissions(android.Manifest.permission.READ_PHONE_STATE)
        val sm = context.getSystemService(android.telephony.SubscriptionManager::class.java)
        val info = org.robolectric.shadows.ShadowSubscriptionManager.SubscriptionInfoBuilder.newBuilder()
            .setId(1).setMcc("405").setMnc("857").setCountryIso("in").buildSubscriptionInfo()
        org.robolectric.Shadows.shadowOf(sm).setActiveSubscriptionInfos(info)
    }

    private fun airplane(on: Boolean) =
        android.provider.Settings.Global.putInt(context.contentResolver, android.provider.Settings.Global.AIRPLANE_MODE_ON, if (on) 1 else 0)

    @Test fun `offline review - the SIM is read with no network at all`() = runTest {
        withOneSim()
        airplane(false)
        assertThat(AndroidSimSource(context).read().map { it.subscriptionId }).containsExactly(1)
    }

    @Test fun `offline review - in airplane mode nothing is read, so no false SIM swap alert`() = runTest {
        withOneSim()
        airplane(true)
        assertThat(AndroidSimSource(context).read()).isEmpty()
        airplane(false)
        assertThat(AndroidSimSource(context).read()).hasSize(1)
    }
}
