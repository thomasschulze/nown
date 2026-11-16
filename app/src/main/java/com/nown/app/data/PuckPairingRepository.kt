package com.nown.app.data

/**
 * The paired puck: the hash of its token and its display ID. The token itself is
 * never stored. The keys are the ones earlier versions wrote, so an existing
 * pairing survives updates.
 */
class PuckPairingRepository(private val dataSource: PreferencesDataSource) {
    fun save(tokenHash: String, displayId: String) {
        dataSource.edit {
            putString(PreferenceKeys.NFC_TOKEN_HASH, tokenHash)
            putString(PreferenceKeys.NFC_TAG_DISPLAY_ID, displayId)
        }
    }

    /** The stored token hash, or null when no puck is paired. */
    fun tokenHash(): String? = dataSource.string(PreferenceKeys.NFC_TOKEN_HASH)?.takeIf { it.isNotBlank() }

    fun hasPairedPuck(): Boolean = tokenHash() != null

    fun displayId(): String? = dataSource.string(PreferenceKeys.NFC_TAG_DISPLAY_ID)
}
