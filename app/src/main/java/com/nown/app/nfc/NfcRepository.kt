package com.nown.app.nfc

import android.content.Context
import android.content.Intent
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import com.nown.app.data.PuckPairingRepository

/**
 * Reads and writes the puck's NFC tag. The pairing it creates is stored by
 * [PuckPairingRepository]; token rules (hashing, verification, display ID) live
 * in [PuckToken]; the UI turns an [EnrollResult] into text.
 */
class NfcRepository(context: Context, private val pairing: PuckPairingRepository) {
    private val appContext = context.applicationContext

    fun enroll(tag: Tag): EnrollResult {
        val token = PuckToken.generate()
        val message = NdefMessage(
            arrayOf(
                NdefRecord.createMime(MIME_TYPE, token),
                NdefRecord.createApplicationRecord(appContext.packageName),
            ),
        )

        return try {
            val ndef = Ndef.get(tag)
            if (ndef != null) {
                try {
                    ndef.connect()
                    if (!ndef.isWritable) {
                        return EnrollResult.WriteProtected
                    }
                    if (ndef.maxSize < message.toByteArray().size) {
                        return EnrollResult.InsufficientStorage
                    }
                    ndef.writeNdefMessage(message)
                } finally {
                    runCatching { ndef.close() }
                }
            } else {
                val formatable = NdefFormatable.get(tag)
                    ?: return EnrollResult.NotSupported
                try {
                    formatable.connect()
                    formatable.format(message)
                } finally {
                    runCatching { formatable.close() }
                }
            }

            val hash = PuckToken.hash(token)
            val displayId = PuckToken.displayId(hash)
            pairing.save(tokenHash = PuckToken.encodeHash(hash), displayId = displayId)
            EnrollResult.Success(displayId)
        } catch (e: Exception) {
            // Tag I/O fails in many ways (lost tag, format, security, OEM stacks);
            // all are Exceptions. Errors such as OutOfMemoryError are not swallowed.
            EnrollResult.Failed(e.message ?: e.javaClass.simpleName)
        }
    }

    fun intentContainsValidToken(intent: Intent): Boolean {
        // Without a paired puck nothing can match; skip reading the tag.
        val storedHash = pairing.tokenHash() ?: return false
        return PuckToken.matches(storedHash, extractToken(intent))
    }

    private fun extractToken(intent: Intent): ByteArray? {
        @Suppress("DEPRECATION")
        val rawMessages = intent.getParcelableArrayExtra(NfcAdapter.EXTRA_NDEF_MESSAGES)
        val messages = rawMessages?.filterIsInstance<NdefMessage>() ?: emptyList()
        messages
            .asSequence()
            .flatMap { it.records.asSequence() }
            .firstOrNull { it.isNownToken() }
            ?.payload
            ?.let { return it }

        // Without parsed messages in the intent, read the tag itself.
        val tag = intent.nfcTag() ?: return null
        val ndef = runCatching { Ndef.get(tag) }.getOrNull() ?: return null
        return try {
            ndef.connect()
            ndef.ndefMessage?.records?.firstOrNull { it.isNownToken() }?.payload
        } catch (e: Exception) {
            // Lost tag, I/O or format errors: treat as an unreadable puck.
            null
        } finally {
            runCatching { ndef.close() }
        }
    }

    companion object {
        const val MIME_TYPE = "application/vnd.nown.unlock"
    }
}
