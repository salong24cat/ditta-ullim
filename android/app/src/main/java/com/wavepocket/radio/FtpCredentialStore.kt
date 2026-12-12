package com.wavepocket.radio

import android.content.Context
import android.util.Base64
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties

class FtpCredentialStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("ftp_credentials", Context.MODE_PRIVATE)

    fun save(serverId: String, password: String) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val ciphertext = cipher.doFinal(password.toByteArray(StandardCharsets.UTF_8))
        val stored = ByteArray(cipher.iv.size + ciphertext.size)
        System.arraycopy(cipher.iv, 0, stored, 0, cipher.iv.size)
        System.arraycopy(ciphertext, 0, stored, cipher.iv.size, ciphertext.size)
        preferences.edit().putString(serverId, Base64.encodeToString(stored, Base64.NO_WRAP)).apply()
    }

    fun read(serverId: String): String? = runCatching {
        val stored = Base64.decode(preferences.getString(serverId, null), Base64.NO_WRAP)
        if (stored.size <= GCM_IV_LENGTH) return null
        val iv = stored.copyOfRange(0, GCM_IV_LENGTH)
        val ciphertext = stored.copyOfRange(GCM_IV_LENGTH, stored.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
        String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8)
    }.getOrNull()

    fun delete(serverId: String) {
        preferences.edit().remove(serverId).apply()
    }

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
        const val KEY_ALIAS = "wavepocket_ftp_credential_key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_IV_LENGTH = 12
        const val GCM_TAG_LENGTH_BITS = 128
    }
}
