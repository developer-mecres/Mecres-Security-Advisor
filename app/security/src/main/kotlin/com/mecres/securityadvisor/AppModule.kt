package com.mecres.securityadvisor

import android.content.Context
import android.provider.Telephony
import com.mecres.core.ai.NoTextIntelligence
import com.mecres.core.ai.TextIntelligence
import com.mecres.core.network.NetworkClients
import com.mecres.core.network.WorkerApi
import com.mecres.core.network.WorkerApiFactory
import com.mecres.core.telemetry.TelemetryGate
import com.mecres.security.alerts.AndroidAlertPresenter
import com.mecres.security.alerts.FindingTexts
import com.mecres.security.alerts.OverlayController
import com.mecres.security.alerts.WindowOverlayController
import com.mecres.security.data.IntegrityStore
import com.mecres.security.data.RoomAlertLog
import com.mecres.security.data.RoomFindingStore
import com.mecres.security.data.RoomSimStore
import com.mecres.security.data.RoomSnapshotStore
import com.mecres.security.data.SettingsHeldStore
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
import com.mecres.security.risk.AlertPipeline
import com.mecres.security.risk.AlertRanker
import com.mecres.security.risk.CheckNow
import com.mecres.security.risk.FindingReconciler
import com.mecres.security.risk.RiskEngine
import com.mecres.security.risk.ScanCoordinator
import com.mecres.security.risk.SecurityConfigProvider
import com.mecres.security.risk.SecurityJobs
import com.mecres.security.risk.SummaryScheduler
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
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.time.Instant
import java.time.ZonedDateTime
import javax.inject.Named
import javax.inject.Singleton
import com.mecres.security.data.AppSettings

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides @Singleton fun appScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Provides @Named("versionName") fun versionName(): String = BuildConfig.VERSION_NAME

    /** Settings as a hot value for the synchronous callers (alert prefs, call screening). */
    @Provides @Singleton
    fun liveSettings(repo: SettingsRepository, scope: CoroutineScope): StateFlow<AppSettings> =
        repo.settings.stateIn(scope, SharingStarted.Eagerly, runBlocking { repo.current() })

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

    @Provides @Singleton fun telemetry(@ApplicationContext context: Context): TelemetryGate =
        TelemetryGate(SecurityEvents.catalogue, Telemetry.sinks(context))

    @Provides @Singleton fun worker(): WorkerApi {
        val host = BuildConfig.WORKER_BASE_URL.substringAfter("://").substringBefore('/')
        return WorkerApiFactory.create(BuildConfig.WORKER_BASE_URL, NetworkClients.plain(setOf(host)))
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
        live: StateFlow<AppSettings>, phone: AndroidPhoneState, log: RoomAlertLog, held: SettingsHeldStore,
        alerts: AndroidAlertPresenter, scheduler: WorkScheduler, settings: SettingsRepository, scope: CoroutineScope,
    ) = AlertPipeline(
        ranker = AlertRanker(),
        prefs = { live.value.alertPrefs() },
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

    @Provides @Singleton
    fun coordinator(
        @ApplicationContext context: Context, device: AndroidDeviceSource, findings: RoomFindingStore, snapshots: RoomSnapshotStore,
        sims: RoomSimStore, playProtect: PlayProtectRepository, config: SecurityConfigProvider, pipeline: AlertPipeline,
    ) = ScanCoordinator(
        apps = AndroidAppSource(context),
        device = device,
        sims = AndroidSimSource(context),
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
    )

    @Provides @Singleton
    fun jobs(
        coordinator: ScanCoordinator, settings: SettingsRepository, changes: PackageChanges, findings: RoomFindingStore,
        alerts: AndroidAlertPresenter, live: StateFlow<AppSettings>,
    ) = SecurityJobs(
        scans = coordinator,
        watch = SettingsWatchStore(settings),
        changedSince = { changes.since(it) },
        currentSequence = { changes.currentSequence() },
        bootCount = { changes.bootCount() },
        findings = findings,
        remind = { alerts.sideloadReminder(it) },
        prefs = { live.value.alertPrefs() },
        clock = { ZonedDateTime.now() },
    )

    @Provides @Singleton
    fun backgroundJobs(jobs: SecurityJobs, playProtect: PlayProtectRepository, pipeline: AlertPipeline): BackgroundJobs = object : BackgroundJobs {
        override suspend fun changeWatch() = jobs.changeWatch()
        override suspend fun fullScan() { jobs.fullScan() }
        override suspend fun deviceCheck() { jobs.deviceCheck() }
        override suspend fun sideloadReminder() = jobs.sideloadReminder()
        override suspend fun integrityCheck() { playProtect.refreshIfDue() }
        override suspend fun refreshConfig() = Unit // see config(): no remote config route yet
        override suspend fun releaseQuietSummary() = pipeline.releaseHeld()
    }

    @Provides @Singleton fun checkNow(jobs: SecurityJobs): CheckNow = CheckNow { jobs.fullScan() }
}

