package com.nown.app.nfc

import android.content.Intent
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.NfcAdapter
import android.os.Parcelable
import com.nown.app.data.PreferenceKeys
import com.nown.app.data.PreferencesDataSource
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Recognizing the paired puck in an NFC dispatch intent, with real NDEF messages. */
@RunWith(RobolectricTestRunner::class)
class NfcRepositoryTest {
    private val context = RuntimeEnvironment.getApplication()
    private val dataSource = PreferencesDataSource(context)
    private val repository = NfcRepository(context, dataSource)
    private val token = PuckToken.generate()

    @Test
    fun `the paired token is recognized`() {
        pair(token)

        assertTrue(repository.intentContainsValidToken(dispatch(tokenRecord(token))))
    }

    @Test
    fun `records before the token, like the app record, are skipped`() {
        pair(token)
        val intent = dispatch(
            NdefRecord.createApplicationRecord(context.packageName),
            NdefRecord.createMime("text/plain", "hello".toByteArray()),
            tokenRecord(token),
        )

        assertTrue(repository.intentContainsValidToken(intent))
    }

    @Test
    fun `the MIME type is matched case-insensitively`() {
        pair(token)
        // createMime() lowercases the type; build the record directly to keep it upper case.
        val upperCase = NdefRecord(
            NdefRecord.TNF_MIME_MEDIA,
            NfcRepository.MIME_TYPE.uppercase().toByteArray(Charsets.US_ASCII),
            ByteArray(0),
            token,
        )

        assertTrue(repository.intentContainsValidToken(dispatch(upperCase)))
    }

    @Test
    fun `a token from another puck is rejected`() {
        pair(token)

        assertFalse(repository.intentContainsValidToken(dispatch(tokenRecord(PuckToken.generate()))))
    }

    @Test
    fun `a payload under another MIME type is ignored`() {
        pair(token)

        assertFalse(repository.intentContainsValidToken(dispatch(NdefRecord.createMime("text/plain", token))))
    }

    @Test
    fun `nothing matches without a paired puck`() {
        assertFalse(repository.hasPairedPuck())
        assertFalse(repository.intentContainsValidToken(dispatch(tokenRecord(token))))
    }

    @Test
    fun `an intent with neither messages nor a tag is rejected`() {
        pair(token)

        assertFalse(repository.intentContainsValidToken(Intent(NfcAdapter.ACTION_NDEF_DISCOVERED)))
    }

    @Test
    fun `no tag is read from an intent without one`() {
        assertTrue(Intent(NfcAdapter.ACTION_NDEF_DISCOVERED).nfcTag() == null)
    }

    private fun pair(token: ByteArray) {
        dataSource.edit { putString(PreferenceKeys.NFC_TOKEN_HASH, PuckToken.encodeHash(PuckToken.hash(token))) }
    }

    private fun tokenRecord(token: ByteArray) = NdefRecord.createMime(NfcRepository.MIME_TYPE, token)

    private fun dispatch(vararg records: NdefRecord): Intent = Intent(NfcAdapter.ACTION_NDEF_DISCOVERED)
        .putExtra(NfcAdapter.EXTRA_NDEF_MESSAGES, arrayOf<Parcelable>(NdefMessage(records)))
}
