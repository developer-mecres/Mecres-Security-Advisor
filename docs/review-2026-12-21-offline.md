# Offline resilience review, 2026-12-21

Asked by Arif: how the app behaves with no network, a flaky network, airplane mode and captive portals
(hotel, airport and train Wi-Fi sign-in pages), and after the app is killed or the phone restarts. Order as
for every review: functionality and edge cases first, then rendering on popular screen sizes, then thread
safety and races, security and efficiency. Every fix has a test unless it says otherwise. "Real phone" means
no test here can prove it; those checks are added to `docs/manual-device-checklist.md`.

What needs the network at all: only the Play Protect check (our Worker plus Google Play services), Send
feedback (same) and crash and usage reports (Sentry, PostHog). The app scan, SIM check, device settings, Wi-Fi
check, Scam shield, Identity checklists and Get safety help all read only the phone. Remote config is not
built yet (bundled defaults), so it has no network path to review.

## 1. Functionality and edge cases

| # | Finding | Fix | Test |
|---|---|---|---|
| O1 | The Play Protect check never ran: `integrityOnAppOpen()` had no caller, so the Worker was never asked and the home screen always said "We couldn't check Play Protect yet". | Asked on every app open; WorkManager holds it until there is a network, once a day at most. | `AppOpenRoutineTest`, `WorkSchedulerTest` |
| O2 | Section 13's "on app open" work never ran either (change watch, full scan if over 6 hours old, device check). A phone whose background work Android held back never caught up when the user opened the app. | `AppOpenRoutine`, called from `MainActivity.onStart`, off the main thread, at most once a minute, after onboarding. One step failing doesn't stop the others. | `AppOpenRoutineTest` (8 tests) |
| O3 | A SIM change could be lost: the new SIM was saved before its finding, so if the app was killed in between (low memory, restart, battery out) the next check saw "same SIM" and the possible SIM swap was never shown. | The SIM is saved only after the finding. | `ResumeIntegrityTest` (failed on the old code) |
| O4 | Airplane mode: some phones drop or reorder SIMs in the subscription list then, which could show a false "possible SIM swap". | In airplane mode the SIM isn't read, so nothing is decided; the stored SIM is kept and the check runs again once airplane mode is off. A real change is reported then, never missed. | `SimSourceTest`, `ResumeIntegrityTest` |
| O5 | "Check now" crashed the app if the scan failed (for example Android returning no app list): the screen's coroutine had no error handler. | The screen shows "The check didn't finish. Please try again." The scan also runs in the app's scope, so leaving the screen doesn't stop it halfway. | Manual (screen); handler path covered by `AppScopeTest` |
| O6 | Any failure in app-wide background work (the live install receiver, the unlock receiver, settings writes) went to the crash handler and closed the app. | The app scope handles failures; WorkManager or the next app open retries the work. | `AppScopeTest` |
| O7 | Send feedback could leave the Send button greyed out for good if Google Play services stalled (no timeout on the integrity token). | Superseded on main (2026-12-22): feedback now goes straight to PostHog surveys with 10-second connect and read limits per request, so offline it ends with "Couldn't send your feedback..." and the text stays in the box. Merged as is. | Manual (screen) |
| O8 | Data leak check: with no browser on the phone, the haveibeenpwned.com button opened the main Settings page. | It says "No web browser found on this phone." Offline, the browser opens and shows its own offline page, which is the right answer; nothing is opened inside the app. | `FixIntentsTest` |
| O9 | A proxy or portal answering `{}` would be saved as a Play Protect check and block the next one for a day. A blank or huge nonce went to Play services. | Neither is saved or sent; the check stays due and retries. | `PlayProtectOfflineTest` |
| O10 | Offline the last good Play Protect result must stay on screen, not turn into "unknown". | Confirmed: a failed check saves nothing. | `PlayProtectOfflineTest` |

Confirmed without change, with tests where they were missing:

- Scans, SIM check and device checks need no network and run in airplane mode (`WorkSchedulerTest`: no network constraint on them; `ResumeIntegrityTest`).
- A kill at any write of a full, partial or change-watch scan is redone on the next run with no lost and no repeated alert; a first scan killed halfway stays a first scan, so no alert storm (`ResumeIntegrityTest`, 8 tests).
- Background jobs are scheduled once and keep their identity when scheduled again on every start, so a kill or restart adds no duplicates (`WorkSchedulerTest`).
- Offline, opening the app many times leaves one Play Protect check waiting, and it runs when the network is back (`WorkSchedulerTest`).
- Quiet-hours held alerts are kept in settings storage and the summary job is a WorkManager job, so both survive a kill or restart (existing `AlertPipelineTest`, `SettingsTest`).

## 2. Rendering on popular screen sizes

No screen layout changed. The two new messages are short toasts, kept short on purpose because Android 12 and
later cut toasts at two lines. New strings, translated into all 35 languages: `toast_check_failed`,
`toast_no_browser`. Not verified here: how each phone maker draws toasts at the largest font (real phone).

## 3. Thread safety and race conditions

| # | Race | Fix | Test |
|---|---|---|---|
| T1 | Turning "Share usage and crash data" off called `Sentry.close()` on the main thread; with no network it waits up to its shutdown timeout, freezing the Settings screen. | All Sentry and PostHog calls run in order on one background thread; the switch itself changes at once. | `TelemetryOfflineTest` |
| T2 | An event waiting on that thread when the switch goes off. | Dropped, not sent late. | `TelemetryOfflineTest` |
| T3 | Two app opens at once (rotation, return from the share sheet). | One run; the rest skip. | `AppOpenRoutineTest` |

## 4. Security

| # | Finding | Fix | Test |
|---|---|---|---|
| N1 | Captive portals: the Worker client followed redirects. A sign-in page's 302 sent the request to the portal's host, past the host allowlist (it only saw the first request) and past certificate pins; a 307 would have re-sent the integrity token's request body to the portal. | Redirects are never followed (our Worker doesn't redirect); the allowlist also runs on every network hop. | `OfflineNetworkTest` (3 tests failed on the old code) |
| N2 | Turning sharing off while offline didn't stop what was already queued: PostHog's opt-out doesn't stop its queue, and both SDKs would send the queue once back online. | Turning sharing off deletes both offline queues (PostHog: delete, opt out, close, delete again). Turning it back on doesn't bring old reports back. | `TelemetryOfflineTest` (logic); real phone for the SDKs themselves |
| N3 | What waits offline is already scrubbed (no email, phone number, link or app name), stays in the app's private cache folder, and is never backed up. | Confirmed. Sentry keeps at most 30 reports offline, PostHog its own 1,000-event limit; beyond that the oldest go. | `TelemetryOfflineTest` |
| N4 | A telemetry SDK that throws (full disk, broken start-up) must not crash the app. | Caught. | `TelemetryOfflineTest` |

## 5. Efficiency

| # | Finding | Fix |
|---|---|---|
| E1 | Network calls had only a 20-second total limit. | Connect 10 s, read and write 15 s, whole call 20 s. Tested against a server that never answers and one that trickles. |
| E2 | Retries used WorkManager's default spacing. | Every job retries after 1, 2 and then 4 minutes, at most 4 tries a run (tested); jobs needing a network don't start at all without one. The daily scan (idle only) retries in the next idle window, because WorkManager allows no backoff there: the first CI run caught that this would have crashed the app at start-up. |
| E3 | App open could run the catch-up on every rotation. | At most once a minute. |

## Not in this review

- Native support tickets and the new feedback and rating forms (main, 2026-12-22, `bf6e30d`) came after
  this review and weren't reviewed for offline use. From a quick look: their calls have 10-second connect and
  read limits, and the support relay doesn't follow redirects.

- The Worker itself (its own offline and error behaviour) lives in the SMS Organizer repo.
- The Play Protect check stays off in this build until the Play Integrity cloud project number is set
  (`docs/decisions.md`).
- `core/network`, `core/telemetry` and `core/common` changed (`core/VERSION` 2026-12-21). The same changes
  belong in the SMS Organizer repo's copy of `core/*`; this PR doesn't touch that repo.

This is what the review found and tested; it can't prove there are no other offline problems.
