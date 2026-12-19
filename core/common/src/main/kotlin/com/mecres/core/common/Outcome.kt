package com.mecres.core.common

/** Result type for calls that can fail in expected ways (network, missing permission). */
sealed interface Outcome<out T> {
    data class Ok<T>(val value: T) : Outcome<T>
    data class Failed(val reason: String, val cause: Throwable? = null) : Outcome<Nothing>
}

inline fun <T> outcomeOf(block: () -> T): Outcome<T> =
    try { Outcome.Ok(block()) } catch (e: Exception) { Outcome.Failed(e.javaClass.simpleName, e) }
