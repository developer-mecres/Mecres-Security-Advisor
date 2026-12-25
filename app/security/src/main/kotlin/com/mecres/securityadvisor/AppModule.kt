package com.mecres.securityadvisor

import android.content.Context
import android.util.Log
import android.provider.Telephony
import com.mecres.core.ai.NoTextIntelligence
import com.mecres.core.ai.TextIntelligence
import com.mecres.core.common.AppScope
import com.mecres.core.network.NetworkClients
import com.mecres.core.network.WorkerApi
import com.mecres.core.network.WorkerApiFactory
import com.mecres.core.telemetry.ErrorReports
import com.mecres.core.telemetry.TelemetryGate
import com.mecres.security.alerts.AndroidAlertPresenter
import com.mecres.security.alerts.FindingTexts
import com.mecres.security.alerts.OverlayController
import com.mecres.security.alerts.WindowOverlayController
import com.mecres.security.data.IntegrityStore
import com.mecres.security.data.RoomAlertLog
import com.mecres.security.data.RoomFindingStore
import com.mecres.security.data.RoomHousekeeping
import com.mecres.security.data.RoomSimStore
import com.mecres.security.data.RoomSnapshotStore
import com.mecres.security.data.SettingsAlertOutbox
import com.mecres.security.data.SettingsHeldStore
import com.mecres.security.risk.OperationGuard
import com.mecres.security.risk.SingleFlight
import com.mecres.security.data.SettingsRepository
import com.mecres.security.device.AndroidDeviceSource
import com.mecres.security.device.AndroidPhoneState
import com.mecres.security.identity.IdentityCatalogue
import com.mecres.security.integrity.IntegrityTokens
import com.mecres.security.integrity.PlayIntegrityTokens
import com.mecres.security.integrity.PlayProtectRepository
import com.mecres.security.integrity.RoomIntegrityResults
import com.mecres.security.model.SecurityConfig
import com.mecres.security.model.SecurityEvents
import com.mecres.security.passwords.PasswordManagerDetector
import com.mecres.security.risk.AccessWatch
import com.mecres.security.risk.AlertPipeline
import com.mecres.security.risk.AlertRanker
import com.mecres.security.risk.AppOpenRoutine
import com.mecres.security.risk.CheckNow
import com.mecres.security.risk.FailureReporter
import com.mecres.security.risk.FindingReconciler
import com.mecres.security.risk.RiskEngine
import com.mecres.security.risk.ScanCoordinator
import com.mecres.security.risk.SecurityConfigProvider
import com.mecres.security.risk.SecurityJobs
import com.mecres.security.risk.SummaryScheduler
import com.mecres.security.risk.reportSafely
import com.mecres.security.risk.watching
import com.mecres.security.scanner.AndroidAppSource
import com.mecres.security.shield.ScamChecker
import com.mecres.security.shield.WarningSignRules
import com.mecres.security.watch.AndroidSimSource
import com.mecres.security.watch.BackgroundJobs
import com.mecres.security.watch.PackageChanges
import com.mecres.security.watch.WorkScheduler
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZonedDateTime
import java.util.concurrent.Executors
import javax.inject.Named
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    /** Failures in app-wide work are handled, never a crash (offline review, see AppScope). */
    @Provides @Singleton fun appScope(failures: FailureReporter): CoroutineScope =
        AppScope.create(Dispatchers.Default) { failures.reportSafely("app-scope", it) }

    /** Caught failures go here. ErrorReports keeps consent and drops exception messages. */
    @Provides @Singleton fun failureReporter(): FailureReporter = FailureReporter { step, error -> ErrorReports.report(error, step) }

    /** One guard for every Android read, so stuck calls are counted in one place. Logs the step name only, never an app name. */
    @Provides @Singleton fun operationGuard(): OperationGuard = OperationGuard(onHang = { Log.w("MecresGuard", "stuck: $it") })

    @Provides @Singleton fun appSource(@ApplicationContext context: Context, failures: FailureReporter) = AndroidAppSource(context, failures)

    @Provides @Singleton fun accessWatch(apps: AndroidAppSource, snapshots: RoomSnapshotStore, guard: OperationGuard) = AccessWatch(apps, snapshots, guard)

    @Provides @Named("versionName") fun versionName(): String = BuildConfig.VERSION_NAME

    /**
     * Remote config needs the Worker's /config/security route and the signing public key, which
     * don't exist yet (CHECK AT BUILD). Until then: the bundled defaults, and the online link check
     * stays off whatever any config says.
     */
    @Provides @Singleton fun config(): SecurityConfigProvider = SecurityConfigProvider { SecurityConfig.Defaults }

    @Provides @Singleton fun catalogue(): IdentityCatalogue = IdentityCatalogue.bundled()

    @Provides @Singleton fun passwordManagers(config: SecurityConfigProvider) = PasswordManagerDetector(config.current().passwordManagerPackages)

    /** On-device AI engines are stubbed until the model packs exist; the rules still run. */
    @Provides @Singleton fun textIntelligence(): TextIntelligence = NoTextIntelligence

    @Provides @Singleton fun scamChecker(ai: TextIntelligence) = ScamChecker(WarningSignRules(), ai)

    /** Every Sentry/PostHog call runs on one background thread, in order (closing them can wait on the network). */
    @Provides @Singleton fun telemetry(@ApplicationContext context: Context): TelemetryGate =
        TelemetryGate(
            SecurityEvents.catalogue, Telemetry.sinks(context),
            sdkThread = Executors.newSingleThreadExecutor { r -> Thread(r, "mecres-telemetry").apply { isDaemon = true } },
        )

    @Provides @Singleton fun worker(): WorkerApi = LazyWorkerApi {
        val host = BuildConfig.WORKER_BASE_URL.substringAfter("://").substringBefore('/')
        WorkerApiFactory.create(BuildConfig.WORKER_BASE_URL, NetworkClients.plain(setOf(host)))
    }

    @Provides @Singleton fun tokens(@ApplicationContext context: Context): IntegrityTokens =
        if (BuildConfig.PLAY_CLOUD_PROJECT == 0L) IntegrityTokens.Unconfigured else PlayIntegrityTokens(context, BuildConfig.PLAY_CLOUD_PROJECT)

    @Provides @Singleton fun playProtect(api: WorkerApi, tokens: IntegrityTokens, store: IntegrityStore) =
        PlayProtectRepository(api, tokens, RoomIntegrityResults(store)) { Instant.now() }

    @Provides @Singleton fun texts(@ApplicationContext context: Context) = FindingTexts(context)

    @Provides @Singleton fun deviceSource(@ApplicationContext context: Context) = AndroidDeviceSource(context)
    @Provides @Singleton fun phoneState(@ApplicationContext context: Context) = AndroidPhoneState(context)
    @Provides @Singleton fun scheduler(@ApplicationContext context: Context) = WorkScheduler(context)
    @Provides @Singleton fun packageChanges(@ApplicationContext context: Context) = PackageChanges(context)

    @Provides @Singleton
    fun overlay(@ApplicationContext context: Context, texts: FindingTexts, snapshots: RoomSnapshotStore, scope: CoroutineScope): OverlayController =
        WindowOverlayController(
            context, texts,
            onTrustApp = { pkg -> scope.launch { snapshots.setUserTrusted(pkg, true) } },
            openSafetyHelp = { context.startActivity(MainActivity.intent(context, MainActivity.DEST_HELP)) },
        )

    @Provides @Singleton fun alerts(@ApplicationContext context: Context, texts: FindingTexts, overlay: OverlayController) =
        AndroidAlertPresenter(context, texts, overlay)

    @Provides @Singleton
    fun pipeline(
        phone: AndroidPhoneState, log: RoomAlertLog, held: SettingsHeldStore,
        alerts: AndroidAlertPresenter, scheduler: WorkScheduler, settings: SettingsRepository, scope: CoroutineScope,
    ) = AlertPipeline(
        ranker = AlertRanker(),
        prefs = { settings.current().alertPrefs() },
        phone = { phone.read() },
        log = log,
        held = held,
        presenter = alerts,
        scheduler = object : SummaryScheduler {
            override fun scheduleSummary(at: ZonedDateTime) = scheduler.scheduleSummary(at, ZonedDateTime.now())
            override fun overlayAtUnlock(findingId: Long) {
                scope.launch { settings.update { it.copy(pendingOverlayIds = (it.pendingOverlayIds + findingId).distinct()) } }
            }
        },
        clock = { ZonedDateTime.now() },
    )

    // One parameter per port of the scan pipeline.
    @Suppress("LongParameterList")
    @Provides @Singleton
    fun coordinator(
        @ApplicationContext context: Context, device: AndroidDeviceSource, findings: RoomFindingStore, snapshots: RoomSnapshotStore,
        sims: RoomSimStore, playProtect: PlayProtectRepository, config: SecurityConfigProvider, pipeline: AlertPipeline,
        outbox: SettingsAlertOutbox, apps: AndroidAppSource, guard: OperationGuard, failures: FailureReporter,
    ) = ScanCoordinator(
        apps = apps,
        device = device,
        sims = AndroidSimSource(context, failures),
        findings = findings,
        snapshots = snapshots,
        simStore = sims,
        playProtect = playProtect,
        config = { config.current() },
        defaultSms = { Telephony.Sms.getDefaultSmsPackage(context) },
        engine = RiskEngine(context.packageName),
        reconciler = FindingReconciler(),
        onChange = pipeline,
        clock = { ZonedDateTime.now() },
        outbox = outbox,
        guard = guard,
        failures = failures,
    )

    @Provides @Singleton
    fun jobs(
        coordinator: ScanCoordinator, settings: SettingsRepository, changes: PackageChanges, findings: RoomFindingStore,
        alerts: AndroidAlertPresenter, access: AccessWatch, failures: FailureReporter, housekeeping: RoomHousekeeping,
    ) = SecurityJobs(
        scans = coordinator,
        watch = SettingsWatchStore(settings),
        changedSince = { changes.since(it) },
        currentSequence = { changes.currentSequence() },
        bootCount = { changes.bootCount() },
        findings = findings,
        remind = { alerts.sideloadReminder(it) },
        prefs = { settings.current().alertPrefs() },
        clock = { ZonedDateTime.now() },
        accessChanged = { access.changedPackages() },
        failures = failures,
        housekeeping = housekeeping,
    )

    @Provides @Singleton
    fun backgroundJobs(
        jobs: SecurityJobs, playProtect: PlayProtectRepository, pipeline: AlertPipeline, failures: FailureReporter,
    ): BackgroundJobs = object : BackgroundJobs {
        override suspend fun changeWatch() = jobs.changeWatch()
        override suspend fun fullScan() { jobs.fullScan() }
        override suspend fun deviceCheck() { jobs.deviceCheck() }
        override suspend fun sideloadReminder() = jobs.sideloadReminder()
        override suspend fun integrityCheck() { playProtect.refreshIfDue() }
        override suspend fun refreshConfig() = Unit // see config(): no remote config route yet
        override suspend fun releaseQuietSummary() = pipeline.releaseHeld()
    }

    /**
     * "Check now" runs in the app's scope: leaving the screen mid-scan doesn't cancel it halfway,
     * and a failure comes back to the screen as an exception instead of crashing the app.
     */
    @Provides @Singleton fun checkNow(jobs: SecurityJobs, scope: CoroutineScope, failures: FailureReporter): CheckNow {
        // Repeated taps join the scan already running.
        val scan = SingleFlight(scope) { failures.watching("check-now") { jobs.fullScan() } }
        return CheckNow { scan.run() }
    }

    /** Section 13 "on app open": change watch or stale full scan, device check, Play Protect if due. */
    @Provides @Singleton
    fun appOpen(jobs: SecurityJobs, scheduler: WorkScheduler, settings: SettingsRepository, failures: FailureReporter) = AppOpenRoutine(
        onboardingDone = { settings.current().onboardingDone },
        scanIfStale = { jobs.onAppOpen() },
        changeWatch = { jobs.changeWatch() },
        deviceCheck = { jobs.deviceCheck() },
        requestIntegrityCheck = { scheduler.integrityOnAppOpen() },
        now = { Instant.now() },
        failures = failures,
    )
}

