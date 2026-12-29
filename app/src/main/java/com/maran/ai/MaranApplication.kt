package com.maran.ai

import android.app.Application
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

        // Initialize SQLCipher native binaries
        SQLiteDatabase.loadLibs(this)

        // Initialize Security Manager
        securityManager = SecurityManager(this)

        // Initialize Encrypted Room AppDatabase
        database = AppDatabase.getInstance(this, securityManager)

        // Initialize Reminder Alarm scheduler & create notification channel
        reminderScheduler = ReminderScheduler(this)
        reminderScheduler.createNotificationChannel()

        // Initialize Avatar Preferences Repository
        avatarPreferencesRepository = AvatarPreferencesRepository(this)
    }

    companion object {
        lateinit var instance: MaranApplication
            private set
    }
}
