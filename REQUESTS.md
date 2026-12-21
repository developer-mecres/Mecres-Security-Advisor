# Requests checklist

Every change Arif asks for, one line each, so nothing is missed. Status: Done (built and tested), Partly done,
Not done, or Needs a real phone (built and unit-tested; only a phone can confirm). Newest request first.

## 2026-12-21: offline resilience review (Arif: "Yes, all four")

| # | Item | Status | Where |
|---|---|---|---|
| 1 | No network and flaky network | Done | `OfflineNetworkTest`, review O1-O2, O7, O9-O10 |
| 2 | Airplane mode | Done; needs a real phone | `SimSourceTest`, `ResumeIntegrityTest`, `WorkSchedulerTest`; review O4 |
| 3 | Captive portals | Done; needs a real phone | `OfflineNetworkTest`; review N1, O9 |
| 4 | Timeouts and retries with backoff | Done | `OfflineNetworkTest`, `PlayProtectOfflineTest`, `WorkSchedulerTest`; review E1-E2, O7 |
| 5 | Queued work surviving app kill and reboot (15-minute install check, daily scan) | Done in tests; reboot and force stop need a real phone | `WorkSchedulerTest`, `ResumeIntegrityTest`, `AppOpenRoutineTest`; review O2 |
| 6 | Play Protect check through the Worker when offline | Done (client side); the check stays off until the Play Integrity project number is set; the Worker's own behaviour is in the SMS Organizer repo | `PlayProtectOfflineTest`, `WorkSchedulerTest`; review O1, O9, O10 |
| 7 | Sentry and PostHog buffering offline without losing or leaking data | Done in tests; the SDKs themselves need a real phone with real keys | `TelemetryOfflineTest`; review N2-N4, T1-T2 |
| 8 | On-device checks (app scan, SIM change, device settings) with no network | Done | `ResumeIntegrityTest`, `WorkSchedulerTest` |
| 9 | External links (haveibeenpwned.com) failing gracefully | Done | `FixIntentsTest`; review O8 |
| 10 | No UI hangs, ANRs or crashes offline | Done in tests; a full offline walk-through needs a real phone | `AppScopeTest`, `TelemetryOfflineTest`; review O5-O7, T1 |
| 11 | Data integrity on resume | Done | `ResumeIntegrityTest` (8 tests); review O3 |
| 12 | Track every item here, add findings to the review doc | Done | this file, `docs/review-2026-12-21-offline.md` |
| 13 | CI green | Done | PR #4 checks: unit and Robolectric tests, lint, detekt, PR screen set, debug build |

Carried open from earlier reviews (Arif's to decide): package ID, support email, Bitdefender referral link,
lawyer text for the privacy policy, Play Console declarations, Play Integrity cloud project number.
