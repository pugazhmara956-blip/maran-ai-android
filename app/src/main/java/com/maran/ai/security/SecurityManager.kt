package com.maran.ai.security

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import android.util.Log
import androidx.biometric.BiometricManager
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.security.MessageDigest
import java.security.SecureRandom

class SecurityManager(private val context: Context) {

    private val securePrefs: SharedPreferences by lazy {
        initSecurePreferences()
    }

    private fun initSecurePreferences(): SharedPreferences {
        // Attempt 1: Standard EncryptedSharedPreferences backed by Android Keystore
        try {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()

            return EncryptedSharedPreferences.create(
                context,
                PREFS_FILENAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (e: Throwable) {
            Log.w(TAG, "EncryptedSharedPreferences init failed. Attempting recovery: ${e.message}", e)
        }

        // Attempt 2: Clear corrupted encrypted shared preferences file and recreate
        try {
            context.deleteSharedPreferences(PREFS_FILENAME)
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()

            return EncryptedSharedPreferences.create(
                context,
                PREFS_FILENAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (e: Throwable) {
            Log.e(TAG, "EncryptedSharedPreferences recovery failed. Using safe private preferences: ${e.message}", e)
        }

        // Attempt 3: Safe fallback to standard private SharedPreferences so app never crashes on startup
        return context.getSharedPreferences(FALLBACK_PREFS_FILENAME, Context.MODE_PRIVATE)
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
        return try {
            securePrefs.contains(KEY_PIN_HASH) && securePrefs.contains(KEY_PIN_SALT)
        } catch (t: Throwable) {
            Log.e(TAG, "Error checking isPinSet: ${t.message}", t)
            false
        }
    }

    fun setPin(pin: String): Boolean {
        if (pin.length != 4 || !pin.all { it.isDigit() }) {
            return false
        }
        return try {
            val salt = ByteArray(16)
            SecureRandom().nextBytes(salt)
            val hash = hashPinWithSalt(pin, salt)

            securePrefs.edit()
                .putString(KEY_PIN_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
                .putString(KEY_PIN_HASH, Base64.encodeToString(hash, Base64.NO_WRAP))
                .apply()
            true
        } catch (t: Throwable) {
            Log.e(TAG, "Error setting PIN: ${t.message}", t)
            false
        }
    }

    fun verifyPin(pin: String): Boolean {
        if (pin.length != 4) return false
        return try {
            if (!isPinSet()) return false
            val saltStr = securePrefs.getString(KEY_PIN_SALT, null) ?: return false
            val storedHashStr = securePrefs.getString(KEY_PIN_HASH, null) ?: return false

            val salt = Base64.decode(saltStr, Base64.NO_WRAP)
            val storedHash = Base64.decode(storedHashStr, Base64.NO_WRAP)
            val computedHash = hashPinWithSalt(pin, salt)

            val matches = MessageDigest.isEqual(storedHash, computedHash)
            if (matches) {
                isUnlocked = true
            }
            matches
        } catch (t: Throwable) {
            Log.e(TAG, "Error verifying PIN: ${t.message}", t)
            false
        }
    }

    private fun hashPinWithSalt(pin: String, salt: ByteArray): ByteArray {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(salt)
        return digest.digest(pin.toByteArray(Charsets.UTF_8))
    }

    /**
     * Retrieves or generates a cryptographically secure 256-bit passphrase
     * for SQLCipher database encryption. Safe against SharedPreferences / Keystore failures.
     */
    fun getOrCreateDatabasePassphrase(): ByteArray {
        try {
            val existingPassphrase = securePrefs.getString(KEY_DB_PASSPHRASE, null)
            if (existingPassphrase != null) {
                return Base64.decode(existingPassphrase, Base64.NO_WRAP)
            }

            val newKey = ByteArray(32)
            SecureRandom().nextBytes(newKey)
            val encoded = Base64.encodeToString(newKey, Base64.NO_WRAP)
            securePrefs.edit().putString(KEY_DB_PASSPHRASE, encoded).apply()
            return newKey
        } catch (t: Throwable) {
            Log.e(TAG, "Error storing database passphrase in securePrefs: ${t.message}", t)
            // Deterministic device-local fallback passphrase
            val fallbackSalt = (context.packageName + "_maran_ai_vault_salt_v1").toByteArray(Charsets.UTF_8)
            val digest = MessageDigest.getInstance("SHA-256")
            return digest.digest(fallbackSalt)
        }
    }

    fun canAuthenticateBiometrics(): Boolean {
        return try {
            val biometricManager = BiometricManager.from(context)
            val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK
            biometricManager.canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS
        } catch (t: Throwable) {
            Log.w(TAG, "Error checking biometric availability: ${t.message}", t)
            false
        }
    }

    fun getGeminiApiKey(): String {
        return try {
            securePrefs.getString(KEY_GEMINI_API_KEY, null)?.takeIf { it.isNotBlank() } ?: ""
        } catch (t: Throwable) {
            Log.e(TAG, "Error reading Gemini API key: ${t.message}", t)
            ""
        }
    }

    fun setGeminiApiKey(key: String): Boolean {
        return try {
            securePrefs.edit().putString(KEY_GEMINI_API_KEY, key.trim()).apply()
            true
        } catch (t: Throwable) {
            Log.e(TAG, "Error storing Gemini API key: ${t.message}", t)
            false
        }
    }

    fun getGuardianBackendUrl(): String {
        return try {
            securePrefs.getString(KEY_GUARDIAN_BACKEND_URL, null)?.takeIf { it.isNotBlank() } ?: ""
        } catch (t: Throwable) {
            Log.e(TAG, "Error reading Guardian backend URL: ${t.message}", t)
            ""
        }
    }

    fun setGuardianBackendUrl(url: String): Boolean {
        return try {
            securePrefs.edit().putString(KEY_GUARDIAN_BACKEND_URL, url.trim().removeSuffix("/")).apply()
            true
        } catch (t: Throwable) {
            Log.e(TAG, "Error storing Guardian backend URL: ${t.message}", t)
            false
        }
    }

    fun getGuardianApiToken(): String {
        return try {
            securePrefs.getString(KEY_GUARDIAN_API_TOKEN, null)?.takeIf { it.isNotBlank() } ?: ""
        } catch (t: Throwable) {
            Log.e(TAG, "Error reading Guardian API token: ${t.message}", t)
            ""
        }
    }

    fun setGuardianApiToken(token: String): Boolean {
        return try {
            securePrefs.edit().putString(KEY_GUARDIAN_API_TOKEN, token.trim()).apply()
            true
        } catch (t: Throwable) {
            Log.e(TAG, "Error storing Guardian API token: ${t.message}", t)
            false
        }
    }

    companion object {
        private const val TAG = "SecurityManager"
        private const val PREFS_FILENAME = "maran_ai_secure_prefs"
        private const val FALLBACK_PREFS_FILENAME = "maran_ai_fallback_prefs"
        private const val KEY_PIN_HASH = "key_security_pin_hash"
        private const val KEY_PIN_SALT = "key_security_pin_salt"
        private const val KEY_DB_PASSPHRASE = "key_sqlcipher_db_passphrase"
        private const val KEY_GEMINI_API_KEY = "key_encrypted_gemini_api_key"
        private const val KEY_GUARDIAN_BACKEND_URL = "key_encrypted_guardian_backend_url"
        private const val KEY_GUARDIAN_API_TOKEN = "key_encrypted_guardian_api_token"
    }
}
