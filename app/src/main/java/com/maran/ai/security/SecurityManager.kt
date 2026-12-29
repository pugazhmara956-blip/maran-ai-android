package com.maran.ai.security

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import androidx.biometric.BiometricManager
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.security.MessageDigest
import java.security.SecureRandom

class SecurityManager(private val context: Context) {

    private val masterKey: MasterKey by lazy {
        MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
    }

    private val securePrefs: SharedPreferences by lazy {
        EncryptedSharedPreferences.create(
            context,
            PREFS_FILENAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    @Volatile
    var isUnlocked: Boolean = false
        private set

    fun lock() {
        isUnlocked = false
    }

    fun unlock() {
        isUnlocked = true
    }

    fun isPinSet(): Boolean {
        return securePrefs.contains(KEY_PIN_HASH) && securePrefs.contains(KEY_PIN_SALT)
    }

    fun setPin(pin: String): Boolean {
        if (pin.length != 4 || !pin.all { it.isDigit() }) {
            return false
        }
        val salt = ByteArray(16)
        SecureRandom().nextBytes(salt)
        val hash = hashPinWithSalt(pin, salt)

        securePrefs.edit()
            .putString(KEY_PIN_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString(KEY_PIN_HASH, Base64.encodeToString(hash, Base64.NO_WRAP))
            .apply()
        return true
    }

    fun verifyPin(pin: String): Boolean {
        if (!isPinSet() || pin.length != 4) return false
        val saltStr = securePrefs.getString(KEY_PIN_SALT, null) ?: return false
        val storedHashStr = securePrefs.getString(KEY_PIN_HASH, null) ?: return false

        val salt = Base64.decode(saltStr, Base64.NO_WRAP)
        val storedHash = Base64.decode(storedHashStr, Base64.NO_WRAP)
        val computedHash = hashPinWithSalt(pin, salt)

        val matches = MessageDigest.isEqual(storedHash, computedHash)
        if (matches) {
            isUnlocked = true
        }
        return matches
    }

    private fun hashPinWithSalt(pin: String, salt: ByteArray): ByteArray {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(salt)
        return digest.digest(pin.toByteArray(Charsets.UTF_8))
    }

    /**
     * Retrieves or generates a cryptographically secure 256-bit passphrase
     * for SQLCipher database encryption. Stored safely in EncryptedSharedPreferences.
     */
    fun getOrCreateDatabasePassphrase(): ByteArray {
        val existingPassphrase = securePrefs.getString(KEY_DB_PASSPHRASE, null)
        if (existingPassphrase != null) {
            return Base64.decode(existingPassphrase, Base64.NO_WRAP)
        }

        val newKey = ByteArray(32)
        SecureRandom().nextBytes(newKey)
        val encoded = Base64.encodeToString(newKey, Base64.NO_WRAP)
        securePrefs.edit().putString(KEY_DB_PASSPHRASE, encoded).apply()
        return newKey
    }

    fun canAuthenticateBiometrics(): Boolean {
        val biometricManager = BiometricManager.from(context)
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK
        return biometricManager.canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS
    }

    companion object {
        private const val PREFS_FILENAME = "maran_ai_secure_prefs"
        private const val KEY_PIN_HASH = "key_security_pin_hash"
        private const val KEY_PIN_SALT = "key_security_pin_salt"
        private const val KEY_DB_PASSPHRASE = "key_sqlcipher_db_passphrase"
    }
}
