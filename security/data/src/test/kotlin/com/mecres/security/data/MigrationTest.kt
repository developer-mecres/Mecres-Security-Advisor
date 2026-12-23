package com.mecres.security.data

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.driver.AndroidSQLiteDriver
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
    // Built from a File and driver: the name-based helper compares paths with '/' only and fails on Windows.
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    @get:Rule val helper = MigrationTestHelper(
        instrumentation, instrumentation.targetContext.getDatabasePath("migration-test"), AndroidSQLiteDriver(), SecurityDatabase::class,
    )

    @Test fun `schema 1 creates`() {
        helper.createDatabase(1).close()
    }
}
