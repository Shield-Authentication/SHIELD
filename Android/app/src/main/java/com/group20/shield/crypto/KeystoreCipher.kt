package com.group20.shield.crypto

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Secret-at-rest protection. Non-exportable AES-GCM keys live in the Android
 * Keystore; callers only ever see ciphertext.
 *
 * Boundary: this protects stored secrets against another app or casual
 * extraction on a non-rooted device. It does not protect against root or a
 * modified client, and it does not encrypt the database file itself.
 */
object KeystoreCipher {

    private const val STORE = "AndroidKeyStore"
    private const val ALIAS = "shield_secret_v1"
    private const val IV_LEN = 12
    private const val TAG_BITS = 128

    private fun keyStore(): KeyStore = KeyStore.getInstance(STORE).apply { load(null) }

    private fun masterKey(): SecretKey {
        val existing = keyStore().getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return existing.secretKey

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, STORE)
        val spec = KeyGenParameterSpec.Builder(
            ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    fun encrypt(plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, masterKey())
        val iv = cipher.iv
        check(iv.size == IV_LEN) { "unexpected IV length" }
        return iv + cipher.doFinal(plain)
    }

    fun decrypt(blob: ByteArray): ByteArray {
        require(blob.size > IV_LEN) { "malformed blob" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.DECRYPT_MODE,
            masterKey(),
            GCMParameterSpec(TAG_BITS, blob, 0, IV_LEN)
        )
        return cipher.doFinal(blob, IV_LEN, blob.size - IV_LEN)
    }

    fun isSupported(): Boolean = try {
        masterKey(); true
    } catch (t: Throwable) {
        false
    }

    @Suppress("unused")
    private fun requiresAuthSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
}
