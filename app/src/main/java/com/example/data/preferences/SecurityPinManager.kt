package com.example.data.preferences

import android.content.Context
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

/**
 * Gestionnaire sécurisé du code PIN obligatoire à 4 caractères.
 * - Le PIN est salé (sel aléatoire de 16 octets) puis hashé en SHA-256 : il n'est JAMAIS stocké en clair.
 * - Le sel et le hash sont chiffrés via une clé AES-256-GCM stockée dans AndroidKeyStore.
 */
class SecurityPinManager(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    companion object {
        private const val PREFS_NAME = "juwayote_pin_vault"
        private const val KEYSTORE_ALIAS = "juwayote_pin_aes_key"
        private const val KEY_PIN_PAYLOAD = "pin_encrypted_payload"
        private const val KEY_PIN_IV = "pin_encrypted_iv"
        private const val KEY_LAST_ACTIVITY = "last_activity_ms"
        private const val KEY_PIN_LOCKOUT_UNTIL = "pin_lockout_until_ms"
        private const val KEY_FAILED_ATTEMPTS = "pin_failed_attempts"
    }

    fun isPinConfigured(): Boolean =
        !prefs.getString(KEY_PIN_PAYLOAD, null).isNullOrEmpty()

    /**
     * Enregistre un nouveau code PIN de 4 caractères après salage + hash SHA-256 + chiffrement Keystore.
     */
    fun savePin(pin: String): Boolean {
        if (pin.length != 4) return false
        val salt = ByteArray(16).apply { SecureRandom().nextBytes(this) }
        val hash = hashPin(pin, salt)
        val combined = "${Base64.encodeToString(salt, Base64.NO_WRAP)}:$hash"

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val encrypted = cipher.doFinal(combined.toByteArray(Charsets.UTF_8))

        prefs.edit()
            .putString(KEY_PIN_PAYLOAD, Base64.encodeToString(encrypted, Base64.NO_WRAP))
            .putString(KEY_PIN_IV, Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .putInt(KEY_FAILED_ATTEMPTS, 0)
            .putLong(KEY_PIN_LOCKOUT_UNTIL, 0L)
            .apply()
        recordActivityTimestamp()
        return true
    }

    /**
     * Vérifie le PIN saisi contre le hash salé déchiffré.
     */
    fun verifyPin(inputPin: String): Boolean {
        if (inputPin.length != 4) return false
        val payloadB64 = prefs.getString(KEY_PIN_PAYLOAD, null) ?: return false
        val ivB64 = prefs.getString(KEY_PIN_IV, null) ?: return false

        return runCatching {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            val iv = Base64.decode(ivB64, Base64.NO_WRAP)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(128, iv))
            val decrypted = String(cipher.doFinal(Base64.decode(payloadB64, Base64.NO_WRAP)), Charsets.UTF_8)
            val parts = decrypted.split(":")
            if (parts.size != 2) return false
            val salt = Base64.decode(parts[0], Base64.NO_WRAP)
            val expectedHash = parts[1]
            val actualHash = hashPin(inputPin, salt)
            val matches = MessageDigest.isEqual(actualHash.toByteArray(), expectedHash.toByteArray())
            if (matches) {
                prefs.edit().putInt(KEY_FAILED_ATTEMPTS, 0).putLong(KEY_PIN_LOCKOUT_UNTIL, 0L).apply()
                recordActivityTimestamp()
            } else {
                val fails = prefs.getInt(KEY_FAILED_ATTEMPTS, 0) + 1
                prefs.edit().putInt(KEY_FAILED_ATTEMPTS, fails).apply()
            }
            matches
        }.getOrDefault(false)
    }

    /**
     * Modifie le code PIN uniquement si l'ancien PIN fourni est exact.
     */
    fun changePin(oldPin: String, newPin: String): Boolean {
        if (!verifyPin(oldPin)) return false
        return savePin(newPin)
    }

    /**
     * Réinitialisation encadrée du code PIN (déclenchée après confirmation explicite de l'utilisateur).
     */
    fun resetPinControlled(newPin: String): Boolean = savePin(newPin)

    fun recordActivityTimestamp() {
        prefs.edit().putLong(KEY_LAST_ACTIVITY, System.currentTimeMillis()).apply()
    }

    fun shouldAutoLock(timeoutMillis: Long = 120_000L): Boolean {
        val last = prefs.getLong(KEY_LAST_ACTIVITY, 0L)
        if (last == 0L) return true
        return (System.currentTimeMillis() - last) >= timeoutMillis
    }

    private fun hashPin(pin: String, salt: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(salt)
        val hashedBytes = digest.digest(pin.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(hashedBytes, Base64.NO_WRAP)
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = keyStore.getKey(KEYSTORE_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        val spec = KeyGenParameterSpec.Builder(
            KEYSTORE_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGen.init(spec)
        return keyGen.generateKey()
    }
}
