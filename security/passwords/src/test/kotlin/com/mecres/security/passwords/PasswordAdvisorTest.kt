package com.mecres.security.passwords

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PasswordAdvisorTest {
    @Test fun `Chrome only on Android and computers means Google Password Manager is enough`() {
        listOf(Devices.JUST_THIS_PHONE, Devices.TWO_OR_THREE, Devices.FOUR_OR_MORE).forEach { d ->
            listOf(OtherDevices.NOTHING_ELSE, OtherDevices.WINDOWS_OR_MAC).forEach { o ->
                val r = PasswordAdvisor.recommend(Answers(d, o, Browsers.ONLY_CHROME))
                assertThat(r).isEqualTo(Recommendation.GooglePasswordManager)
            }
        }
    }

    @Test fun `iPhone or iPad means a cross-platform manager`() {
        Browsers.entries.forEach { b ->
            val r = PasswordAdvisor.recommend(Answers(Devices.TWO_OR_THREE, OtherDevices.IPHONE_OR_IPAD, b))
            assertThat(r).isEqualTo(Recommendation.CrossPlatform)
        }
    }

    @Test fun `several browsers or no Chrome means a cross-platform manager`() {
        listOf(Browsers.CHROME_AND_OTHERS, Browsers.NOT_CHROME).forEach { b ->
            assertThat(PasswordAdvisor.recommend(Answers(Devices.JUST_THIS_PHONE, OtherDevices.NOTHING_ELSE, b)))
                .isEqualTo(Recommendation.CrossPlatform)
        }
    }

    @Test fun `all 27 answer combinations give an answer`() {
        var google = 0
        Devices.entries.forEach { d -> OtherDevices.entries.forEach { o -> Browsers.entries.forEach { b ->
            if (PasswordAdvisor.recommend(Answers(d, o, b)) == Recommendation.GooglePasswordManager) google++
        } } }
        assertThat(google).isEqualTo(6)
    }

    @Test fun `cross-platform choices are Bitwarden, Dashlane and LastPass`() {
        assertThat(PasswordAdvisor.crossPlatformChoices).containsExactly("Bitwarden", "Dashlane", "LastPass").inOrder()
    }

    @Test fun `Google advice includes on-device encryption and Arif's warning`() {
        val tips = PasswordAdvisor.tips(Recommendation.GooglePasswordManager)
        assertThat(tips).contains(Tip.TURN_ON_ON_DEVICE_ENCRYPTION)
        assertThat(PasswordAdvisor.ENCRYPTION_WARNING)
            .isEqualTo("Keep at least one other device signed in, or you could lose access to your saved passwords.")
    }

    @Test fun `an unfinished interview has no recommendation`() {
        assertThat(PasswordAdvisor.recommendOrNull(null, OtherDevices.NOTHING_ELSE, Browsers.ONLY_CHROME)).isNull()
    }
}
