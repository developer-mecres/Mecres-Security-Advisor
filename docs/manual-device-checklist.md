# Manual checks on real phones

Unit tests, Robolectric and screenshots can't prove these. Run them on at least a Pixel (Android 14 or 15),
a Samsung (One UI 6+), a Xiaomi/Redmi/Poco (HyperOS or MIUI) and one Android 10 phone (minSdk 29).

## Scanning and alerts
- [ ] Install a sideloaded APK: the amber pop-up shows within about 15 minutes with the app closed, and at once with it open.
- [ ] The pop-up's Uninstall opens Android's own uninstall dialog; the app never removes anything itself.
- [ ] Daily reminder at 10:00 for a sideloaded app still on the phone; none after "I trust this app".
- [ ] Apps from Galaxy Store / Xiaomi GetApps / preinstalled are not flagged as sideloaded.
- [ ] Turning on an app's accessibility or notification access shows the right finding; one tap opens the right settings page.
- [ ] Developer options and USB debugging switch on/off: findings appear and clear on the next check.
- [ ] "Install unknown apps" allowed for a browser: finding shows the browser's name (confirm we can read this for other apps).
- [ ] SIM swap (take out and put in another SIM): "possible SIM change" alert; pops up at once if the phone is unlocked and in use.
- [ ] Open Wi-Fi without a password (Android 12+): warning on the next check; nothing on a WPA2/WPA3 network.
- [ ] After a reboot the next check does a full scan (sequence number reset).

## Quiet hours (default 22:00 to 07:00)
- [ ] No alert makes a sound during quiet hours.
- [ ] A risky new app or SIM change during quiet hours with the screen on and unlocked: pops up at once, silently.
- [ ] The same with the phone locked: silent lock-screen notification, pop-up after unlocking.
- [ ] Other alerts wait; one summary notification at the end ("N alerts came in during quiet hours").
- [ ] Start and end set to the same time is refused with the message.

## Pop-up and permissions
- [ ] Display over other apps granted: pop-up shows over another app; refused: a notification shows instead.
- [ ] Android 14+: the pop-up still shows when started from the background (foreground service type rules).
- [ ] Battery row opens the right screen on Pixel, Samsung and Xiaomi; "Done" after setting Unrestricted.
- [ ] Xiaomi: Autostart and home screen shortcuts screens open; "Please check" then "You turned it on" after confirming.
- [ ] Notifications row on Android 13+ shows Android's dialog; on Android 12 and below it opens app notification settings.

## Scam shield and calls
- [ ] Share a text from WhatsApp, Gmail and Chrome to the app: it opens Scam shield with the text filled in.
- [ ] Results never say "Safe"; the disclaimer always shows.
- [ ] Call screening role dialog appears from the switch; a number on the scam list keeps ringing and shows "Possible scam call".
- [ ] Calls are never rejected, and no call is missing from the phone's call log.

## Play Protect and antivirus (needs the Worker and Play Integrity project)
- [ ] Play Protect on/off is read correctly through the Worker; harmful-apps verdict shows.
- [ ] With an antivirus installed (e.g. Avast), Bitdefender isn't suggested; without one, it is, with the commission line.

## Identity and help
- [ ] Get safety help: Call opens the dialer with the number filled in; nothing is dialled by the app.
- [ ] Data leak check opens haveibeenpwned.com in the browser (no WebView).
- [ ] Countries pre-selected from the SIM; India shows Aadhaar lock and the 1930 helpline.

## Languages and layout
- [ ] Per-app language from Settings and from Android 13+ system settings; the choice survives a restart on Android 10-12.
- [ ] Arabic, Urdu, Persian and Hebrew flip right to left; phone numbers stay left to right.
- [ ] Largest font and display size: no clipped buttons on Home, Settings, onboarding (Samsung and Xiaomi have larger maximums than the emulator).
- [ ] Phone setting names in the permission hints ("Battery", "Unrestricted", "Autostart") match what each phone shows in Hindi, Tamil and Arabic.

## Privacy
- [ ] In EU/UK (SIM from DE or GB): onboarding asks about sharing; nothing goes to Sentry or PostHog before Allow.
- [ ] Outside EU/UK: sharing on by default; switching it off stops both SDKs at once.
- [ ] With a proxy (e.g. mitmproxy on a test phone): no app list, message text or phone number in any request.
- [ ] Settings > Apps > Mecres Security Advisor > Storage: "Clear data" leaves no backup in Google Drive (backup off).

## Offline (review 2026-12-21)
- [ ] Airplane mode on: open the app, tap Check now, open every tab. Nothing hangs, no "app isn't responding", no crash; the scan finishes and counts apps.
- [ ] Airplane mode on for a few hours, then off: no "possible SIM change" alert (dual-SIM phone and an eSIM phone too).
- [ ] Take the SIM out and put another in while airplane mode is on: the alert comes once airplane mode is off.
- [ ] Hotel or airport Wi-Fi before signing in to its page (captive portal): open the app; nothing hangs; the Play Protect line keeps its last result; once signed in to the Wi-Fi, the check runs on the next app open. Note whether Android's own network check (JobScheduler) held the job until sign-in.
- [ ] Weak signal (lift, basement): Send feedback ends within about 30 seconds with "Couldn't send..." and the text is still in the box. (Needs the Play Integrity project number set.)
- [ ] Data leak check with airplane mode on: the browser opens and shows its own offline page.
- [ ] Force stop the app, then wait 30 minutes without opening it: background checks don't run (Android rule). Open the app: they start again, and the install check catches up.
- [ ] Restart the phone and don't open the app: the 15-minute install check still runs (install a test app, wait).
- [ ] With sharing on, airplane mode on, cause a test crash (debug build), then turn airplane mode off and reopen: the crash appears in Sentry once.
- [ ] Same, but turn "Share usage and crash data" off before turning airplane mode off: nothing arrives in Sentry or PostHog, and the app's cache has no `sentry` or `posthog-disk-queue` files.
- [ ] Doze: leave the phone still overnight on battery; the daily scan runs within the next maintenance window or on the next app open.
