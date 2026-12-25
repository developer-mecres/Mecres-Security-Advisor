package com.mecres.security.shield

import com.google.common.truth.Truth.assertWithMessage
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class DeceptiveLinksTest {
    private val rules = WarningSignRules()

    @Test fun `misleading links are flagged as lookalikes`() {
        listOf(
            "open http://paytm.com@evil.example/login",
            "go to www.paytm.com@evil.example/kyc",
            "see http://45.33.32.156/verify",
            "see 45.33.32.156/verify",
            "see http://3232235777/",
            "visit xn--pypal-4ve.com today",
            "visit p\u0430ypal.com today",
            "visit \u0430\u0440\u0440\u04CF\u0435.com today",
            "visit p\u200Ba\u0443tm.com today",
        ).forEach { assertWithMessage(it).that(rules.detect(TextCleaner.clean(it, 2000).text)).contains(WarningSign.LOOKALIKE_LINK) }
    }

    @Test fun `ordinary text is not flagged`() {
        listOf(
            "write to help@paytm.com or john.doe@gmail.com",
            "open http://192.168.0.1 to set up your router",
            "update to version 1.2.3.4 tonight",
            "the subnet is 8.8.8.0/24",
            "read https://example.com/@someone",
            "http://1.2.3.4.example.com is a name, not an address",
            "m\u00fcller.de is our bakery",
            "\u092f\u0939 \u0926\u0947\u0916\u0947\u0902example.com",
            "\u042d\u0442\u043e \u0432\u0441\u0435.\u0421\u043f\u0430\u0441\u0438\u0431\u043e",
            "dose 5\u03bcg.take daily",
            "see you at 6.30, bring ID",
        ).forEach { assertWithMessage(it).that(rules.detect(TextCleaner.clean(it, 2000).text)).doesNotContain(WarningSign.LOOKALIKE_LINK) }
    }

    @Test fun `hidden characters cannot split a warning word`() {
        val t = TextCleaner.clean("share the O\u200BT\u202EP now", 2000).text
        assertThat(rules.detect(t)).contains(WarningSign.ASKS_FOR_CODE)
    }

    @Test fun `full width letters are folded`() {
        assertThat(TextCleaner.clean("\uff2f\uff34\uff30", 2000).text).isEqualTo("OTP")
    }

    @Test fun `hidden characters do not make short text look cut`() {
        val c = TextCleaner.clean("hi\u200B".repeat(100), 2000)
        assertThat(c.checkedLength).isEqualTo(300)
        assertThat(c.text).isEqualTo("hi".repeat(100))
    }

    @Test fun `huge input is capped`() {
        val c = TextCleaner.clean("\uFDFA".repeat(100_000), 2000)
        assertThat(c.text.length).isAtMost(4000)
        assertThat(c.checkedLength).isEqualTo(2000)
    }
}
