package com.mecres.securityadvisor

/** Navigation destinations (prototype screen names). */
object Routes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val APPS = "apps"
    const val IDENTITY = "identity"
    const val APP_DETAIL = "app/{pkg}"
    const val SENSORS = "sensors"
    const val DEVICES = "devices"
    const val SCAM = "scam"
    const val ANTIVIRUS = "antivirus"
    const val PASSWORDS = "pm"
    const val LEAK = "leak"
    const val HELP = "help"
    const val SETTINGS = "settings"
    const val LANGUAGE = "language"
    const val COUNTRIES = "countries"
    const val PRIVACY = "privacy"
    const val POLICY = "policy"
    const val SUPPORT = "support"
    const val CONTACT = "contact"
    const val FEEDBACK = "feedback"
    const val TICKETS = "tickets"
    const val TICKET = "ticket"
    const val PERMISSIONS = "permissions"

    fun appDetail(pkg: String) = "app/$pkg"

    val tabs = listOf(HOME, APPS, IDENTITY)

    /** Drawer order (prototype). */
    val drawer = listOf(HOME, DEVICES, SENSORS, SCAM, ANTIVIRUS, PASSWORDS, LEAK, HELP, SETTINGS, SUPPORT)

    fun isTopLevel(route: String?) = route in tabs
}
