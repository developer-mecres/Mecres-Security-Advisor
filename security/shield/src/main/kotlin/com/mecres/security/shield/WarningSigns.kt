package com.mecres.security.shield

/**
 * The fixed list of warning signs (section 8). Results only ever use these; the on-device
 * model can pick from them but cannot add its own words.
 */
enum class WarningSign {
    ASKS_FOR_CODE,
    LOOKALIKE_LINK,
    LINK_SHORTENER,
    KYC_UPDATE,
    ACCOUNT_BLOCKED,
    PAYMENT_REQUEST,
    PRIZE,
    THREAT,
    NEW_NUMBER_FAMILY,
    URGENCY,
    HAS_LINK,
}

/** On-device warning-sign rules. English, Hindi and Hinglish to start; more per country later. */
class WarningSignRules {
    fun detect(text: String): Set<WarningSign> = detectWeighted(text).keys

    /** Each sign found with its weight; a message scoring 2 or more looks like a scam. */
    @Suppress("CyclomaticComplexMethod") fun detectWeighted(text: String): Map<WarningSign, Float> {
        val t = text.lowercase()
        val out = LinkedHashMap<WarningSign, Float>()
        fun put(sign: WarningSign, w: Float) { out[sign] = maxOf(out[sign] ?: 0f, w) }

        val hosts = Links.hosts(t)
        val deceptive = DeceptiveLinks.found(t)
        if (asksForCode(t, hasLink = hosts.isNotEmpty() || deceptive)) put(WarningSign.ASKS_FOR_CODE, 2f)
        if (deceptive || hosts.any { Links.isLookalike(it) }) put(WarningSign.LOOKALIKE_LINK, 2f)
        if (hosts.any { Links.isShortener(it) }) put(WarningSign.LINK_SHORTENER, 1f)
        if (hosts.isNotEmpty() && WarningSign.LOOKALIKE_LINK !in out && WarningSign.LINK_SHORTENER !in out) put(WarningSign.HAS_LINK, 0.5f)
        if (kyc.containsMatchIn(t) || hiKyc.any { t.contains(it) }) put(WarningSign.KYC_UPDATE, 1f)
        if (serviceCut.containsMatchIn(t)) put(WarningSign.ACCOUNT_BLOCKED, 1.5f)
        else if (blocked.containsMatchIn(t) || hiBlocked.any { t.contains(it) }) put(WarningSign.ACCOUNT_BLOCKED, 1f)
        if (advanceFee.containsMatchIn(t)) put(WarningSign.PAYMENT_REQUEST, 2f)
        else if (payment.containsMatchIn(t)) put(WarningSign.PAYMENT_REQUEST, 1f)
        if (prize.containsMatchIn(t)) put(WarningSign.PRIZE, 1.5f)
        if (threat.containsMatchIn(t)) put(WarningSign.THREAT, 1.5f)
        if (newNumber.containsMatchIn(t)) put(WarningSign.NEW_NUMBER_FAMILY, 1f)
        if (urgency.containsMatchIn(t) || hiUrgency.any { t.contains(it) }) put(WarningSign.URGENCY, 0.5f)
        return out
    }

    private fun asksForCode(t: String, hasLink: Boolean): Boolean {
        // "Enter this OTP" is how a real code is used; it only asks for trouble next to a link.
        val typed = if (hasLink) enterCode.findAll(t) else emptySequence()
        val m = (askCode.findAll(t) + askCodeHi.findAll(t) + typed).toList()
        return m.any { match ->
            val before = t.substring(maxOf(0, match.range.first - 12), match.range.first)
            !negation.containsMatchIn(before)
        }
    }

    private companion object {
        const val codeWords = "(?:otp|one[- ]time password|code|pin|upi pin|cvv|password|verification code|\\d+[- ]digit code)"
        val askCode = Regex("\\b(?:share|send|sending|tell|give|provide|forward|reply with)\\s+(?:me\\s+|us\\s+|it\\s+to\\s+us\\s+)?(?:the\\s+|your\\s+|this\\s+|apna\\s+)?(?:\\w+\\s+)?$codeWords\\b")
        val enterCode = Regex("\\benter\\s+(?:the\\s+|your\\s+|this\\s+)?(?:\\w+\\s+)?$codeWords\\b")
        val askCodeHi = Regex("(?:otp|pin|code)\\s+(?:batayein|bataye|batao|bhejein|bhejo|share karein|share kare)")
        val negation = Regex("(?:do not|don't|dont|never|not to|mat)\\s*$")
        val kyc = Regex("\\b(?:e-?kyc|kyc|update (?:your )?pan|pan (?:card )?(?:update|link)|link (?:your )?aadhaar)\\b")
        val hiKyc = listOf("केवाईसी")
        val serviceCut = Regex("\\b(?:power|electricity|connection|number|sim)\\b[^.]{0,40}\\b(?:will be (?:cut|disconnected|blocked)|disconnected)\\b|\\bwill be disconnected\\b|\\bpower will be cut\\b")
        val blocked = Regex("\\b(?:blocked|suspended|suspension|deactivated|disconnected|frozen|locked|limited|on hold|closed|will be (?:cut|deleted|cancelled|canceled|disabled|closed))\\b|\\bblock ho\\b|\\bband ho\\b")
        val hiBlocked = listOf("बंद", "ब्लॉक")
        val advanceFee = Regex("\\b(?:processing|registration|verification|release|activation|customs) (?:fee|charge)s?\\b|\\bpay (?:a |the )?(?:small )?fee\\b|\\bto release (?:the|your) (?:amount|loan|money)\\b")
        val payment = Regex("\\b(?:pay (?:now|rs|₹|inr|\\$)|pay the pending|pending bill|unpaid|delivery charge|send (?:rs|₹|inr|money|\\$)|update (?:your )?card|payment failed)\\b|\\bpay (?:rs|₹)\\s?\\d")
        val prize = Regex("\\b(?:you have won|you won|you've won|won (?:a|an|rs|₹)|winner|lottery|lucky draw|prize|gift card|claim (?:your )?(?:reward|prize|gift)|cashback reward|reward points|anniversary contest)\\b")
        val threat = Regex("\\b(?:arrest|police case|legal action|illegal activit(?:y|ies)|court notice|fir against)\\b")
        val newNumber = Regex("\\b(?:my new number|this is my new number|lost my phone|naya number)\\b")
        val urgency = Regex("\\b(?:now|immediately|urgent|urgently|right away|final warning|last chance|before midnight|within \\d+ (?:hours?|minutes?)|in \\d+ hours?|expires? today)\\b")
        val hiUrgency = listOf("तुरंत", "अभी", "turant", "jaldi")
    }
}

/** Link parsing for warning signs. Pure text; never opens or looks up a link. */
object Links {
    private val host = Regex("(?:https?://)?((?:[a-z0-9](?:[a-z0-9-]*[a-z0-9])?\\.)+[a-z]{2,})(?=[/\\s]|$|[),.:;!?])")
    private val shorteners = setOf(
        "bit.ly", "tinyurl.com", "t.ly", "cutt.ly", "is.gd", "rb.gy", "goo.su", "tiny.cc", "shorturl.at",
        "ow.ly", "buff.ly", "rebrand.ly", "t.co", "s.id", "v.gd", "shorte.st", "bitly.com",
    )
    private val brands: Map<String, Set<String>> = mapOf(
        "sbi" to setOf("onlinesbi.sbi", "sbi.co.in", "sbi.bank.in", "yonosbi.sbi", "sbicard.com"),
        "yono" to setOf("yonosbi.sbi", "onlinesbi.sbi"),
        "hdfc" to setOf("hdfcbank.com", "hdfc.bank.in", "hdfc.com"),
        "icici" to setOf("icicibank.com", "icici.bank.in"),
        "axis" to setOf("axisbank.com", "axis.bank.in"),
        "kotak" to setOf("kotak.com", "kotak.bank.in"),
        "paytm" to setOf("paytm.com", "paytmbank.com"),
        "phonepe" to setOf("phonepe.com"),
        "amazon" to setOf("amazon.in", "amazon.com", "amazon.co.uk", "amazon.de", "amazon.ae", "amazon.sa", "amazon.ca", "amazon.com.au", "amazon.fr", "amazon.it", "amazon.es", "amazon.de", "amazon.co.jp", "amazon.nl"),
        "flipkart" to setOf("flipkart.com"),
        "netflix" to setOf("netflix.com"),
        "paypal" to setOf("paypal.com", "paypal.me"),
        "google" to setOf("google.com", "google.co.in", "google.co.uk", "g.co"),
        "whatsapp" to setOf("whatsapp.com", "wa.me"),
        "fedex" to setOf("fedex.com"),
        "dhl" to setOf("dhl.com", "dhl.de", "dhl.co.uk"),
        "indiapost" to setOf("indiapost.gov.in"),
        "incometax" to setOf("incometax.gov.in"),
        "apple" to setOf("apple.com", "icloud.com"),
        "microsoft" to setOf("microsoft.com", "live.com", "outlook.com"),
        "aadhaar" to setOf("uidai.gov.in", "myaadhaar.uidai.gov.in"),
        "epfo" to setOf("epfindia.gov.in"),
    )

    fun hosts(lowerText: String): List<String> = host.findAll(lowerText).map { it.groupValues[1] }
        .filter { h -> h.substringAfterLast('.').length in 2..12 && h.any { it.isLetter() } }
        .toList()

    fun isShortener(h: String): Boolean = h.removePrefix("www.") in shorteners

    /** Words scammers glue to a brand: "sbikyc", "hdfcbank-secure", "securepaypal". */
    private val bait = setOf(
        "kyc", "bank", "online", "secure", "security", "login", "verify", "update", "support", "help", "care", "reward",
        "rewards", "card", "pay", "refund", "offer", "offers", "account", "service", "alert", "india", "in", "net", "app",
    )

    /** The brand as a word of its own (or glued to bait), so "pineapple.com" and "taxis.com" stay clean. */
    private fun mentions(host: String, brand: String): Boolean = host.split('.', '-').any { word ->
        word == brand || (word.startsWith(brand) && word.removePrefix(brand).trimEnd(Char::isDigit) in bait) ||
            (word.endsWith(brand) && word.removeSuffix(brand) in bait)
    }

    fun isLookalike(h: String): Boolean {
        val host = h.removePrefix("www.")
        return brands.any { (brand, official) ->
            mentions(host, brand) && official.none { host == it || host.endsWith(".$it") }
        }
    }
}
