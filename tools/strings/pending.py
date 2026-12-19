# Strings the screens need that were not in the translation round of 2026-12-19.
# English only, written to values/strings_pending_translation.xml (tools:ignore MissingTranslation).
# They must go back to the translator; nobody machine-translates them. Keep wording plain.
STRINGS = {
    # Findings (notifications, overlay, home "to fix" list)
    "finding_a11y_title": "%1$s can control your screen",
    "finding_a11y_body": "It has accessibility access. Only keep this on for apps you trust, like a screen reader.",
    "finding_notif_title": "%1$s can read your notifications",
    "finding_notif_body": "It can see every notification you get, including bank codes. Turn it off unless you need it.",
    "finding_sms_title": "%1$s can read your texts",
    "finding_odd_title": "%1$s may not need this access",
    "finding_odd_body": "Apps like this rarely need your microphone, camera or location.",
    "finding_no_lock_body": "Your phone has no screen lock. Anyone who picks it up can open your apps.",
    "finding_pp_off_title": "Play Protect is off",
    "finding_pp_off_body": "Play Protect is free and already on your phone. Turn it on in the Play Store.",
    "detail_trust_app": "I trust this app",
    "detail_trusted": "You said you trust this app. We won't remind you about it.",
    "detail_from_other_store": "From a trusted app store",
    "detail_preinstalled": "Came with your phone",
    "detail_outside_store": "Not from an app store",
    "reminder_sideload_title": "%1$s is still on your phone",
    "call_warn_title": "Possible scam call",
    "call_warn_body": "This number looks like ones used in scams. Don't share codes or pay anything on this call.",
    "channel_serious": "Serious alerts",
    "channel_other": "Other alerts",
    "channel_summary": "Quiet hours summary",
    "channel_reminders": "Reminders",
    # Quiet hours (Arif, 2026-12-19: serious alerts still come through, silently)
    "set_quiet_same_time": "Start and end can't be the same time.",
    "set_daily_title": "Daily check time",
    # Onboarding: privacy step and "A few permissions" (prototype of 2026-12-19, 16:42)
    # Antivirus screen states
    "av_pp_off": "Google Play Protect is off",
    "av_pp_harmful": "Play Protect found harmful apps",
    "av_pp_unknown": "We couldn't check Play Protect yet",
    "av_pp_open": "Open Play Protect",
    "av_found": "Antivirus found: %1$s",
    # Scam shield extras
    "scam_ai_unavailable": "Not on this phone yet",
    "scam_ai_unavailable_d": "The on-phone AI check isn't installed yet. The warning signs check still ran.",
    "scam_paste_hint": "Paste a link or text",
    # Device checks extras
    "dev_screen_lock_off": "Off. Anyone can open your phone.",
    "dev_off": "Off",
    "dev_unknown_none": "No app is allowed to install other apps.",
    "dev_update_ok": "%1$s update",
    "dev_unknown_value": "We couldn't read this on your phone",
    # Help screen when a country has no helpline in our list yet
    "help_no_line": "We don't list a helpline for this country yet. Contact your local police.",
    "help_open_web": "Open website",
    # Scam shield: one line per warning sign (the translated set has only the KYC example)
    "sign_asks_for_code": "Asks for a code, PIN or password",
    "sign_lookalike_link": "Has a link that looks like a real company's but isn't",
    "sign_link_shortener": "Hides where its link really goes",
    "sign_kyc": "Asks you to update KYC or your details",
    "sign_account_blocked": "Says your account will be blocked",
    "sign_payment": "Asks you to pay or send money",
    "sign_prize": "Says you won a prize or refund",
    "sign_threat": "Threatens a fine, arrest or legal action",
    "sign_new_number": "Says it's family writing from a new number",
    "sign_urgency": "Pushes you to act right away",
    "sign_has_link": "Asks you to tap a link",
    "scam_ai_uncertain": "Unsure",
    "scam_ai_uncertain_d": "Has some things in common with scam texts.",
    "scam_cut_note": "We checked the first %1$d characters.",
    "scam_calls_role_needed": "Allow call screening for Mecres Security Advisor when Android asks.",
    # Feedback could not reach our server (no network, or Play Integrity said no)
    "toast_feedback_failed": "Couldn't send your feedback. Check your connection and try again.",
    # Drawer and menus
    "menu_quiet": "Quiet hours",
}
PLURALS = {
    "alerts_summary": {"one": "%1$d alert came in during quiet hours", "other": "%1$d alerts came in during quiet hours"},
}
