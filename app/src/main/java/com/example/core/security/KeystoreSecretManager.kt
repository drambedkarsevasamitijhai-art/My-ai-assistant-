package com.example.core.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.BuildConfig
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class KeystoreSecretManager(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun getOrCreateAesKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return existing.secretKey

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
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

    fun saveSecret(slotKey: String, plaintext: String) {
        if (plaintext.isBlank()) {
            prefs.edit().remove(slotKey).remove("${slotKey}_iv").apply()
            return
        }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateAesKey())
        val encrypted = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val iv = cipher.iv
        prefs.edit()
            .putString(slotKey, Base64.encodeToString(encrypted, Base64.NO_WRAP))
            .putString("${slotKey}_iv", Base64.encodeToString(iv, Base64.NO_WRAP))
            .apply()
    }

    fun readSecret(slotKey: String): String? {
        val cipherTextB64 = prefs.getString(slotKey, null) ?: return null
        val ivB64 = prefs.getString("${slotKey}_iv", null) ?: return null
        return runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            val iv = Base64.decode(ivB64, Base64.NO_WRAP)
            val encrypted = Base64.decode(cipherTextB64, Base64.NO_WRAP)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateAesKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(encrypted), Charsets.UTF_8)
        }.getOrNull()
    }

    fun clearSecret(slotKey: String) {
        prefs.edit().remove(slotKey).remove("${slotKey}_iv").apply()
    }

    fun hasSecret(slotKey: String): Boolean = !readSecret(slotKey).isNullOrBlank()

    fun resolveGeminiApiKey(): String? {
        val keystoreKey = readSecret(SLOT_GEMINI_API_KEY)
        if (!keystoreKey.isNullOrBlank()) return keystoreKey
        val buildKey = runCatching { BuildConfig.GEMINI_API_KEY }.getOrNull()
        return buildKey?.takeIf {
            it.isNotBlank() && it != "MY_GEMINI_API_KEY" && it != "null"
        }
    }

    fun resolveOpenAiCompatibleKey(): String? = readSecret(SLOT_CUSTOM_API_KEY)

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "ai_infinity_keystore_aes_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val PREFS_NAME = "ai_infinity_encrypted_vault"

        const val SLOT_GEMINI_API_KEY = "slot_gemini_api_key"
        const val SLOT_CUSTOM_API_KEY = "slot_custom_api_key"
    }
}
