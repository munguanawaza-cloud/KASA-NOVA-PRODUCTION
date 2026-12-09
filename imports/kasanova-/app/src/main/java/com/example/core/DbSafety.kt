package com.example.core

import android.content.Context
import java.security.SecureRandom

/**
 * Manages unique, cryptographically secure 256-bit database encryption keys per device.
 * Stored securely inside EncryptedSharedPreferences backed by Android Keystore MasterKey.
 */
object DbSafety {
    private const val PREF_KEY_DEVICE_PASSPHRASE = "kasa_device_db_passphrase_hex"
    private const val DEFAULT_FALLBACK_HEX = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"

    fun getOrCreateDeviceEncryptionKey(context: Context): Pair<ByteArray, String> {
        val prefs = runCatching { KasaPreferences.get(context) }.getOrNull()
        val existingHex = prefs?.getString(PREF_KEY_DEVICE_PASSPHRASE, null)
        if (existingHex != null && existingHex.length == 64) {
            val bytes = existingHex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
            return Pair(bytes, existingHex)
        }

        val randomBytes = ByteArray(32)
        SecureRandom().nextBytes(randomBytes)
        val hexString = randomBytes.joinToString("") { "%02x".format(it) }
        prefs?.edit()?.putString(PREF_KEY_DEVICE_PASSPHRASE, hexString)?.commit()
        return Pair(randomBytes, hexString)
    }

    fun getPassphraseBytes(context: Context): ByteArray {
        return getOrCreateDeviceEncryptionKey(context).first
    }

    fun getPassphraseHex(context: Context): String {
        return getOrCreateDeviceEncryptionKey(context).second
    }
}
