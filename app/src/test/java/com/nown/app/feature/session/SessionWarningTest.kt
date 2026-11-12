package com.nown.app.feature.session

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SessionWarningTest {
    private fun warning(
        accessibilityEnabled: Boolean = true,
        usageAccessGranted: Boolean = true,
        nfcAvailable: Boolean = true,
        nfcEnabled: Boolean = true,
        isXiaomiFamily: Boolean = false,
        isIgnoringBattery: Boolean = true,
        hyperOsAutostartConfirmed: Boolean = true,
    ) = sessionWarning(
        accessibilityEnabled = accessibilityEnabled,
        usageAccessGranted = usageAccessGranted,
        nfcAvailable = nfcAvailable,
        nfcEnabled = nfcEnabled,
        isXiaomiFamily = isXiaomiFamily,
        isIgnoringBattery = isIgnoringBattery,
        hyperOsAutostartConfirmed = hyperOsAutostartConfirmed,
    )

    @Test
    fun `fully protected session shows no warning`() {
        assertNull(warning())
        assertNull(warning(isXiaomiFamily = true))
    }

    @Test
    fun `missing detection permissions take priority`() {
        assertEquals(
            SessionWarning.ACCESSIBILITY,
            warning(accessibilityEnabled = false, usageAccessGranted = false, nfcEnabled = false),
        )
        assertEquals(SessionWarning.USAGE_ACCESS, warning(usageAccessGranted = false, nfcEnabled = false))
    }

    @Test
    fun `disabled nfc is reported before hyperos restrictions`() {
        assertEquals(
            SessionWarning.NFC_DISABLED,
            warning(nfcEnabled = false, isXiaomiFamily = true, isIgnoringBattery = false),
        )
    }

    @Test
    fun `device without nfc never shows the nfc warning`() {
        assertNull(warning(nfcAvailable = false, nfcEnabled = false))
        assertEquals(
            SessionWarning.HYPEROS_BATTERY,
            warning(nfcAvailable = false, nfcEnabled = false, isXiaomiFamily = true, isIgnoringBattery = false),
        )
    }

    @Test
    fun `hyperos battery comes before autostart and only applies to xiaomi devices`() {
        assertEquals(
            SessionWarning.HYPEROS_BATTERY,
            warning(isXiaomiFamily = true, isIgnoringBattery = false, hyperOsAutostartConfirmed = false),
        )
        assertEquals(
            SessionWarning.HYPEROS_AUTOSTART,
            warning(isXiaomiFamily = true, hyperOsAutostartConfirmed = false),
        )
        assertNull(warning(isIgnoringBattery = false, hyperOsAutostartConfirmed = false))
    }
}
