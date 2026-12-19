package com.mecres.security.shield

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class WarningSignsTest {
    private val rules = WarningSignRules()

    @Test fun `the prototype KYC text shows KYC, blocked account, urgency and a look-alike link`() {
        val s = rules.detect("Your KYC has expired. Update now or your account will be blocked: sbi-kyc-update.co/verify")
        assertThat(s).containsAtLeast(WarningSign.KYC_UPDATE, WarningSign.ACCOUNT_BLOCKED, WarningSign.URGENCY, WarningSign.LOOKALIKE_LINK)
    }

    @Test fun `a normal text has no signs`() {
        assertThat(rules.detect("Hi, are we still meeting at 6 today? See you at the cafe.")).isEmpty()
    }

    @Test fun `a real bank OTP that says do not share is not asking for a code`() {
        val s = rules.detect("482913 is your OTP for a payment of Rs 499 at Amazon. Do not share it with anyone. -HDFC Bank")
        assertThat(s).doesNotContain(WarningSign.ASKS_FOR_CODE)
    }

    @Test fun `asking to share a code is a sign`() {
        assertThat(rules.detect("Please share the OTP you received to complete your refund")).contains(WarningSign.ASKS_FOR_CODE)
        assertThat(rules.detect("Kripya apna OTP batayein")).contains(WarningSign.ASKS_FOR_CODE)
    }

    @Test fun `link shorteners`() {
        assertThat(rules.detect("Claim here bit.ly/3xYz")).contains(WarningSign.LINK_SHORTENER)
        assertThat(rules.detect("see https://tinyurl.com/abc")).contains(WarningSign.LINK_SHORTENER)
    }

    @Test fun `official domains are not look-alikes`() {
        assertThat(rules.detect("Log in at https://www.onlinesbi.sbi to see your statement")).doesNotContain(WarningSign.LOOKALIKE_LINK)
        assertThat(rules.detect("Track at amazon.in/orders")).doesNotContain(WarningSign.LOOKALIKE_LINK)
    }

    @Test fun `brand names inside other domains are look-alikes`() {
        assertThat(rules.detect("Verify at hdfc-netbanking-secure.com now")).contains(WarningSign.LOOKALIKE_LINK)
        assertThat(rules.detect("paypal.com.account-check.ru")).contains(WarningSign.LOOKALIKE_LINK)
    }

    @Test fun `prizes and payment requests`() {
        assertThat(rules.detect("Congratulations! You have won a lucky draw prize of Rs 25 lakh")).contains(WarningSign.PRIZE)
        assertThat(rules.detect("Pay a processing fee of Rs 999 to release your loan")).contains(WarningSign.PAYMENT_REQUEST)
    }

    @Test fun `Hindi script works too`() {
        assertThat(rules.detect("आपका खाता बंद हो जाएगा, तुरंत KYC अपडेट करें")).containsAtLeast(WarningSign.ACCOUNT_BLOCKED, WarningSign.URGENCY, WarningSign.KYC_UPDATE)
    }

    @Test fun `case does not matter`() {
        assertThat(rules.detect("ACCOUNT WILL BE BLOCKED")).contains(WarningSign.ACCOUNT_BLOCKED)
    }
}
