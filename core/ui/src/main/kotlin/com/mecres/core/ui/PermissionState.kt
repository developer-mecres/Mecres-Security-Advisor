package com.mecres.core.ui


/** Permission row states (S7): Allow, then Done once granted; unreadable settings ask the user to confirm. */
sealed interface PermissionState {
    data object Ask : PermissionState
    data object Done : PermissionState
    /** Xiaomi Autostart and shortcuts: Android can't read them. */
    data object PleaseCheck : PermissionState
    data object UserConfirmed : PermissionState
}

data class PermissionRowStrings(
    val done: String,
    val pleaseCheck: String,
    val confirm: String,
    val userConfirmed: String,
)
