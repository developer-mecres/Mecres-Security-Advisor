package com.mecres.security.data

import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** One test per schema version (S13). v1 is the first; add a migration test for each new version. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MigrationTest {
    @get:Rule val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), SecurityDatabase::class.java)

    @Test fun `schema 1 creates`() {
        helper.createDatabase("migration-test", 1).close()
    }
}
