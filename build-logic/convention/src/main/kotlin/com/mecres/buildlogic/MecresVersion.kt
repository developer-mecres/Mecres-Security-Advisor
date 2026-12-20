package com.mecres.buildlogic

import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Properties

data class VersionProps(val date: LocalDate, val counter: Int)

data class AppVersion(val name: String, val code: Int)

/**
 * Mecres version scheme (S8, same as Battery Doctor):
 * versionName = UTC build date YYYY.MM.DD, versionCode = YYYYMMDDNN.
 */
object MecresVersion {
    private val nameFormat = DateTimeFormatter.ofPattern("yyyy.MM.dd")
    private val codeFormat = DateTimeFormatter.ofPattern("yyyyMMdd")

    fun compute(date: LocalDate, counter: Int): AppVersion {
        require(counter in 1..99) { "Same-day counter must be 1 to 99, was $counter" }
        val code = (date.format(codeFormat) + counter.toString().padStart(2, '0')).toInt()
        return AppVersion(date.format(nameFormat), code)
    }

    /** Uses the stored counter only when it was written on the build day. */
    fun fromProperties(props: VersionProps?, today: LocalDate): AppVersion =
        if (props != null && props.date == today) compute(today, props.counter) else compute(today, 1)

    fun bump(props: VersionProps?, today: LocalDate): VersionProps {
        if (props == null || props.date != today) return VersionProps(today, 1)
        check(props.counter < 99) { "More than 99 builds on $today; wait for the next UTC day" }
        return VersionProps(today, props.counter + 1)
    }

    fun readProperties(file: File): VersionProps? {
        if (!file.exists()) return null
        val p = Properties().apply { file.inputStream().use { load(it) } }
        val date = p.getProperty("date")?.let { LocalDate.parse(it) } ?: return null
        val counter = p.getProperty("counter")?.toIntOrNull() ?: return null
        return VersionProps(date, counter)
    }

    fun writeProperties(file: File, props: VersionProps) {
        file.writeText("# Written by ./gradlew bumpVersionCode (CI). versionCode = YYYYMMDD + counter.\ndate=${props.date}\ncounter=${props.counter}\n")
    }
}
