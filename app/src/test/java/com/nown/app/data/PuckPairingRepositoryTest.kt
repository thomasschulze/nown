package com.nown.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Storing the paired puck, on real SharedPreferences, in the format earlier versions wrote. */
@RunWith(RobolectricTestRunner::class)
class PuckPairingRepositoryTest {
    private val dataSource = PreferencesDataSource(RuntimeEnvironment.getApplication())
    private val pairing = PuckPairingRepository(dataSource)

    @Test
    fun `nothing is paired on a fresh install`() {
        assertFalse(pairing.hasPairedPuck())
        assertNull(pairing.tokenHash())
        assertNull(pairing.displayId())
    }

    @Test
    fun `a saved pairing reads back`() {
        pairing.save(tokenHash = "aGFzaA==", displayId = "NW-1A2B-3C4D")

        assertTrue(pairing.hasPairedPuck())
        assertEquals("aGFzaA==", pairing.tokenHash())
        assertEquals("NW-1A2B-3C4D", pairing.displayId())
    }

    @Test
    fun `the pairing stays under the keys earlier versions used`() {
        pairing.save(tokenHash = "aGFzaA==", displayId = "NW-1A2B-3C4D")

        // Literal key names on purpose: renaming them would unpair every existing install.
        assertEquals("aGFzaA==", dataSource.string("nfc_token_hash"))
        assertEquals("NW-1A2B-3C4D", dataSource.string("nfc_tag_display_id"))
    }

    @Test
    fun `a pairing written by an earlier version is read`() {
        dataSource.edit {
            putString("nfc_token_hash", "aGFzaA==")
            putString("nfc_tag_display_id", "NW-1A2B-3C4D")
        }

        assertTrue(pairing.hasPairedPuck())
        assertEquals("NW-1A2B-3C4D", pairing.displayId())
    }

    @Test
    fun `a blank stored hash is no pairing`() {
        dataSource.edit { putString("nfc_token_hash", "   ") }

        assertFalse(pairing.hasPairedPuck())
        assertNull(pairing.tokenHash())
    }
}
