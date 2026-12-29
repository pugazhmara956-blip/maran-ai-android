package com.maran.ai.data.db

import android.content.Context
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
        private const val DATABASE_NAME = "maran_ai_secure_vault.db"

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context, securityManager: SecurityManager): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context, securityManager).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context, securityManager: SecurityManager): AppDatabase {
            // Retrieve AES-256 passphrase safely generated and managed by SecurityManager
            val passphraseBytes = securityManager.getOrCreateDatabasePassphrase()
            val openHelperFactory = SupportFactory(passphraseBytes)

            return Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                DATABASE_NAME
            )
                .openHelperFactory(openHelperFactory)
                .fallbackToDestructiveMigration()
                .build()
        }
    }
}
