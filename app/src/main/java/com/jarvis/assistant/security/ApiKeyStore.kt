package com.jarvis.assistant.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class ApiKeyStore(context: Context) {

    private val preferences = context.applicationContext.getSharedPreferences(
        "jarvis_secure_settings",
        Context.MODE_PRIVATE
    )

    private val keyAlias = "jarvis_gemini_api_key"
    private val ivKey = "gemini_api_key_iv"
    private val encryptedKey = "gemini_api_key_encrypted"

    private fun getSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply {
            load(null)
        }

        val existingKey = keyStore.getKey(keyAlias, null) as? SecretKey
        if (existingKey != null) return existingKey

        val generator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            "AndroidKeyStore"
        )

        generator.init(
            KeyGenParameterSpec.Builder(
                keyAlias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )

        return generator.generateKey()
    }

    fun saveApiKey(apiKey: String) {
        val normalizedKey = apiKey.trim()
        require(normalizedKey.isNotEmpty()) { "API klíč nesmí být prázdný." }

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getSecretKey())

        val encrypted = cipher.doFinal(normalizedKey.toByteArray(Charsets.UTF_8))

        preferences.edit()
            .putString(ivKey, Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .putString(encryptedKey, Base64.encodeToString(encrypted, Base64.NO_WRAP))
            .apply()
    }

    fun getApiKey(): String? {
        val encodedIv = preferences.getString(ivKey, null) ?: return null
        val encodedEncryptedKey = preferences.getString(encryptedKey, null) ?: return null

        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            val iv = Base64.decode(encodedIv, Base64.NO_WRAP)
            val encrypted = Base64.decode(encodedEncryptedKey, Base64.NO_WRAP)

            cipher.init(
                Cipher.DECRYPT_MODE,
                getSecretKey(),
                GCMParameterSpec(128, iv)
            )

            String(cipher.doFinal(encrypted), Charsets.UTF_8)
        } catch (_: Exception) {
            clearApiKey()
            null
        }
    }

    fun hasApiKey(): Boolean = getApiKey() != null

    fun clearApiKey() {
        preferences.edit()
            .remove(ivKey)
            .remove(encryptedKey)
            .apply()

        try {
            KeyStore.getInstance("AndroidKeyStore").apply {
                load(null)
                deleteEntry(keyAlias)
            }
        } catch (_: Exception) {
            // The encrypted value has already been removed.
        }
    }
}
