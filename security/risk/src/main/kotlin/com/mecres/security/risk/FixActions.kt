package com.mecres.security.risk

import com.mecres.security.model.FindingType

/** Where each finding's button goes (section 6). The Android layer maps these to intents. */
enum class FixAction(val needsUserConfirmInSystemDialog: Boolean = false) {
    UNINSTALL(needsUserConfirmInSystemDialog = true),
    ACCESSIBILITY_SETTINGS,
    NOTIFICATION_ACCESS_SETTINGS,
    APP_DETAILS,
    UNKNOWN_SOURCES_FOR_APP,
    DEVELOPER_OPTIONS,
    SECURITY_SETTINGS,
    SYSTEM_UPDATE,
    PLAY_PROTECT,
    WIFI_SETTINGS,
    SAFETY_HELP,
}

object FixActions {
    fun primary(type: FindingType): FixAction = when (type) {
        FindingType.SIDELOADED -> FixAction.UNINSTALL
        FindingType.ACCESSIBILITY -> FixAction.ACCESSIBILITY_SETTINGS
        FindingType.NOTIFICATION_ACCESS -> FixAction.NOTIFICATION_ACCESS_SETTINGS
        FindingType.SMS_READ, FindingType.ODD_SENSOR_ACCESS -> FixAction.APP_DETAILS
        FindingType.INSTALL_UNKNOWN_APPS -> FixAction.UNKNOWN_SOURCES_FOR_APP
        FindingType.USB_DEBUGGING, FindingType.DEVELOPER_OPTIONS -> FixAction.DEVELOPER_OPTIONS
        FindingType.NO_SCREEN_LOCK -> FixAction.SECURITY_SETTINGS
        FindingType.OLD_SECURITY_PATCH -> FixAction.SYSTEM_UPDATE
        FindingType.NO_ANTIVIRUS -> FixAction.PLAY_PROTECT
        FindingType.SIM_CHANGED -> FixAction.SAFETY_HELP
        FindingType.OPEN_WIFI -> FixAction.WIFI_SETTINGS
    }
}
