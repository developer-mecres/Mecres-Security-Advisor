# Build decisions and open items

What the build chose where the handoff (Claude Doc "Mecres Security Advisor: architecture and handoff") left a
**CHECK AT BUILD**, or where the prototype and the doc disagreed. Each line says what Arif may want to change.

## Needs Arif

| Item | Now in the build | Where |
|---|---|---|
| Package ID | `com.mecres.securityadvisor`, **provisional** (permanent once on Play) | `app/security/build.gradle.kts` |
| Support email | `support@mecres.invalid` (can't deliver) | `SupportEmail.ADDRESS` |
| Bitdefender referral link | none; opens the plain Play Store page | `AntivirusPresenter.REFERRAL_URL_PLACEHOLDER` |
| Worker URL, Sentry DSN, PostHog key, Play Cloud project number | Gradle properties, empty by default; SDKs stay off, Play Protect check reports "couldn't check" | `app/security/build.gradle.kts`, release secrets |
| Legal text | placeholder English with a "draft" banner; legal tab stays English | `strings_legal.xml` |
| "Silence likely scam calls" switch | doc mentions it (off by default); the mockups don't show it, so there is no UI yet and it stays off | `AppSettings.silenceScamCalls` |
| Remote config | no `/config/security` route or signing key yet; bundled defaults used; link check can't be switched on | `AppModule.config()` |
| Country steps | shipped only where verified; Bangladesh, Bahrain, Oman, Israel, Egypt show "no confirmed step"; release check fails on steps older than 180 days | `security/identity` |

The release workflow refuses to build while the support email, Worker URL, Bitdefender link or legal placeholders are still in.

## Chosen at build (change if you disagree)

- **Daily check time**: the prototype row says 9:00 AM; the doc's schedule says 02:00. Default 02:00 (quiet, on charge); the row shows the real time and can be changed.
- **Existing apps with SMS read, notification access or accessibility**: the doc makes these P2; the prototype showed none. Followed the doc. System apps and the default SMS app are exempt, and the first scan never alerts.
- **Settings storage**: typed DataStore with JSON (kotlinx.serialization) instead of protobuf. Same behaviour, no protobuf plugin.
- **Accessibility checks**: the Google ATF Roborazzi plugin wasn't available for this Roborazzi version, so the matrix asserts 48dp tap targets itself; colour contrast is a unit test on the palette (WCAG AA); overflow is reported at run time.
- **Language folders**: `values-iw` and `values-in` for Hebrew and Indonesian, as the translator supplied them.
- **On-device AI**: `NoTextIntelligence` until the model packs exist. Scam shield then says "Not on this phone yet" and the warning-signs check still runs.
- **Play Integrity**: when the cloud project number is missing the check is skipped (no crash) and Play Protect shows "We couldn't check".
- **Onboarding notifications row**: `perm_ask_notif` (translator's key), because `perm_notif` already means "Notification access".
- **Quiet hours wording**: `set_quiet_sub` from the refreshed translations (no placeholders; times show in their own rows).
- **Contact support**: opens the user's own mail app with the details (doc); **Send feedback** posts to the Worker with a Play Integrity token. If the Worker can't be reached, a toast says so.
- **Wide screens**: from 700dp Home shows the Apps list beside it (two panes); other screens stay single.
- **Screen sizes tested** (screenshot matrix): 320x640, 360x800, 393x873, 412x915 dp phones, 800x360 phone landscape, 673x841 foldable inner screen, 600x960 and 800x1280 tablets, 1280x800 tablet landscape. PR runs 5 of them; nightly runs all 9.

## What isn't proven here

This build environment can't download the Android SDK or AndroidX (Google's Maven is blocked), so only the pure-Kotlin
modules were compiled and tested before pushing. Everything that touches Android compiles and runs for the first time on
GitHub Actions. See `docs/manual-device-checklist.md` for what only a real phone can prove.
