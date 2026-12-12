package com.wavepocket.radio

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class TelegramCredentialStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("telegram_credentials", Context.MODE_PRIVATE)

    fun saveApiCredentials(apiId: Int, apiHash: String) {
        require(apiId > 0 && apiHash.isNotBlank())
        saveEncrypted(API_ID_KEY, apiId.toString())
        saveEncrypted(API_HASH_KEY, apiHash.trim())
    }

    fun readApiId(): Int? = readEncrypted(API_ID_KEY)?.toIntOrNull()?.takeIf { it > 0 }

    fun readApiHash(): String? = readEncrypted(API_HASH_KEY)?.takeIf(String::isNotBlank)

    fun readDatabaseEncryptionKey(): ByteArray {
        readEncrypted(DATABASE_KEY)?.let { encoded ->
            runCatching { Base64.decode(encoded, Base64.NO_WRAP) }
                .getOrNull()
                ?.takeIf { it.isNotEmpty() }
                ?.let { return it }
        }
        val key = ByteArray(32).also(SecureRandom()::nextBytes)
        saveEncrypted(DATABASE_KEY, Base64.encodeToString(key, Base64.NO_WRAP))
        return key
    }

    private fun saveEncrypted(name: String, value: String) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(value.toByteArray(StandardCharsets.UTF_8))
        val stored = ByteArray(cipher.iv.size + encrypted.size)
        System.arraycopy(cipher.iv, 0, stored, 0, cipher.iv.size)
        System.arraycopy(encrypted, 0, stored, cipher.iv.size, encrypted.size)
        preferences.edit().putString(name, Base64.encodeToString(stored, Base64.NO_WRAP)).apply()
    }

    private fun readEncrypted(name: String): String? = runCatching {
        val stored = Base64.decode(preferences.getString(name, null), Base64.NO_WRAP)
        if (stored.size <= GCM_IV_LENGTH) return null
        val iv = stored.copyOfRange(0, GCM_IV_LENGTH)
        val ciphertext = stored.copyOfRange(GCM_IV_LENGTH, stored.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
        String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8)
    }.getOrNull()

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "wavepocket_telegram_credential_key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val API_ID_KEY = "api_id"
        const val API_HASH_KEY = "api_hash"
        const val DATABASE_KEY = "database_encryption_key"
        const val GCM_IV_LENGTH = 12
        const val GCM_TAG_LENGTH_BITS = 128
    }
}
