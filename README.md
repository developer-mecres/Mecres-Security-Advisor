# Mecres Security Advisor

Android app by Mecres that checks the phone and installed apps for risks, warns calmly, and takes the user one tap to
the right settings screen. Ad-free. The app list and messages never leave the phone (three exceptions: the Play Protect
check through our server, crash reports, usage analytics, each described in the app).

- Android 10+ (minSdk 29), target 36. Kotlin, Jetpack Compose, Hilt, Room, WorkManager.
- 35 languages from the translator's files; Claude Code does not translate (see `docs/strings-pending-translation.md`).
- Source of truth: the handoff doc "Mecres Security Advisor: architecture and handoff".

## Layout

```
app/security         the app: wiring, navigation, telemetry sinks
core/*               shared with Mecres SMS Organizer (copied by hand, see core/VERSION)
security/model|risk|shield|identity|passwords   pure Kotlin logic, tested on the JVM
security/data|scanner|device|watch|alerts|integrity   Android pieces behind the risk module's ports
security/feature-*   screens
security/resources   strings (35 languages), icons
tools/               string and country-step generators
```

## Build and test

```
./gradlew test testDebugUnitTest            # all unit tests (pure Kotlin + Robolectric)
./gradlew :app:security:recordRoborazziDebug -Pmecres.screenshots=pr    # screenshot set for PRs
./gradlew :app:security:recordRoborazziDebug -Pmecres.screenshots=full  # all 35 languages (nightly)
./gradlew :app:security:assembleDebug
```

Secrets for a release build are Gradle properties: `mecresSentryDsn`, `mecresPosthogKey`, `mecresWorkerUrl`,
`mecresPlayCloudProject`. Without them the SDKs stay off and the Play Protect check is skipped.

See `docs/decisions.md` for open items and `docs/manual-device-checklist.md` for what needs a real phone.
