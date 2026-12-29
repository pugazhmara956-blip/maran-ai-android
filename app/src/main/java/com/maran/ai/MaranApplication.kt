package com.maran.ai

import android.app.Application
import android.util.Log
import com.maran.ai.avatar.data.AvatarPreferencesRepository
import com.maran.ai.crash.CrashLogger
import com.maran.ai.data.db.AppDatabase
import com.maran.ai.data.reminder.ReminderScheduler
import com.maran.ai.security.SecurityManager

/**
 * MaranApplication: Safe application entry point.
 * Does not initialize SQLCipher, Room, BiometricPrompt, TTS, or network subsystems eagerly on startup.
 * All subsystems are resolved lazily on demand with try/catch fallbacks.
 */
class MaranApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        instance = this

        // 1. Install CrashLogger immediately so any startup crash is saved and displayed
        CrashLogger.install(this)
        Log.i(TAG, "MaranApplication created in ultra-safe mode. All heavy services are deferred.")
    }

    private var _securityManager: SecurityManager? = null
    val securityManager: SecurityManager
        get() {
            return _securityManager ?: synchronized(this) {
                _securityManager ?: runCatching {
                    SecurityManager(this)
                }.getOrElse {
                    Log.e(TAG, "SecurityManager lazy init failed: ${it.message}", it)
                    SecurityManager(this)
                }.also { _securityManager = it }
            }
        }

    private var _database: AppDatabase? = null
    val database: AppDatabase
        get() {
            return _database ?: synchronized(this) {
                _database ?: runCatching {
                    AppDatabase.getInstance(this, securityManager)
                }.getOrElse {
                    Log.e(TAG, "AppDatabase lazy init failed: ${it.message}", it)
                    AppDatabase.getInstance(this, securityManager)
                }.also { _database = it }
            }
        }

    private var _reminderScheduler: ReminderScheduler? = null
    val reminderScheduler: ReminderScheduler
        get() {
            return _reminderScheduler ?: synchronized(this) {
                _reminderScheduler ?: runCatching {
                    ReminderScheduler(this).apply {
                        runCatching { createNotificationChannel() }
                    }
                }.getOrElse {
                    Log.e(TAG, "ReminderScheduler lazy init failed: ${it.message}", it)
                    ReminderScheduler(this)
                }.also { _reminderScheduler = it }
            }
        }

    private var _avatarPreferencesRepository: AvatarPreferencesRepository? = null
    val avatarPreferencesRepository: AvatarPreferencesRepository
        get() {
            return _avatarPreferencesRepository ?: synchronized(this) {
                _avatarPreferencesRepository ?: runCatching {
                    AvatarPreferencesRepository(this)
                }.getOrElse {
                    Log.e(TAG, "AvatarPreferencesRepository lazy init failed: ${it.message}", it)
                    AvatarPreferencesRepository(this)
                }.also { _avatarPreferencesRepository = it }
            }
        }

    companion object {
        private const val TAG = "MaranApplication"
        lateinit var instance: MaranApplication
            private set
    }
}
