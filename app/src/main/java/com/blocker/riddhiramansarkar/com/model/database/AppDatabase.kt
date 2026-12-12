package com.blocker.riddhiramansarkar.com.model.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.blocker.riddhiramansarkar.com.model.dao.BlockedRequestDao
import com.blocker.riddhiramansarkar.com.model.dao.FilterListDao
import com.blocker.riddhiramansarkar.com.model.dao.UserSettingsDao
import com.blocker.riddhiramansarkar.com.model.entity.BlockedRequestEntity
import com.blocker.riddhiramansarkar.com.model.entity.CustomRuleEntity
import com.blocker.riddhiramansarkar.com.model.entity.FilterListEntity
import com.blocker.riddhiramansarkar.com.model.entity.UserSettingsEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        BlockedRequestEntity::class,
        FilterListEntity::class,
        UserSettingsEntity::class,
        CustomRuleEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun blockedRequestDao(): BlockedRequestDao
    abstract fun filterListDao(): FilterListDao
    abstract fun userSettingsDao(): UserSettingsDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "blocker_db"
                )
                    .addCallback(DatabaseCallback())
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }

        private class DatabaseCallback : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                INSTANCE?.let { database ->
                    CoroutineScope(Dispatchers.IO).launch {
                        populateDefaults(database)
                    }
                }
            }

            override fun onDestructiveMigration(db: SupportSQLiteDatabase) {
                super.onDestructiveMigration(db)
                INSTANCE?.let { database ->
                    CoroutineScope(Dispatchers.IO).launch {
                        populateDefaults(database)
                    }
                }
            }

            private suspend fun populateDefaults(db: AppDatabase) {
                db.userSettingsDao().insertOrUpdate(UserSettingsEntity())

                db.filterListDao().insertOrUpdateFilterList(
                    FilterListEntity(
                        id = "easylist",
                        name = "EasyList",
                        description = "Primary filter list for blocking advertisements on web pages.",
                        ruleCount = 79500,
                        isEnabled = true
                    )
                )

                db.filterListDao().insertOrUpdateFilterList(
                    FilterListEntity(
                        id = "easyprivacy",
                        name = "EasyPrivacy",
                        description = "Blocks online tracking scripts and privacy-invading telemetry.",
                        ruleCount = 57600,
                        isEnabled = true
                    )
                )

                db.filterListDao().insertOrUpdateFilterList(
                    FilterListEntity(
                        id = "youtube_network",
                        name = "YouTube Network Rules",
                        description = "Filters YouTube ad endpoints and companion renderers.",
                        ruleCount = 12,
                        isEnabled = true
                    )
                )

                val extraLists = listOf(
                    FilterListEntity(
                        id = "adguard_base",
                        name = "AdGuard Base",
                        description = "AdGuard Base filter (filters.adtidy.org/extension/ublock/filters/2.txt)",
                        ruleCount = 45000,
                        isEnabled = false
                    ),
                    FilterListEntity(
                        id = "adguard_tracking",
                        name = "AdGuard Tracking Protection",
                        description = "Blocks counters, web analytics, and trackers (filters/3.txt)",
                        ruleCount = 35000,
                        isEnabled = false
                    ),
                    FilterListEntity(
                        id = "adguard_mobile",
                        name = "AdGuard Mobile Ads",
                        description = "Blocks ads on mobile devices and mobile apps (filters/11.txt)",
                        ruleCount = 12000,
                        isEnabled = false
                    ),
                    FilterListEntity(
                        id = "oisd_small",
                        name = "OISD Small",
                        description = "Lightweight domain blocklist (small.oisd.nl/abp)",
                        ruleCount = 50000,
                        isEnabled = false
                    ),
                    FilterListEntity(
                        id = "oisd_big",
                        name = "OISD Big",
                        description = "Comprehensive domain blocklist (abp.oisd.nl)",
                        ruleCount = 250000,
                        isEnabled = false
                    ),
                    FilterListEntity(
                        id = "hagezi_pro",
                        name = "HaGeZi Multi PRO",
                        description = "Sweeper blocklist for ads, tracking, and telemetry (hagezi/dns-blocklists)",
                        ruleCount = 180000,
                        isEnabled = false
                    ),
                    FilterListEntity(
                        id = "peter_lowe",
                        name = "Peter Lowe's Ad & Tracking",
                        description = "Curated ad & tracking server list (pgl.yoyo.org)",
                        ruleCount = 3500,
                        isEnabled = false
                    ),
                    FilterListEntity(
                        id = "steven_black",
                        name = "StevenBlack Unified Hosts",
                        description = "Unified hosts file for adware + malware (github.com/StevenBlack/hosts)",
                        ruleCount = 140000,
                        isEnabled = false
                    )
                )
                extraLists.forEach { db.filterListDao().insertOrUpdateFilterList(it) }
            }
        }
    }
}
