package com.nown.app.nfc

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.Locale

/**
 * Pure rules for the secret written to a puck: generating it, storing only its
 * hash, verifying a read token and deriving the puck's display ID.
 *
 * The stored hash is SHA-256 in standard Base64 without line breaks, the same
 * encoding earlier versions wrote, so existing pairings stay valid.
 */
object PuckToken {
    const val SIZE_BYTES = 32

    fun generate(random: SecureRandom = SecureRandom()): ByteArray = ByteArray(SIZE_BYTES).also(random::nextBytes)

    fun hash(token: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(token)

    fun encodeHash(hash: ByteArray): String = Base64.getEncoder().encodeToString(hash)

    /** Whether [token] read from a tag belongs to the puck whose hash was stored. */
    fun matches(storedHash: String?, token: ByteArray?): Boolean {
        if (storedHash.isNullOrBlank() || token == null) return false
        val expected = runCatching { Base64.getDecoder().decode(storedHash) }.getOrNull() ?: return false
        // Constant-time comparison, so timing does not reveal how much matched.
        return MessageDigest.isEqual(expected, hash(token))
    }

    /**
     * Short, stable label for a paired puck, e.g. "NW-3FA2-09C1". It is stored
     * and compared, so it is formatted independently of the device language.
     */
    fun displayId(hash: ByteArray): String = "NW-%02X%02X-%02X%02X".format(
        Locale.ROOT,
        hash[0].toInt() and 0xFF,
        hash[1].toInt() and 0xFF,
        hash[2].toInt() and 0xFF,
        hash[3].toInt() and 0xFF,
    )
}
