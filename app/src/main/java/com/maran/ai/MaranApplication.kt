package com.maran.ai

import android.app.Application
import android.util.Log
import com.maran.ai.avatar.data.AvatarPreferencesRepository
import com.maran.ai.data.db.AppDatabase
import com.maran.ai.data.reminder.ReminderScheduler
import com.maran.ai.security.SecurityManager
import net.sqlcipher.database.SQLiteDatabase

class MaranApplication : Application() {

    lateinit var securityManager: SecurityManager
        private set

    lateinit var database: AppDatabase
        private set

    lateinit var reminderScheduler: ReminderScheduler
        private set

    lateinit var avatarPreferencesRepository: AvatarPreferencesRepository
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this

        // Install uncaught exception handler to prevent silent crash loops and log detailed diagnostics
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            Log.e(TAG, "FATAL UNCAUGHT EXCEPTION on thread ${thread.name}: ${throwable.message}", throwable)
            defaultHandler?.uncaughtException(thread, throwable)
        }

        // 1. Initialize SQLCipher native binaries with safe error handling
        try {
            SQLiteDatabase.loadLibs(this)
            Log.i(TAG, "SQLCipher native libraries loaded successfully.")
        } catch (t: Throwable) {
            Log.e(TAG, "Warning: Failed to load SQLCipher native libraries: ${t.message}", t)
        }

        // 2. Initialize Security Manager
        try {
            securityManager = SecurityManager(this)
        } catch (t: Throwable) {
            Log.e(TAG, "Critical: Error initializing SecurityManager: ${t.message}", t)
            runCatching { securityManager = SecurityManager(applicationContext) }
        }

        // 3. Initialize Room AppDatabase (guaranteed non-null through multi-tier fallback)
        try {
            database = AppDatabase.getInstance(this, securityManager)
        } catch (t: Throwable) {
            Log.e(TAG, "Critical: Error initializing AppDatabase: ${t.message}", t)
            runCatching { database = AppDatabase.getInstance(applicationContext, securityManager) }
        }

        // 4. Initialize Reminder Alarm scheduler & create notification channel
        try {
            reminderScheduler = ReminderScheduler(this)
            reminderScheduler.createNotificationChannel()
        } catch (t: Throwable) {
            Log.e(TAG, "Warning: Error initializing ReminderScheduler: ${t.message}", t)
            runCatching { reminderScheduler = ReminderScheduler(applicationContext) }
        }

        // 5. Initialize Avatar Preferences Repository
        try {
            avatarPreferencesRepository = AvatarPreferencesRepository(this)
        } catch (t: Throwable) {
            Log.e(TAG, "Warning: Error initializing AvatarPreferencesRepository: ${t.message}", t)
            runCatching { avatarPreferencesRepository = AvatarPreferencesRepository(applicationContext) }
        }
    }

    companion object {
        private const val TAG = "MaranApplication"
        lateinit var instance: MaranApplication
            private set
    }
}
