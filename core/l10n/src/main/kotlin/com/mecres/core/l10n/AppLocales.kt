package com.mecres.core.l10n

/** One of the 35 app languages Arif approved on 2026-12-19 (same list in both apps). */
data class AppLocale(
    val tag: String,
    val nativeName: String,
    val englishName: String,
    val isRtl: Boolean = false,
) {
    /**
     * Android resource folder, exactly as the translation files are supplied (2026-12-19):
     * Hebrew and Indonesian use the old codes iw and in (most reliable on Android),
     * Portuguese (Brazil) uses -rBR, Chinese uses script qualifiers.
     */
    val resourceFolder: String
        get() = when (tag) {
            "en" -> "values"
            "he" -> "values-iw"
            "id" -> "values-in"
            "pt-BR" -> "values-pt-rBR"
            "zh-Hans" -> "values-b+zh+Hans"
            "zh-Hant" -> "values-b+zh+Hant"
            else -> "values-$tag"
        }
}

object AppLocales {
    val all: List<AppLocale> = listOf(
        AppLocale("en", "English", "English"),
        AppLocale("es", "Español", "Spanish"),
        AppLocale("pt-BR", "Português (Brasil)", "Portuguese (Brazil)"),
        AppLocale("fr", "Français", "French"),
        AppLocale("de", "Deutsch", "German"),
        AppLocale("ru", "Русский", "Russian"),
        AppLocale("ar", "العربية", "Arabic", isRtl = true),
        AppLocale("it", "Italiano", "Italian"),
        AppLocale("nl", "Nederlands", "Dutch"),
        AppLocale("pl", "Polski", "Polish"),
        AppLocale("uk", "Українська", "Ukrainian"),
        AppLocale("tr", "Türkçe", "Turkish"),
        AppLocale("ro", "Română", "Romanian"),
        AppLocale("el", "Ελληνικά", "Greek"),
        AppLocale("hi", "हिन्दी", "Hindi"),
        AppLocale("bn", "বাংলা", "Bengali"),
        AppLocale("ur", "اردو", "Urdu", isRtl = true),
        AppLocale("ta", "தமிழ்", "Tamil"),
        AppLocale("te", "తెలుగు", "Telugu"),
        AppLocale("mr", "मराठी", "Marathi"),
        AppLocale("gu", "ગુજરાતી", "Gujarati"),
        AppLocale("kn", "ಕನ್ನಡ", "Kannada"),
        AppLocale("pa", "ਪੰਜਾਬੀ", "Punjabi"),
        AppLocale("id", "Bahasa Indonesia", "Indonesian"),
        AppLocale("ms", "Bahasa Melayu", "Malay"),
        AppLocale("vi", "Tiếng Việt", "Vietnamese"),
        AppLocale("th", "ไทย", "Thai"),
        AppLocale("fil", "Filipino", "Filipino"),
        AppLocale("ja", "日本語", "Japanese"),
        AppLocale("ko", "한국어", "Korean"),
        AppLocale("zh-Hans", "简体中文", "Chinese, Simplified"),
        AppLocale("zh-Hant", "繁體中文", "Chinese, Traditional"),
        AppLocale("fa", "فارسی", "Persian", isRtl = true),
        AppLocale("he", "עברית", "Hebrew", isRtl = true),
        AppLocale("sw", "Kiswahili", "Swahili"),
    )

    /** Android pseudo-locales used by the screenshot tests only (long text, right to left). */
    val pseudoLocales = listOf("en-XA", "ar-XB")

    private val byTag = all.associateBy { it.tag }

    fun byTag(tag: String): AppLocale? = byTag[tag]

    /** Content of res/xml/locales_config.xml. A unit test in the app checks the file matches this. */
    fun localesConfigXml(): String = buildString {
        append("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n")
        append("<locale-config xmlns:android=\"http://schemas.android.com/apk/res/android\">\n")
        all.forEach { append("    <locale android:name=\"${it.tag}\" />\n") }
        append("</locale-config>\n")
    }
}
