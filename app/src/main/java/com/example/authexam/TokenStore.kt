package com.example.authexam

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class TokenStore(context: Context) {
    private val prefs = context.getSharedPreferences("secure_auth", Context.MODE_PRIVATE)
    private val alias = "auth_token_key"

    private fun secretKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(alias, null) as? SecretKey)?.let { return it }
        val kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        kg.init(
            KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        )
        return kg.generateKey()
    }

    fun saveSession(email: String, provider: String, token: String) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val encrypted = cipher.doFinal(token.toByteArray(Charsets.UTF_8))
        val payload = Base64.encodeToString(cipher.iv + encrypted, Base64.NO_WRAP)
        prefs.edit()
            .putString("token_enc", payload)
            .putString("email", email)
            .putString("provider", provider)
            .apply()
    }

    fun getToken(): String? {
        val raw = prefs.getString("token_enc", null) ?: return null
        return runCatching {
            val bytes = Base64.decode(raw, Base64.NO_WRAP)
            val iv = bytes.copyOfRange(0, 12)
            val data = bytes.copyOfRange(12, bytes.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(data), Charsets.UTF_8)
        }.getOrNull()
    }

    fun clearSession() {
        prefs.edit()
            .remove("token_enc")
            .remove("email")
            .remove("provider")
            .apply()
    }

    fun getEmail(): String = prefs.getString("email", "") ?: ""
    fun getProvider(): String = prefs.getString("provider", "") ?: ""

    var biometricEnabled: Boolean
        get() = prefs.getBoolean("bio", true)
        set(value) = prefs.edit().putBoolean("bio", value).apply()

    fun register(email: String, password: String): Boolean {
        val key = "user_$email"
        if (prefs.contains(key)) return false
        prefs.edit().putString(key, sha256(password)).apply()
        return true
    }

    fun verify(email: String, password: String): Boolean {
        val saved = prefs.getString("user_$email", null) ?: return false
        return saved == sha256(password)
    }

    private fun sha256(s: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(s.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
}
