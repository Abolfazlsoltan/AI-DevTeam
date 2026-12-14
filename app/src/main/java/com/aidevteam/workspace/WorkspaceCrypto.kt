package com.aidevteam.workspace

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.IOException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * AES-256/GCM encryption for the local workspace snapshot.
 * The key is generated in Android Keystore and is never exported.
 *
 * File format: 12-byte random IV followed by authenticated ciphertext/tag.
 */
internal class WorkspaceCrypto {
    fun encrypt(plainText: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(plainText)
        return cipher.iv + encrypted
    }

    fun decrypt(envelope: ByteArray): ByteArray {
        if (envelope.size <= IV_LENGTH + TAG_LENGTH_BYTES) {
            throw IOException("فایل رمزگذاری‌شده فضای کاری ناقص است.")
        }
        val iv = envelope.copyOfRange(0, IV_LENGTH)
        val encrypted = envelope.copyOfRange(IV_LENGTH, envelope.size)
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                getOrCreateKey(),
                GCMParameterSpec(TAG_LENGTH_BITS, iv)
            )
            cipher.doFinal(encrypted)
        } catch (error: Exception) {
            throw IOException(
                "رمزگشایی فضای کاری ناموفق بود. کلید یا فایل ممکن است تغییر کرده باشد؛ داده اصلی حفظ شد.",
                error
            )
        }
    }

    private fun getOrCreateKey(): SecretKey {
        val store = KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEY_STORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setKeySize(256)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    private companion object {
        const val ANDROID_KEY_STORE = "AndroidKeyStore"
        const val KEY_ALIAS = "ai-devteam-workspace-aes-gcm"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_LENGTH = 12
        const val TAG_LENGTH_BITS = 128
        const val TAG_LENGTH_BYTES = TAG_LENGTH_BITS / 8
    }
}
