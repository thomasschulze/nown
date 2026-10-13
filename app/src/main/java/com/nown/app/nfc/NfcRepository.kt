package com.nown.app.nfc

import android.content.Context
import android.content.Intent
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import android.util.Base64
import com.nown.app.R
import com.nown.app.data.PreferenceKeys
import com.nown.app.data.PreferencesDataSource
import com.nown.app.domain.model.TagWriteResult
import java.security.MessageDigest
import java.security.SecureRandom

class NfcRepository(
    context: Context,
    private val dataSource: PreferencesDataSource,
) {
    private val appContext = context.applicationContext

    fun enroll(tag: Tag): TagWriteResult {
        val token = ByteArray(32).also { SecureRandom().nextBytes(it) }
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
                        return TagWriteResult(false, appContext.getString(R.string.msg_nfc_write_protected))
                    }
                    if (ndef.maxSize < message.toByteArray().size) {
                        return TagWriteResult(false, appContext.getString(R.string.msg_nfc_insufficient_storage))
                    }
                    ndef.writeNdefMessage(message)
                } finally {
                    runCatching { ndef.close() }
                }
            } else {
                val formatable = NdefFormatable.get(tag)
                    ?: return TagWriteResult(false, appContext.getString(R.string.msg_nfc_not_supported))
                try {
                    formatable.connect()
                    formatable.format(message)
                } finally {
                    runCatching { formatable.close() }
                }
            }

            val digest = sha256(token)
            val displayId = appContext.getString(R.string.nfc_tag_display_id_fmt, digest[0], digest[1], digest[2], digest[3])
            dataSource.edit {
                putString(PreferenceKeys.NFC_TOKEN_HASH, Base64.encodeToString(digest, Base64.NO_WRAP))
                putString(PreferenceKeys.NFC_TAG_DISPLAY_ID, displayId)
            }
            TagWriteResult(true, appContext.getString(R.string.msg_puck_connected_success, displayId))
        } catch (t: Throwable) {
            TagWriteResult(
                false,
                appContext.getString(R.string.msg_puck_write_failed, t.message ?: t.javaClass.simpleName),
            )
        }
    }

    fun hasPairedPuck(): Boolean = !tokenHash().isNullOrBlank()

    fun displayId(): String? = dataSource.string(PreferenceKeys.NFC_TAG_DISPLAY_ID)

    @Suppress("DEPRECATION")
    fun intentContainsValidToken(intent: Intent): Boolean {
        val expectedHash = tokenHash() ?: return false
        val token = extractToken(intent) ?: return false
        val actualHash = Base64.encodeToString(sha256(token), Base64.NO_WRAP)

        return runCatching {
            MessageDigest.isEqual(
                Base64.decode(expectedHash, Base64.NO_WRAP),
                Base64.decode(actualHash, Base64.NO_WRAP),
            )
        }.getOrDefault(false)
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

    private fun sha256(bytes: ByteArray): ByteArray =
        MessageDigest.getInstance("SHA-256").digest(bytes)

    companion object {
        const val MIME_TYPE = "application/vnd.nown.unlock"
    }
}
