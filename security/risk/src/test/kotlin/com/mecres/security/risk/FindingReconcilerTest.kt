package com.mecres.security.risk

import com.google.common.truth.Truth.assertThat
import com.mecres.security.model.Finding
import com.mecres.security.model.FindingState
import com.mecres.security.model.FindingType
import com.mecres.security.model.Severity
import org.junit.Test
import java.time.Duration

class FindingReconcilerTest {
    private val r = FindingReconciler()
    private val later = T0.plus(Duration.ofHours(1))

    private fun open(type: FindingType, subject: String, sev: Severity, firstSeen: java.time.Instant = T0) =
        Finding(type, subject, sev, FindingState.OPEN, firstSeen, firstSeen)

    @Test fun `a new candidate opens a finding and is reported as new`() {
        val out = r.reconcile(emptyList(), listOf(Candidate(FindingType.SIDELOADED, "q", Severity.P1)), T0)
        assertThat(out.findings.single().state).isEqualTo(FindingState.OPEN)
        assertThat(out.newlyOpened.map { it.subject }).containsExactly("q")
    }

    @Test fun `an open finding seen again is updated, not new`() {
        val existing = listOf(open(FindingType.SIDELOADED, "q", Severity.P1))
        val out = r.reconcile(existing, listOf(Candidate(FindingType.SIDELOADED, "q", Severity.P1)), later)
        assertThat(out.newlyOpened).isEmpty()
        assertThat(out.findings.single().lastSeen).isEqualTo(later)
        assertThat(out.findings.single().firstSeen).isEqualTo(T0)
    }

    @Test fun `a serious finding stays serious when the next scan calls the app existing`() {
        val existing = listOf(open(FindingType.SIDELOADED, "q", Severity.P1))
        val out = r.reconcile(existing, listOf(Candidate(FindingType.SIDELOADED, "q", Severity.P2)), later)
        assertThat(out.findings.single().severity).isEqualTo(Severity.P1)
    }

    @Test fun `trusting an app lowers its finding`() {
        val existing = listOf(open(FindingType.SIDELOADED, "q", Severity.P1))
        val out = r.reconcile(existing, listOf(Candidate(FindingType.SIDELOADED, "q", Severity.P3, lowersExisting = true)), later)
        assertThat(out.findings.single().severity).isEqualTo(Severity.P3)
    }

    @Test fun `a patch finding can get more serious as it ages`() {
        val existing = listOf(open(FindingType.OLD_SECURITY_PATCH, DeviceSubject.SECURITY_PATCH, Severity.P3))
        val out = r.reconcile(existing, listOf(Candidate(FindingType.OLD_SECURITY_PATCH, DeviceSubject.SECURITY_PATCH, Severity.P2)), later)
        assertThat(out.findings.single().severity).isEqualTo(Severity.P2)
    }

    @Test fun `an open finding that is gone is marked fixed and reported`() {
        val existing = listOf(open(FindingType.SIDELOADED, "q", Severity.P1))
        val out = r.reconcile(existing, emptyList(), later)
        assertThat(out.findings.single().state).isEqualTo(FindingState.FIXED)
        assertThat(out.newlyFixed.map { it.subject }).containsExactly("q")
    }

    @Test fun `a fixed finding that comes back reopens as new`() {
        val existing = listOf(open(FindingType.USB_DEBUGGING, "usb", Severity.P2).copy(state = FindingState.FIXED))
        val out = r.reconcile(existing, listOf(Candidate(FindingType.USB_DEBUGGING, "usb", Severity.P2)), later)
        assertThat(out.findings.single().state).isEqualTo(FindingState.OPEN)
        assertThat(out.findings.single().firstSeen).isEqualTo(later)
        assertThat(out.newlyOpened).hasSize(1)
    }

    @Test fun `a dismissed finding stays dismissed until its date`() {
        val dismissed = open(FindingType.DEVELOPER_OPTIONS, "dev", Severity.P3)
            .copy(state = FindingState.DISMISSED, dismissedUntil = T0.plus(Duration.ofDays(30)))
        val c = listOf(Candidate(FindingType.DEVELOPER_OPTIONS, "dev", Severity.P3))
        assertThat(r.reconcile(listOf(dismissed), c, later).findings.single().state).isEqualTo(FindingState.DISMISSED)
        val after = r.reconcile(listOf(dismissed), c, T0.plus(Duration.ofDays(31)))
        assertThat(after.findings.single().state).isEqualTo(FindingState.OPEN)
        assertThat(after.newlyOpened).hasSize(1)
    }

    @Test fun `SIM change stays open after the check that found it, for 7 days`() {
        val sim = open(FindingType.SIM_CHANGED, DeviceSubject.SIM, Severity.P1)
        assertThat(r.reconcile(listOf(sim), emptyList(), T0.plus(Duration.ofDays(6))).findings.single().state).isEqualTo(FindingState.OPEN)
        assertThat(r.reconcile(listOf(sim), emptyList(), T0.plus(Duration.ofDays(8))).findings.single().state).isEqualTo(FindingState.FIXED)
    }

    @Test fun `findings for other subjects are left alone during a partial scan`() {
        val a = open(FindingType.SMS_READ, "a", Severity.P2)
        val b = open(FindingType.SMS_READ, "b", Severity.P2)
        val out = r.reconcile(listOf(a, b), emptyList(), later, scope = ReconcileScope.Packages(setOf("a")))
        assertThat(out.findings.first { it.subject == "a" }.state).isEqualTo(FindingState.FIXED)
        assertThat(out.findings.first { it.subject == "b" }.state).isEqualTo(FindingState.OPEN)
    }

    @Test fun `a device check leaves app findings alone`() {
        val a = open(FindingType.SMS_READ, "a", Severity.P2)
        val usb = open(FindingType.USB_DEBUGGING, DeviceSubject.USB_DEBUGGING, Severity.P2)
        val out = r.reconcile(listOf(a, usb), emptyList(), later, scope = ReconcileScope.Device)
        assertThat(out.findings.first { it.subject == "a" }.state).isEqualTo(FindingState.OPEN)
        assertThat(out.findings.first { it.type == FindingType.USB_DEBUGGING }.state).isEqualTo(FindingState.FIXED)
    }

    // ---- Only what changed is written ----

    @Test fun `seeing the same finding again writes nothing until a day has passed`() {
        val existing = listOf(open(FindingType.SMS_READ, "a", Severity.P2))
        val c = listOf(Candidate(FindingType.SMS_READ, "a", Severity.P2))
        assertThat(r.reconcile(existing, c, later).changed).isEmpty()
        assertThat(r.reconcile(existing, c, T0.plus(Duration.ofHours(25))).changed).hasSize(1)
        assertThat(r.reconcile(existing, c, T0.minus(Duration.ofDays(400))).changed).hasSize(1)
    }

    @Test fun `new, fixed and re-ranked findings are written, untouched ones are not`() {
        val gone = open(FindingType.SMS_READ, "gone", Severity.P2)
        val worse = open(FindingType.OLD_SECURITY_PATCH, DeviceSubject.SECURITY_PATCH, Severity.P3)
        val old = open(FindingType.SMS_READ, "old", Severity.P2).copy(state = FindingState.FIXED)
        val c = listOf(Candidate(FindingType.SMS_READ, "new", Severity.P1), Candidate(worse.type, worse.subject, Severity.P2))
        val out = r.reconcile(listOf(gone, worse, old), c, later)
        assertThat(out.changed.map { it.subject }).containsExactly("gone", worse.subject, "new")
        assertThat(out.changed.single { it.subject == "gone" }.lastSeen).isEqualTo(later)
    }
}
