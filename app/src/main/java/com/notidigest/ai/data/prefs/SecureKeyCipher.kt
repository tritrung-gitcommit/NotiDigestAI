package com.notidigest.ai.data.prefs

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

object SecureKeyCipher {

    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "notidigest_api_key_aes"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val PREFIX_V1 = "v1:"
    private const val PREFIX_V2 = "v2:"
    private const val GCM_TAG_BITS = 128
    private const val FALLBACK_IV_BYTES = 12
    private const val FALLBACK_KEY_SEED = "com.notidigest.ai::local-aes-fallback-v2"

    private val keyLock = Any()

    fun encrypt(plainText: String): String {
        if (plainText.isEmpty()) return ""
        return synchronized(keyLock) {
            // Ưu tiên AndroidKeyStore AES-256-GCM (v1)
            val firstTry = runCatching { encryptWithKeyStore(plainText) }.getOrNull()
            if (!firstTry.isNullOrEmpty()) return@synchronized firstTry

            // Nếu alias KeyStore bị vô hiệu hóa (thường gặp sau khi đổi khóa màn hình/cập nhật ROM HyperOS) → tạo lại alias và thử lại
            runCatching { deleteKeyStoreAlias() }
            val secondTry = runCatching { encryptWithKeyStore(plainText) }.getOrNull()
            if (!secondTry.isNullOrEmpty()) return@synchronized secondTry

            // Fallback AES-256-GCM cục bộ (v2) để tuyệt đối KHÔNG BAO GIỜ âm thầm làm mất API Key của user
            runCatching { encryptWithLocalFallback(plainText) }.getOrDefault("")
        }
    }

    fun decrypt(cipherText: String): String {
        if (cipherText.isBlank()) return ""
        return synchronized(keyLock) {
            when {
                cipherText.startsWith(PREFIX_V1) -> {
                    runCatching { decryptWithKeyStore(cipherText) }.getOrDefault("")
                }
                cipherText.startsWith(PREFIX_V2) -> {
                    runCatching { decryptWithLocalFallback(cipherText) }.getOrDefault("")
                }
                else -> ""
            }
        }
    }

    private fun encryptWithKeyStore(plainText: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val dataB64 = Base64.encodeToString(encrypted, Base64.NO_WRAP)
        return "$PREFIX_V1$ivB64:$dataB64"
    }

    private fun decryptWithKeyStore(cipherText: String): String {
        val parts = cipherText.removePrefix(PREFIX_V1).split(':')
        if (parts.size != 2) return ""
        val iv = Base64.decode(parts[0], Base64.NO_WRAP)
        val data = Base64.decode(parts[1], Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        return String(cipher.doFinal(data), Charsets.UTF_8)
    }

    private fun encryptWithLocalFallback(plainText: String): String {
        val iv = ByteArray(FALLBACK_IV_BYTES).apply { SecureRandom().nextBytes(this) }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, localFallbackKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val dataB64 = Base64.encodeToString(encrypted, Base64.NO_WRAP)
        return "$PREFIX_V2$ivB64:$dataB64"
    }

    private fun decryptWithLocalFallback(cipherText: String): String {
        val parts = cipherText.removePrefix(PREFIX_V2).split(':')
        if (parts.size != 2) return ""
        val iv = Base64.decode(parts[0], Base64.NO_WRAP)
        val data = Base64.decode(parts[1], Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, localFallbackKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        return String(cipher.doFinal(data), Charsets.UTF_8)
    }

    private fun localFallbackKey(): SecretKey {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(FALLBACK_KEY_SEED.toByteArray(Charsets.UTF_8))
        return SecretKeySpec(digest, "AES")
    }

    private fun deleteKeyStoreAlias() {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        if (keyStore.containsAlias(KEY_ALIAS)) {
            keyStore.deleteEntry(KEY_ALIAS)
        }
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }
}
