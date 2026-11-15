package com.nown.app.nfc

import java.security.MessageDigest
import java.util.Base64
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PuckTokenTest {
    private val token = ByteArray(PuckToken.SIZE_BYTES) { it.toByte() }

    @Test
    fun `generated tokens have the expected size and differ`() {
        val first = PuckToken.generate()
        val second = PuckToken.generate()

        assertEquals(PuckToken.SIZE_BYTES, first.size)
        assertFalse(first.contentEquals(second))
    }

    @Test
    fun `stored hash matches the token it was made from`() {
        val stored = PuckToken.encodeHash(PuckToken.hash(token))

        assertTrue(PuckToken.matches(stored, token))
    }

    @Test
    fun `another token does not match`() {
        val stored = PuckToken.encodeHash(PuckToken.hash(token))
        val other = token.copyOf().also { it[0] = 99 }

        assertFalse(PuckToken.matches(stored, other))
    }

    @Test
    fun `missing pairing, missing token or a corrupted hash never match`() {
        val stored = PuckToken.encodeHash(PuckToken.hash(token))

        assertFalse(PuckToken.matches(null, token))
        assertFalse(PuckToken.matches("", token))
        assertFalse(PuckToken.matches(stored, null))
        assertFalse(PuckToken.matches("not base64 !!", token))
    }

    @Test
    fun `hashes stored by earlier versions still match`() {
        // Earlier versions stored SHA-256 as standard Base64 without line breaks
        // (android.util.Base64 NO_WRAP), which is exactly java.util.Base64.
        val legacyStored = Base64.getEncoder().encodeToString(
            MessageDigest.getInstance("SHA-256").digest(token),
        )

        assertTrue(PuckToken.matches(legacyStored, token))
        assertEquals(legacyStored, PuckToken.encodeHash(PuckToken.hash(token)))
    }

    @Test
    fun `display id uses the first four hash bytes as unsigned hex`() {
        val hash = byteArrayOf(0x00, 0xFF.toByte(), 0x7F, 0x80.toByte(), 0x11)

        assertEquals("NW-00FF-7F80", PuckToken.displayId(hash))
    }

    @Test
    fun `display id does not depend on the device language`() {
        val hash = byteArrayOf(0x00, 0xFF.toByte(), 0x7F, 0x80.toByte(), 0x11)
        val original = Locale.getDefault()
        try {
            for (language in listOf("ar", "tr", "hi")) {
                Locale.setDefault(Locale.forLanguageTag(language))
                assertEquals(language, "NW-00FF-7F80", PuckToken.displayId(hash))
            }
        } finally {
            Locale.setDefault(original)
        }
    }

    @Test
    fun `display id matches the format earlier versions stored`() {
        val hash = PuckToken.hash(token)
        // Same pattern and arguments as the former string resource
        // NW-%1$02X%2$02X-%3$02X%4$02X with the raw hash bytes.
        val legacy = String.format(
            Locale.ROOT,
            "NW-%1\$02X%2\$02X-%3\$02X%4\$02X",
            hash[0],
            hash[1],
            hash[2],
            hash[3],
        )

        assertEquals(legacy, PuckToken.displayId(hash))
        assertNotEquals("", legacy)
    }
}
