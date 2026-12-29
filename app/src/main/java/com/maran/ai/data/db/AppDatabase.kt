package com.maran.ai.data.db

import android.content.Context
import android.util.Log
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.maran.ai.data.model.Memory
import com.maran.ai.data.model.Reminder
import com.maran.ai.security.SecurityManager
import net.sqlcipher.database.SupportFactory

@Database(
    entities = [Memory::class, Reminder::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun memoryDao(): MemoryDao
    abstract fun reminderDao(): ReminderDao

    companion object {
        private const val TAG = "AppDatabase"
        private const val DATABASE_NAME = "maran_ai_secure_vault.db"
        private const val FALLBACK_DATABASE_NAME = "maran_ai_vault_fallback.db"

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context, securityManager: SecurityManager): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabaseWithFallbacks(context, securityManager).also { INSTANCE = it }
            }
        }

        private fun buildDatabaseWithFallbacks(context: Context, securityManager: SecurityManager): AppDatabase {
            val appContext = context.applicationContext

            // Tier 1: Try building with SQLCipher encryption if native library loads cleanly
            try {
                net.sqlcipher.database.SQLiteDatabase.loadLibs(appContext)
                val passphraseBytes = securityManager.getOrCreateDatabasePassphrase()
                val openHelperFactory = SupportFactory(passphraseBytes, null, false)

                return Room.databaseBuilder(
                    appContext,
                    AppDatabase::class.java,
                    DATABASE_NAME
                )
                    .openHelperFactory(openHelperFactory)
                    .fallbackToDestructiveMigration()
                    .build()
            } catch (t: Throwable) {
                Log.w(TAG, "Tier 1: SQLCipher encrypted database creation failed (${t.javaClass.simpleName}): ${t.message}. Falling back to standard Room SQLite.", t)
            }

            // Tier 2: Standard Room SQLite database without SQLCipher (e.g. if 16KB page size or native lib fails on Android 15)
            try {
                return Room.databaseBuilder(
                    appContext,
                    AppDatabase::class.java,
                    FALLBACK_DATABASE_NAME
                )
                    .fallbackToDestructiveMigration()
                    .build()
            } catch (t: Throwable) {
                Log.e(TAG, "Tier 2: Fallback SQLite database creation failed: ${t.message}. Attempting in-memory fallback.", t)
            }

            // Tier 3: In-memory Room database as final safety net (so app NEVER crashes on startup)
            return Room.inMemoryDatabaseBuilder(
                appContext,
                AppDatabase::class.java
            )
                .fallbackToDestructiveMigration()
                .build()
        }
    }
}
