package com.mecres.securityadvisor

/**
 * Recognises [keys] pressed in order within [windowMillis]. Used for the hidden internal-device
 * switch: it needs someone holding the phone, so no other app or link can turn it on.
 * Keeps at most keys.size presses. Thread-safe.
 */
class SecretSequence(private val keys: List<Int>, private val windowMillis: Long) {
    private val presses = ArrayDeque<Pair<Int, Long>>()

    /** True when this press completes the sequence. */
    @Synchronized
    fun onKey(code: Int, atMillis: Long): Boolean {
        presses.addLast(code to atMillis)
        if (presses.size > keys.size) presses.removeFirst()
        val match = presses.map { it.first } == keys && atMillis - presses.first().second <= windowMillis
        if (match) presses.clear()
        return match
    }
}
