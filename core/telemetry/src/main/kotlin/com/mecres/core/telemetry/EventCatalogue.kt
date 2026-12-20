package com.mecres.core.telemetry

enum class PropType { STRING, INT, BOOLEAN }

data class EventSpec(val name: String, val props: Map<String, PropType> = emptyMap())

/** The only events and properties that may leave the phone (S9). Anything else is dropped. */
class EventCatalogue(val specs: List<EventSpec>) {
    private val byName = specs.associateBy { it.name }

    init { require(byName.size == specs.size) { "Duplicate event name in catalogue" } }

    val names: Set<String> get() = byName.keys

    fun spec(name: String): EventSpec? = byName[name]

    /** Returns allowed properties, or null if a property has the wrong type. */
    fun filter(name: String, props: Map<String, Any>): Map<String, Any>? {
        val spec = byName[name] ?: return null
        val out = LinkedHashMap<String, Any>()
        for ((k, v) in props) {
            val type = spec.props[k] ?: continue
            val ok = when (type) {
                PropType.STRING -> v is String
                PropType.INT -> v is Int || v is Long
                PropType.BOOLEAN -> v is Boolean
            }
            if (!ok) return null
            out[k] = v
        }
        return out
    }
}
