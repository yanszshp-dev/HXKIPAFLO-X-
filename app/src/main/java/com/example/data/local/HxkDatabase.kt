package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        AccessCodeEntity::class,
        AiMessageEntity::class,
        ActivityLogEntity::class,
        FloatingNoteEntity::class,
        DailyUsageEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class HxkDatabase : RoomDatabase() {
    abstract fun accessCodeDao(): AccessCodeDao
    abstract fun aiMessageDao(): AiMessageDao
    abstract fun activityLogDao(): ActivityLogDao
    abstract fun floatingNoteDao(): FloatingNoteDao
    abstract fun dailyUsageDao(): DailyUsageDao

    companion object {
        @Volatile
        private var INSTANCE: HxkDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                migrateToSingleDev(db)
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE floating_notes ADD COLUMN title TEXT NOT NULL DEFAULT ''")
                migrateToSingleDev(db)
            }
        }

        private fun migrateToSingleDev(db: SupportSQLiteDatabase) {
            val now = System.currentTimeMillis()
            val expires = now + (3650L * 24 * 60 * 60 * 1000)
            db.execSQL("DELETE FROM access_codes")
            db.execSQL(
                "INSERT INTO access_codes (code, role, status, createdBy, createdAt, expiresAt, maxUses, usedCount, deviceId, displayName) VALUES (?, ?, ?, ?, ?, ?, ?, ?, NULL, ?)",
                arrayOf<Any>(
                    "YANSZDEV",
                    UserRole.DEVELOPER.name,
                    CodeStatus.APPROVED.name,
                    "system",
                    now,
                    expires,
                    999,
                    0,
                    "developer"
                )
            )
        }

        fun getInstance(context: Context): HxkDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): HxkDatabase {
            return Room.databaseBuilder(
                context,
                HxkDatabase::class.java,
                "hxkipaflox_db"
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        CoroutineScope(Dispatchers.IO).launch {
                            seedInitialData(getInstance(context))
                        }
                    }
                })
                .build()
        }

        suspend fun seedInitialData(db: HxkDatabase) {
            val now = System.currentTimeMillis()
            val tenYearsMs = 3650L * 24 * 60 * 60 * 1000

            db.accessCodeDao().insertAllIgnore(
                listOf(
                    AccessCodeEntity(
                        code = "YANSZDEV",
                        role = UserRole.DEVELOPER.name,
                        status = CodeStatus.APPROVED.name,
                        createdBy = "system",
                        createdAt = now,
                        expiresAt = now + tenYearsMs,
                        maxUses = 999,
                        usedCount = 0,
                        displayName = "developer"
                    )
                )
            )

            val labels = listOf("sen", "sel", "rab", "kam", "jum", "sab", "min")
            val seedCounts = listOf(4, 7, 5, 11, 8, 6, 3)
            db.dailyUsageDao().insertAllIgnore(
                labels.mapIndexed { idx, label ->
                    DailyUsageEntity(dayIndex = idx, label = label, count = seedCounts[idx], updatedAt = now)
                }
            )

            db.activityLogDao().insert(
                ActivityLogEntity(
                    title = "sistem siap",
                    detail = "database lokal siap digunakan",
                    category = "auth",
                    timestamp = now
                )
            )
        }
    }
}
