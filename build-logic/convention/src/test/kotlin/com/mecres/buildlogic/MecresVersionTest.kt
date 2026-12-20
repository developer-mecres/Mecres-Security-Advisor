package com.mecres.buildlogic

import com.google.common.truth.Truth.assertThat
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.LocalDate

class MecresVersionTest {
    @get:Rule val tmp = TemporaryFolder()

    private val dec19 = LocalDate.of(2026, 12, 19)

    @Test fun `version name is the build date with dots`() {
        val v = MecresVersion.compute(dec19, counter = 1)
        assertThat(v.name).isEqualTo("2026.12.19")
    }

    @Test fun `version code is YYYYMMDDNN`() {
        assertThat(MecresVersion.compute(dec19, 1).code).isEqualTo(2026121901)
        assertThat(MecresVersion.compute(dec19, 12).code).isEqualTo(2026121912)
    }

    @Test fun `single digit months and days are zero padded`() {
        val v = MecresVersion.compute(LocalDate.of(2027, 1, 5), 3)
        assertThat(v.name).isEqualTo("2027.01.05")
        assertThat(v.code).isEqualTo(2027010503)
    }

    @Test fun `counter must be 1 to 99`() {
        assertThrows(IllegalArgumentException::class.java) { MecresVersion.compute(dec19, 0) }
        assertThrows(IllegalArgumentException::class.java) { MecresVersion.compute(dec19, 100) }
    }

    @Test fun `counter from properties only counts on the same day`() {
        val sameDay = MecresVersion.fromProperties(VersionProps(dec19, 4), dec19)
        assertThat(sameDay.code).isEqualTo(2026121904)
        val nextDay = MecresVersion.fromProperties(VersionProps(dec19, 4), dec19.plusDays(1))
        assertThat(nextDay.code).isEqualTo(2026122001)
    }

    @Test fun `missing properties start at counter 1`() {
        val v = MecresVersion.fromProperties(null, dec19)
        assertThat(v.code).isEqualTo(2026121901)
    }

    @Test fun `bump increments on the same day and resets on a new day`() {
        assertThat(MecresVersion.bump(VersionProps(dec19, 1), dec19)).isEqualTo(VersionProps(dec19, 2))
        assertThat(MecresVersion.bump(VersionProps(dec19, 7), dec19.plusDays(3))).isEqualTo(VersionProps(dec19.plusDays(3), 1))
        assertThat(MecresVersion.bump(null, dec19)).isEqualTo(VersionProps(dec19, 1))
    }

    @Test fun `bump past 99 on one day fails instead of wrapping`() {
        assertThrows(IllegalStateException::class.java) { MecresVersion.bump(VersionProps(dec19, 99), dec19) }
    }

    @Test fun `version code always stays below Int max`() {
        val v = MecresVersion.compute(LocalDate.of(2099, 12, 31), 99)
        assertThat(v.code).isLessThan(Int.MAX_VALUE)
    }

    @Test fun `properties round trip through a file`() {
        val f = tmp.newFile("version.properties")
        MecresVersion.writeProperties(f, VersionProps(dec19, 5))
        assertThat(MecresVersion.readProperties(f)).isEqualTo(VersionProps(dec19, 5))
    }

    @Test fun `reading a missing file gives null`() {
        assertThat(MecresVersion.readProperties(tmp.root.resolve("nope.properties"))).isNull()
    }
}
