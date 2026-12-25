package com.mecres.security.watch

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import com.google.common.truth.Truth.assertThat
import com.mecres.core.telemetry.Consent
import com.mecres.core.telemetry.ErrorReports
import com.mecres.core.telemetry.EventCatalogue
import com.mecres.core.telemetry.TelemetryGate
import com.mecres.core.telemetry.TelemetrySink
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class JobWorkerReportTest {
    private val errors = mutableListOf<String>()
    private val sink = object : TelemetrySink {
        override fun start() = Unit
        override fun stop() = Unit
        override fun capture(name: String, props: Map<String, Any>) = Unit
        override fun captureError(error: Throwable, where: String) { errors += where }
    }
    private val failing = object : BackgroundJobs {
        override suspend fun changeWatch() = Unit
        override suspend fun fullScan(): Unit = error("read failed")
        override suspend fun deviceCheck() = Unit
        override suspend fun sideloadReminder() = Unit
        override suspend fun integrityCheck() = Unit
        override suspend fun refreshConfig() = Unit
        override suspend fun releaseQuietSummary() = Unit
    }

    @After fun tidy() = ErrorReports.reset()

    @Test fun aFailedJobIsReportedAndRetried() = runBlocking<Unit> {
        ErrorReports.reset()
        TelemetryGate(EventCatalogue(emptyList()), listOf(sink)).setConsent(Consent.Granted)
        val factory = object : WorkerFactory() {
            override fun createWorker(appContext: Context, workerClassName: String, workerParameters: WorkerParameters) =
                JobWorkers.create(workerClassName, appContext, workerParameters, failing)
        }
        val worker = TestListenableWorkerBuilder<DailyScanWorker>(ApplicationProvider.getApplicationContext<Context>())
            .setWorkerFactory(factory)
            .build()

        assertThat(worker.doWork()).isEqualTo(ListenableWorker.Result.retry())
        assertThat(errors).containsExactly("job:DailyScanWorker")
    }
}
