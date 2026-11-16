package com.nown.app.nfc

import android.content.Intent
import android.nfc.NdefRecord
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Build

/** The tag an NFC dispatch or reader-mode intent carries, or null. */
fun Intent.nfcTag(): Tag? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
    getParcelableExtra(NfcAdapter.EXTRA_TAG, Tag::class.java)
} else {
    @Suppress("DEPRECATION")
    getParcelableExtra(NfcAdapter.EXTRA_TAG)
}

/** Whether this record holds a Nown puck token. Android lowercases MIME types, older writers may not. */
internal fun NdefRecord.isNownToken(): Boolean = tnf == NdefRecord.TNF_MIME_MEDIA &&
    type.toString(Charsets.US_ASCII).equals(NfcRepository.MIME_TYPE, ignoreCase = true)
