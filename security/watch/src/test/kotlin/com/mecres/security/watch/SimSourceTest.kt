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
}
