package com.mecres.security.shield

/**
 * Links built to mislead the reader: a fake name before "@", a bare internet address instead
 * of a name, or letters from another alphabet that look like Latin ones. Pure text, thread-safe,
 * never opens or looks anything up. Expects lower-case text already passed through [TextCleaner].
 */
object DeceptiveLinks {
    /** `http://anything@host`: the part before "@" is not where the link goes. */
    private val schemeUserInfo = Regex("https?://[^\\s/?#]*@")

    /** `brand.com@host/path` without a scheme. A path is required, so e-mail addresses stay clean. */
    private val bareUserInfo =
        Regex("(?<![a-z0-9.@_-])(?:[a-z0-9-]++\\.)+(?:com|in|co|org|net|gov)@(?:[a-z0-9-]++\\.)+[a-z]{2,}/")

    private const val IPV4 = "((?:\\d{1,3}\\.){3}\\d{1,3})"
    private val schemeIp = Regex("https?://$IPV4(?![a-z0-9-]|\\.[a-z0-9])")

    /** Without a scheme a path with a letter is required: version numbers and subnets stay clean. */
    private val bareIp = Regex("(?<![a-z0-9./_-])$IPV4(?::\\d{1,5})?/[a-z0-9_-]*[a-z]")

    /** `http://3232235777/`: an address written as one number. */
    private val numberHost = Regex("https?://\\d{6,}(?![a-z0-9.-])")

    private val anyHost = Regex("(?:[\\p{L}\\p{M}\\p{N}-]++\\.)+[\\p{L}\\p{M}\\p{N}-]{2,}")

    /** Cyrillic letters that cannot be told apart from Latin ones. */
    private const val LOOKS_LATIN = "аеорсухѕіјһԁԛԝӏ"
    private val commonEndings = setOf("com", "net", "org", "in", "co", "info")

    fun found(lowerText: String): Boolean =
        schemeUserInfo.containsMatchIn(lowerText) || bareUserInfo.containsMatchIn(lowerText) ||
            hasIpLink(lowerText) || anyHost.findAll(lowerText).any { isDisguised(it.value) }

    private fun hasIpLink(t: String): Boolean = numberHost.containsMatchIn(t) ||
        (schemeIp.findAll(t) + bareIp.findAll(t)).any { isPublicAddress(it.groupValues[1]) }

    /** Home-router and other local addresses are normal in help messages. */
    private fun isPublicAddress(ip: String): Boolean {
        val p = ip.split('.').map { it.toInt() }
        if (p.any { it > 255 }) return false
        val local = p[0] == 0 || p[0] == 10 || p[0] == 127 || (p[0] == 192 && p[1] == 168) ||
            (p[0] == 172 && p[1] in 16..31) || (p[0] == 169 && p[1] == 254)
        return !local
    }

    /** Punycode, or a label that mixes (or wholly imitates) Latin letters. */
    fun isDisguised(host: String): Boolean {
        val labels = host.split('.')
        val ending = labels.last()
        if (ending.isEmpty() || !ending.all { it in 'a'..'z' }) return false
        val names = labels.dropLast(1)
        return names.any { it.startsWith("xn--") || mixesAlphabets(it) } ||
            (ending in commonEndings && names.any { imitatesLatin(it) })
    }

    private fun mixesAlphabets(label: String): Boolean =
        label.any { it in 'a'..'z' } && label.any { isCyrillicOrGreek(it) }

    private fun imitatesLatin(label: String): Boolean = label.length >= 3 && label.all { it in LOOKS_LATIN }

    /** Greek mu and omega are units ("5μg", "10kω"), not disguises. */
    private fun isCyrillicOrGreek(c: Char): Boolean {
        if (c == 'μ' || c == 'ω') return false
        val script = Character.UnicodeScript.of(c.code)
        return script == Character.UnicodeScript.CYRILLIC || script == Character.UnicodeScript.GREEK
    }
}
