package com.nown.app.device

import org.junit.Assert.assertEquals
import org.junit.Test

/** The phone's name shown in Settings ("Detected: …"). */
class DeviceProfileTest {
    private fun name(manufacturer: String, brand: String, model: String) =
        DeviceProfile(manufacturer, brand, model, ReliabilityProfile.STANDARD).displayName

    @Test
    fun `brand and model are joined`() {
        assertEquals("google Pixel 9", name("Google", "google", "Pixel 9"))
    }

    @Test
    fun `a brand repeated as the model appears once`() {
        assertEquals("POCO", name("Xiaomi", "POCO", "poco"))
    }

    @Test
    fun `blank parts are left out`() {
        assertEquals("Redmi Note 13", name("Xiaomi", "", "Redmi Note 13"))
        assertEquals("Redmi", name("Xiaomi", "Redmi", " "))
    }

    @Test
    fun `without brand and model the manufacturer or a generic name is used`() {
        assertEquals("Xiaomi", name("Xiaomi", "", ""))
        assertEquals("Android", name("", "", ""))
    }
}
