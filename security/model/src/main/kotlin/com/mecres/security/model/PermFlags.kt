package com.mecres.security.model

/** Access an app holds. Bit values are stored in app_snapshot.perm_flags: never renumber. */
enum class PermFlag(val bit: Int) {
    SMS(1), NOTIF(2), A11Y(4), MIC(8), CAM(16), LOC(32), INSTALL_UNKNOWN(64);

    companion object {
        /** The three accesses the app alerts about (section 1). */
        val coreRisky: List<PermFlag> = listOf(SMS, NOTIF, A11Y)
        /** The microphone, camera and location audit (section 11). */
        val sensors: List<PermFlag> = listOf(MIC, CAM, LOC)
    }
}

@JvmInline
value class PermFlags(val bits: Int) {
    operator fun contains(flag: PermFlag): Boolean = bits and flag.bit != 0
    operator fun plus(flag: PermFlag): PermFlags = PermFlags(bits or flag.bit)
    fun toSet(): Set<PermFlag> = PermFlag.entries.filterTo(LinkedHashSet()) { it in this }
    fun any(of: Collection<PermFlag>): Boolean = of.any { it in this }

    companion object {
        val NONE = PermFlags(0)
        fun of(vararg flags: PermFlag) = PermFlags(flags.fold(0) { acc, f -> acc or f.bit })
        fun of(flags: Iterable<PermFlag>) = PermFlags(flags.fold(0) { acc, f -> acc or f.bit })
    }
}
