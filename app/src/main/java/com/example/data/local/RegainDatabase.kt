package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.domain.AppCategory
import com.example.domain.TimeUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        FocusTagEntity::class,
        FocusSessionEntity::class,
        StudyScheduleEntity::class,
        AppRuleEntity::class,
        BlockedDomainEntity::class,
        AllowlistedDomainEntity::class,
        StudyChannelEntity::class,
        StudyStampEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class RegainDatabase : RoomDatabase() {
    abstract fun focusTagDao(): FocusTagDao
    abstract fun focusSessionDao(): FocusSessionDao
    abstract fun studyScheduleDao(): StudyScheduleDao
    abstract fun appRuleDao(): AppRuleDao
    abstract fun blockedDomainDao(): BlockedDomainDao
    abstract fun allowlistedDomainDao(): AllowlistedDomainDao
    abstract fun studyChannelDao(): StudyChannelDao
    abstract fun studyStampDao(): StudyStampDao

    companion object {
        @Volatile
        private var INSTANCE: RegainDatabase? = null

        fun getInstance(context: Context): RegainDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(appContext: Context): RegainDatabase {
            lateinit var db: RegainDatabase
            db = Room.databaseBuilder(
                appContext,
                RegainDatabase::class.java,
                "regain_krishna.db"
            )
                .addCallback(object : Callback() {
                    override fun onCreate(sqlDb: SupportSQLiteDatabase) {
                        super.onCreate(sqlDb)
                        CoroutineScope(Dispatchers.IO).launch {
                            seedDefaults(db)
                        }
                    }
                })
                .build()
            return db
        }

        suspend fun seedDefaults(db: RegainDatabase) {
            val existingTags = db.focusTagDao().getAllOnce()
            if (existingTags.isEmpty()) {
                val defaultTags = listOf(
                    FocusTagEntity(name = "Physics", colorHex = 0xFFF59E0B, isDefault = true),
                    FocusTagEntity(name = "Chemistry", colorHex = 0xFF34D399, isDefault = true),
                    FocusTagEntity(name = "Maths", colorHex = 0xFF818CF8, isDefault = true),
                    FocusTagEntity(name = "Biology", colorHex = 0xFF2DD4BF, isDefault = true),
                    FocusTagEntity(name = "Revision", colorHex = 0xFFFB7185, isDefault = true),
                    FocusTagEntity(name = "Coding", colorHex = 0xFF38BDF8, isDefault = true)
                )
                defaultTags.forEach { db.focusTagDao().insert(it) }
            }

            if (db.studyChannelDao().getAllOnce().isEmpty()) {
                listOf(
                    StudyChannelEntity(
                        name = "Physics Wallah",
                        handle = "@PhysicsWallah",
                        channelId = "UCiGyWN6DEbnj2alu7iapuKQ",
                        categoryTag = "Physics"
                    ),
                    StudyChannelEntity(
                        name = "Khan Academy",
                        handle = "@khanacademy",
                        channelId = "UC4a-Gbdw7vOaccHmFo40b9g",
                        categoryTag = "Maths"
                    ),
                    StudyChannelEntity(
                        name = "NCERT Official",
                        handle = "@NCERTOfficial",
                        channelId = "UCT0s92hGjqLX6p7qY9BBrSA",
                        categoryTag = "Revision"
                    ),
                    StudyChannelEntity(
                        name = "MIT OpenCourseWare",
                        handle = "@mitocw",
                        channelId = "UCEBb1b_L6zDS3xTUrIALZOw",
                        categoryTag = "Coding"
                    )
                ).forEach { db.studyChannelDao().insert(it) }
            }

            if (db.allowlistedDomainDao().getAllOnce().isEmpty()) {
                listOf(
                    AllowlistedDomainEntity("wikipedia.org", "Wikipedia"),
                    AllowlistedDomainEntity("khanacademy.org", "Khan Academy"),
                    AllowlistedDomainEntity("ncert.nic.in", "NCERT Portal"),
                    AllowlistedDomainEntity("docs.python.org", "Python Docs"),
                    AllowlistedDomainEntity("developer.android.com", "Android Developers"),
                    AllowlistedDomainEntity("github.com", "GitHub")
                ).forEach { db.allowlistedDomainDao().insert(it) }
            }

            if (db.blockedDomainDao().getAllOnce().isEmpty()) {
                listOf(
                    BlockedDomainEntity("instagram.com"),
                    BlockedDomainEntity("tiktok.com"),
                    BlockedDomainEntity("reddit.com")
                ).forEach { db.blockedDomainDao().insert(it) }
            }

            if (db.appRuleDao().getAllOnce().isEmpty()) {
                val today = TimeUtils.currentEpochDay()
                db.appRuleDao().insertAllIgnore(
                    listOf(
                        AppRuleEntity("com.instagram.android", "Instagram", AppCategory.DISTRACTING.name, isBlockedInFocus = true, dailyLimitMinutes = 10, usedTodayMillis = 6 * 60_000L, lastResetEpochDay = today),
                        AppRuleEntity("com.google.android.youtube", "YouTube", AppCategory.DISTRACTING.name, isBlockedInFocus = true, dailyLimitMinutes = 20, usedTodayMillis = 12 * 60_000L, lastResetEpochDay = today),
                        AppRuleEntity("com.snapchat.android", "Snapchat", AppCategory.DISTRACTING.name, isBlockedInFocus = true, dailyLimitMinutes = 10, usedTodayMillis = 4 * 60_000L, lastResetEpochDay = today),
                        AppRuleEntity("com.facebook.katana", "Facebook", AppCategory.DISTRACTING.name, isBlockedInFocus = true, dailyLimitMinutes = 15, usedTodayMillis = 0L, lastResetEpochDay = today),
                        AppRuleEntity("com.reddit.frontpage", "Reddit", AppCategory.DISTRACTING.name, isBlockedInFocus = true, dailyLimitMinutes = 15, usedTodayMillis = 5 * 60_000L, lastResetEpochDay = today),
                        AppRuleEntity("org.khanacademy.android", "Khan Academy", AppCategory.PRODUCTIVE.name, isBlockedInFocus = false, dailyLimitMinutes = 0, usedTodayMillis = 38 * 60_000L, lastResetEpochDay = today),
                        AppRuleEntity("com.google.android.apps.docs", "Google Docs", AppCategory.PRODUCTIVE.name, isBlockedInFocus = false, dailyLimitMinutes = 0, usedTodayMillis = 22 * 60_000L, lastResetEpochDay = today),
                        AppRuleEntity("com.whatsapp", "WhatsApp", AppCategory.OTHERS.name, isBlockedInFocus = false, dailyLimitMinutes = 25, usedTodayMillis = 11 * 60_000L, lastResetEpochDay = today)
                    )
                )
            }
        }
    }
}
