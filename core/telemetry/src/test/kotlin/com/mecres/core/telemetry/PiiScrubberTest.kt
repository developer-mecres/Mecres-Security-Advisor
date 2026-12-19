package com.mecres.core.telemetry

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PiiScrubberTest {
    private val scrubber = PiiScrubber(ownPackagePrefix = "com.mecres.")

    @Test fun `phone numbers are removed`() {
        val out = scrubber.scrub("Call +91 98765 43210 or 1-888-495-8501 now")
        assertThat(out).doesNotContain("98765")
        assertThat(out).doesNotContain("495-8501")
    }

    @Test fun `codes and account numbers are removed`() {
        assertThat(scrubber.scrub("Your OTP is 482913")).doesNotContain("482913")
        assertThat(scrubber.scrub("A/c XX1234 debited")).doesNotContain("1234")
    }

    @Test fun `emails and links are removed`() {
        val out = scrubber.scrub("mail a@b.com or open https://sbi-kyc-update.co/verify and bit.ly/x1")
        assertThat(out).doesNotContain("a@b.com")
        assertThat(out).doesNotContain("sbi-kyc-update")
        assertThat(out).doesNotContain("bit.ly")
    }

    @Test fun `other apps package names are removed but ours stay`() {
        val out = scrubber.scrub("crash in com.quickloan.pro.MainActivity via com.mecres.securityadvisor.scan.Scanner")
        assertThat(out).doesNotContain("quickloan")
        assertThat(out).contains("com.mecres.securityadvisor.scan.Scanner")
    }

    @Test fun `framework class names stay so stack traces still help`() {
        val out = scrubber.scrub("at android.content.pm.PackageManager.getInstalledPackages and java.lang.IllegalStateException")
        assertThat(out).contains("android.content.pm.PackageManager")
        assertThat(out).contains("java.lang.IllegalStateException")
    }

    @Test fun `plain words pass through`() {
        assertThat(scrubber.scrub("Scan finished with 3 findings")).isEqualTo("Scan finished with 3 findings")
    }
}
