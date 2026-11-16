package com.nown.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProtectionStatusTest {
    private fun status(
        accessibilityEnabled: Boolean = true,
        usageAccessGranted: Boolean = true,
        nfcAvailable: Boolean = true,
        nfcEnabled: Boolean = true,
        hasPairedPuck: Boolean = true,
        requiresHyperOsSetup: Boolean = false,
        batteryUnrestricted: Boolean = true,
        hyperOsAutostartConfirmed: Boolean = true,
        notificationsAllowed: Boolean = true,
    ) = ProtectionStatus(
        accessibilityEnabled = accessibilityEnabled,
        usageAccessGranted = usageAccessGranted,
        nfcAvailable = nfcAvailable,
        nfcEnabled = nfcEnabled,
        hasPairedPuck = hasPairedPuck,
        requiresHyperOsSetup = requiresHyperOsSetup,
        batteryUnrestricted = batteryUnrestricted,
        hyperOsAutostartConfirmed = hyperOsAutostartConfirmed,
        notificationsAllowed = notificationsAllowed,
    )

    // --- Readiness rules ------------------------------------------------------

    @Test
    fun `hyperos requirements only apply to xiaomi family devices`() {
        assertTrue(status(batteryUnrestricted = false, hyperOsAutostartConfirmed = false).hyperOsReady)
        assertTrue(status(requiresHyperOsSetup = true).hyperOsReady)
        assertFalse(status(requiresHyperOsSetup = true, batteryUnrestricted = false).hyperOsReady)
        assertFalse(status(requiresHyperOsSetup = true, hyperOsAutostartConfirmed = false).hyperOsReady)
    }

    @Test
    fun `detection needs accessibility and usage access`() {
        assertTrue(status().detectionReady)
        assertFalse(status(accessibilityEnabled = false).detectionReady)
        assertFalse(status(usageAccessGranted = false).detectionReady)
    }

    @Test
    fun `puck is ready only with nfc on and a paired puck`() {
        assertTrue(status().puckReady)
        assertFalse(status(nfcEnabled = false).puckReady)
        assertFalse(status(hasPairedPuck = false).puckReady)
        assertFalse(status(nfcAvailable = false, nfcEnabled = false).puckReady)
    }

    @Test
    fun `a recognized puck tap proves the puck and nothing else`() {
        val stale = status(
            accessibilityEnabled = false,
            nfcAvailable = false,
            nfcEnabled = false,
            hasPairedPuck = false,
            requiresHyperOsSetup = true,
            batteryUnrestricted = false,
        )

        val tapped = stale.afterPuckTap()

        assertTrue(tapped.puckReady)
        assertFalse(tapped.accessibilityEnabled)
        assertFalse(tapped.hyperOsReady)
        assertEquals(stale.copy(nfcAvailable = true, nfcEnabled = true, hasPairedPuck = true), tapped)
    }

    @Test
    fun `permissions combine detection and hyperos but not the puck`() {
        assertTrue(status(nfcEnabled = false, hasPairedPuck = false).permissionsReady)
        assertFalse(status(usageAccessGranted = false).permissionsReady)
        assertFalse(status(requiresHyperOsSetup = true, batteryUnrestricted = false).permissionsReady)
    }

    // --- Session warning priority -----------------------------------------------

    @Test
    fun `fully protected session shows no warning`() {
        assertNull(status().sessionWarning)
        assertNull(status(requiresHyperOsSetup = true).sessionWarning)
    }

    @Test
    fun `missing detection permissions take priority`() {
        assertEquals(
            SessionWarning.ACCESSIBILITY,
            status(accessibilityEnabled = false, usageAccessGranted = false, nfcEnabled = false).sessionWarning,
        )
        assertEquals(SessionWarning.USAGE_ACCESS, status(usageAccessGranted = false, nfcEnabled = false).sessionWarning)
    }

    @Test
    fun `disabled nfc is reported before hyperos restrictions`() {
        assertEquals(
            SessionWarning.NFC_DISABLED,
            status(nfcEnabled = false, requiresHyperOsSetup = true, batteryUnrestricted = false).sessionWarning,
        )
    }

    @Test
    fun `device without nfc never shows the nfc warning`() {
        assertNull(status(nfcAvailable = false, nfcEnabled = false).sessionWarning)
        assertEquals(
            SessionWarning.HYPEROS_BATTERY,
            status(
                nfcAvailable = false,
                nfcEnabled = false,
                requiresHyperOsSetup = true,
                batteryUnrestricted = false,
            ).sessionWarning,
        )
    }

    @Test
    fun `hyperos battery comes before autostart and only applies to xiaomi devices`() {
        assertEquals(
            SessionWarning.HYPEROS_BATTERY,
            status(requiresHyperOsSetup = true, batteryUnrestricted = false, hyperOsAutostartConfirmed = false)
                .sessionWarning,
        )
        assertEquals(
            SessionWarning.HYPEROS_AUTOSTART,
            status(requiresHyperOsSetup = true, hyperOsAutostartConfirmed = false).sessionWarning,
        )
        assertNull(status(batteryUnrestricted = false, hyperOsAutostartConfirmed = false).sessionWarning)
    }

    @Test
    fun `a missing puck alone is not a session warning`() {
        assertNull(status(hasPairedPuck = false).sessionWarning)
    }

    @Test
    fun `missing notification permission never affects readiness or warnings`() {
        val withoutNotifications = status(notificationsAllowed = false, requiresHyperOsSetup = true)
        assertTrue(withoutNotifications.permissionsReady)
        assertTrue(withoutNotifications.hyperOsReady)
        assertTrue(withoutNotifications.puckReady)
        assertNull(withoutNotifications.sessionWarning)
    }
}
