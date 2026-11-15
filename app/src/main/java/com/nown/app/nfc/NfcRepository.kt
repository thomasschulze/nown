package com.nown.app.nfc

import android.content.Context
import android.content.Intent
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import com.nown.app.data.PreferenceKeys
import com.nown.app.data.PreferencesDataSource

/**
 * Reads and writes the puck's NFC tag and stores the pairing. Token rules
 * (hashing, verification, display ID) live in [PuckToken]; the UI turns an
 * [EnrollResult] into text.
 */
class NfcRepository(context: Context, private val dataSource: PreferencesDataSource) {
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
            dataSource.edit {
                putString(PreferenceKeys.NFC_TOKEN_HASH, PuckToken.encodeHash(hash))
                putString(PreferenceKeys.NFC_TAG_DISPLAY_ID, displayId)
            }
            EnrollResult.Success(displayId)
        } catch (e: Exception) {
            // Tag I/O fails in many ways (lost tag, format, security, OEM stacks);
            // all are Exceptions. Errors such as OutOfMemoryError are not swallowed.
            EnrollResult.Failed(e.message ?: e.javaClass.simpleName)
        }
    }

    fun hasPairedPuck(): Boolean = !tokenHash().isNullOrBlank()

    fun displayId(): String? = dataSource.string(PreferenceKeys.NFC_TAG_DISPLAY_ID)

    fun intentContainsValidToken(intent: Intent): Boolean {
        // Without a paired puck nothing can match; skip reading the tag.
        val storedHash = tokenHash() ?: return false
        return PuckToken.matches(storedHash, extractToken(intent))
    }

    private fun tokenHash(): String? = dataSource.string(PreferenceKeys.NFC_TOKEN_HASH)

    private fun extractToken(intent: Intent): ByteArray? {
        @Suppress("DEPRECATION")
        val rawMessages = intent.getParcelableArrayExtra(NfcAdapter.EXTRA_NDEF_MESSAGES)
        val messages = rawMessages?.filterIsInstance<NdefMessage>() ?: emptyList()
        messages
            .asSequence()
            .flatMap { it.records.asSequence() }
            .firstOrNull { record ->
                record.tnf == NdefRecord.TNF_MIME_MEDIA &&
                    record.type.toString(Charsets.US_ASCII).equals(MIME_TYPE, ignoreCase = true)
            }
            ?.payload
            ?.let { return it }

        @Suppress("DEPRECATION")
        val tag = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(NfcAdapter.EXTRA_TAG, Tag::class.java)
        } else {
            intent.getParcelableExtra(NfcAdapter.EXTRA_TAG)
        } ?: return null

        return runCatching {
            val ndef = Ndef.get(tag) ?: return null
            ndef.connect()
            val msg = ndef.ndefMessage
            runCatching { ndef.close() }
            msg?.records?.firstOrNull { record ->
                record.tnf == NdefRecord.TNF_MIME_MEDIA &&
                    record.type.toString(Charsets.US_ASCII).equals(MIME_TYPE, ignoreCase = true)
            }?.payload
        }.getOrNull()
    }

    companion object {
        const val MIME_TYPE = "application/vnd.nown.unlock"
    }
}
