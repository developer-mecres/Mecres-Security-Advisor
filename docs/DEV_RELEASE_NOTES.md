# Developer release notes

## Next release

### Error reporting
- `ErrorReports.report(e, "where")` (core/telemetry) sends a caught exception to Sentry through `TelemetryGate`. Consent-gated, capped at 5 per place and class per process, never blocks or throws.
- `JobWorker` reports what it catches; the app scope's `onError` reports.
- Not yet reporting (outside this change): `AppOpenRoutine` steps, `ScanCoordinator` alert delivery, `HomeViewModel` Check now.

### Privacy
- Sentry: exception messages, breadcrumbs, user, server, request, device id and name removed (`SentryScrub`).
- PostHog: `$geoip_disable`, `$ip` overridden, feature flags not preloaded. Also turn on "Discard client IP data" in the PostHog project.

### Internal devices
- Debug builds are always `environment=internal` (Sentry tag `internal`, PostHog `internal_device`).
- Release build on an owner's phone: on any main screen press volume up three times then volume down three times within 8 seconds. The same again turns it off. Do this before sharing is turned on. Clearing app data resets it.

### Analytics
- Sent: `app_opened`, `scan_completed` (count bucket only; latest background scan is sent at next app open).
- Failed scans go to Sentry, not PostHog (no event in the catalogue). The other catalogue events are not wired yet.
