package com.nahfeld.vault

import java.security.SecureRandom
import java.util.Base64
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import org.json.JSONObject

/** The passphrase is wrong, or the encrypted data was changed. */
class WrongPassphraseException : Exception()

/** PBKDF2-HMAC-SHA256 and AES-256-GCM, with everything but the passphrase next to the data. */
internal object BackupCrypto {
    private const val ITERATIONS = 600_000

    /** A damaged file must not keep the phone busy for hours. */
    private const val MAX_ITERATIONS = 10_000_000
    private const val TAG_BITS = 128

    fun encrypt(plain: ByteArray, passphrase: String, into: JSONObject) {
        val salt = random(16)
        val iv = random(12)
        val data = cipher(Cipher.ENCRYPT_MODE, passphrase, salt, ITERATIONS, iv).doFinal(plain)
        into.put("kdf", "PBKDF2-HMAC-SHA256").put("iterations", ITERATIONS).put("salt", salt.toBase64())
            .put("cipher", "AES-256-GCM").put("iv", iv.toBase64()).put("data", data.toBase64())
    }

    /** @throws IllegalArgumentException if a field is out of range */
    fun decrypt(from: JSONObject, passphrase: String): ByteArray {
        val iterations = from.getInt("iterations")
        require(iterations in 1..MAX_ITERATIONS) { "Bad iteration count" }
        val salt = from.getString("salt").fromBase64()
        val iv = from.getString("iv").fromBase64()
        val data = from.getString("data").fromBase64()
        require(salt.isNotEmpty() && iv.size == 12 && data.size >= TAG_BITS / 8) { "Damaged encryption" }
        try {
            return cipher(Cipher.DECRYPT_MODE, passphrase, salt, iterations, iv).doFinal(data)
        } catch (_: AEADBadTagException) {
            throw WrongPassphraseException()
        }
    }

    private fun cipher(mode: Int, passphrase: String, salt: ByteArray, iterations: Int, iv: ByteArray): Cipher {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, iterations, 256)
        val key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, iv))
        }
    }

    private fun random(size: Int) = ByteArray(size).also(SecureRandom()::nextBytes)
}

internal fun ByteArray.toBase64(): String = Base64.getEncoder().encodeToString(this)

/** @throws IllegalArgumentException if this is not Base64 */
internal fun String.fromBase64(): ByteArray = Base64.getDecoder().decode(this)
