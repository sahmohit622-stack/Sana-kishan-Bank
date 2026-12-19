package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
  entities = [
    UserEntity::class,
    MemberEntity::class,
    DayBookEntity::class,
    LoanEntity::class,
    NoticeEntity::class,
    CoopSettingEntity::class,
    PasswordResetRequestEntity::class,
    AuditLogEntity::class,
    NotificationEntity::class
  ],
  version = 9,
  exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
  abstract fun coopDao(): CoopDao

  companion object {
    @Volatile private var INSTANCE: AppDatabase? = null

    fun getDatabase(context: Context): AppDatabase {
      return INSTANCE
        ?: synchronized(this) {
          val instance =
            Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "sana_kishan_coop.db"
              )
              .fallbackToDestructiveMigration(dropAllTables = true)
              .addCallback(DatabaseCallback())
              .build()
          INSTANCE = instance
          instance
        }
    }

    private class DatabaseCallback : RoomDatabase.Callback() {
      override fun onCreate(db: SupportSQLiteDatabase) {
        super.onCreate(db)
        INSTANCE?.let { database ->
          CoroutineScope(Dispatchers.IO).launch { populateSeedData(database.coopDao()) }
        }
      }

      override fun onDestructiveMigration(db: SupportSQLiteDatabase) {
        super.onDestructiveMigration(db)
        INSTANCE?.let { database ->
          CoroutineScope(Dispatchers.IO).launch { populateSeedData(database.coopDao()) }
        }
      }

      private suspend fun populateSeedData(dao: CoopDao) {
        // Production Cooperative Settings (अध्यक्ष: Dhupendra Sah, कोषाध्यक्ष: Blank)
        dao.insertOrUpdateSettings(
          CoopSettingEntity(
            id = 1,
            presidentName = "Dhupendra Sah",
            treasurerName = "",
            managerName = "",
            coopName = "Sana Kishan Krishi Sahakari Sanstha Ltd",
            coopAddress = "Pheta-01, Triveni, Bara",
            contactNumber = "9845311121 / 9804200591"
          )
        )

        // Official Admin & Staff Credentials
        dao.insertUser(
          UserEntity(
            username = "admin",
            passwordHash = "admin123",
            role = "SUPER_ADMIN",
            memberId = null,
            fullName = "Dhupendra Sah (Admin / Chairperson)"
          )
        )
        dao.insertUser(
          UserEntity(
            username = "staff",
            passwordHash = "staff123",
            role = "STAFF",
            memberId = null,
            fullName = "Accountant / Staff"
          )
        )

        // Official Welcome Notice
        dao.insertNotice(
          NoticeEntity(
            id = 1,
            title = "साना किसान कृषि सहकारी संस्था लि. डिजिटल पासबुक सेवा प्रारम्भ",
            content = "फेता-०१, त्रिवेणीका सम्पूर्ण शेयर सदस्यहरूको शेयर, बचत तथा ऋण सम्बन्धी डिजिटल पास-बुक सेवा आधिकारिक रूपमा सञ्चालन गरिएको छ।",
            publishedDate = "2083-11-10",
            priority = "Normal",
            publishedBy = "Dhupendra Sah (Chairperson)"
          )
        )
      }
    }
  }
}
