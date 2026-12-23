package com.migs.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec

/**
 * Stores a username and salted password verifier in one AES-GCM encrypted,
 * app-private file. The AES key is generated and retained by Android Keystore.
 * The raw password is never written to disk.
 */
class AccountVault(context: Context) {
    private val file = File(context.filesDir, "account.secure")
    private val alias = "migs_account_vault_v1"

    fun hasAccount(): Boolean = file.exists()

    fun create(username: String, password: CharArray) {
        require(username.isNotBlank()) { "Enter a username." }
        require(password.size >= 8) { "Password must contain at least 8 characters." }
        check(!file.exists()) { "An account already exists on this device." }
        val salt = ByteArray(16).also { java.security.SecureRandom().nextBytes(it) }
        val verifier = passwordVerifier(password, salt)
        val payload = JSONObject()
            .put("username", username.trim())
            .put("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            .put("verifier", Base64.encodeToString(verifier, Base64.NO_WRAP))
        encrypt(payload.toString().toByteArray(Charsets.UTF_8))
    }

    fun authenticate(username: String, password: CharArray): Boolean {
        if (!file.exists()) return false
        val data = JSONObject(String(decrypt(), Charsets.UTF_8))
        if (data.getString("username") != username.trim()) return false
        val salt = Base64.decode(data.getString("salt"), Base64.NO_WRAP)
        val expected = Base64.decode(data.getString("verifier"), Base64.NO_WRAP)
        val actual = passwordVerifier(password, salt)
        return java.security.MessageDigest.isEqual(expected, actual)
    }

    private fun passwordVerifier(password: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password, salt, 210_000, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
            password.fill('\u0000')
        }
    }

    private fun getKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    private fun encrypt(plain: ByteArray) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getKey())
        val encrypted = cipher.doFinal(plain)
        val envelope = JSONObject()
            .put("iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .put("data", Base64.encodeToString(encrypted, Base64.NO_WRAP))
        file.writeText(envelope.toString(), Charsets.UTF_8)
    }

    private fun decrypt(): ByteArray {
        val envelope = JSONObject(file.readText(Charsets.UTF_8))
        val iv = Base64.decode(envelope.getString("iv"), Base64.NO_WRAP)
        val data = Base64.decode(envelope.getString("data"), Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getKey(), GCMParameterSpec(128, iv))
        return cipher.doFinal(data)
    }
}
