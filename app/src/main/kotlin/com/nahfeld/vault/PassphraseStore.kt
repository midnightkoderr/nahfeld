package com.nahfeld.vault

import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.core.content.edit
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Keeps the backup passphrase, encrypted with a key that never leaves the Android Keystore. */
internal class PassphraseStore(private val preferences: SharedPreferences) {
    val isSet: Boolean get() = preferences.contains(PREFERENCE)

    /**
     * Null if none is set.
     *
     * @throws GeneralSecurityException if one is set, but the Keystore has lost its key
     */
    fun load(): String? {
        val stored = preferences.getString(PREFERENCE, null) ?: return null
        val bytes = stored.fromBase64()
        val key = keyStore().getKey(ALIAS, null) as? SecretKey ?: throw GeneralSecurityException("Key is gone")
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, bytes, 0, IV_SIZE))
        return cipher.doFinal(bytes, IV_SIZE, bytes.size - IV_SIZE).toString(Charsets.UTF_8)
    }

    /** Null removes it. */
    fun save(passphrase: String?) {
        if (passphrase == null) {
            preferences.edit { remove(PREFERENCE) }
            return
        }
        val key = keyStore().getKey(ALIAS, null) as? SecretKey ?: newKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val bytes = cipher.iv + cipher.doFinal(passphrase.toByteArray())
        preferences.edit { putString(PREFERENCE, bytes.toBase64()) }
    }

    private fun keyStore() = KeyStore.getInstance(PROVIDER).apply { load(null) }

    private fun newKey(): SecretKey = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER).apply {
        init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
    }.generateKey()

    private companion object {
        const val PREFERENCE = "passphrase"
        const val ALIAS = "backup_passphrase"
        const val PROVIDER = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_SIZE = 12
    }
}
