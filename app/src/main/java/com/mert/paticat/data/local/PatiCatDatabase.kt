package com.mert.paticat.data.local

import androidx.room.Database
import androidx.room.migration.Migration
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.mert.paticat.data.local.dao.*
import com.mert.paticat.data.local.entity.*

@Database(
    entities = [
        CatEntity::class,
        DailyStatsEntity::class,
        UserProfileEntity::class,
        InventoryEntity::class,
        EconomyEventEntity::class,
        WalkSessionEntity::class,
        UnlockedItemEntity::class
    ],
    version = 19, // Version 19: drop body weight from user_profile
    exportSchema = false
)
abstract class PatiCatDatabase : RoomDatabase() {

    abstract fun catDao(): CatDao
    abstract fun dailyStatsDao(): DailyStatsDao
    abstract fun userProfileDao(): UserProfileDao
    abstract fun inventoryDao(): InventoryDao
    abstract fun economyEventDao(): EconomyEventDao
    abstract fun walkSessionDao(): WalkSessionDao
    abstract fun unlockedItemDao(): UnlockedItemDao

    companion object {
        const val DATABASE_NAME = "paticat_database"

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(database: SupportSQLiteDatabase) {
                // Add lastInteractionTime column to cat_state table with current time as default
                val now = System.currentTimeMillis()
                database.execSQL("ALTER TABLE cat_state ADD COLUMN lastInteractionTime INTEGER NOT NULL DEFAULT $now")
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(database: SupportSQLiteDatabase) {
                // Create inventory table for shop system
                database.execSQL("CREATE TABLE IF NOT EXISTS inventory (foodItemId TEXT NOT NULL PRIMARY KEY, quantity INTEGER NOT NULL DEFAULT 0)")
                // Migrate existing foodPoints to coins (gold) without loss
                database.execSQL("UPDATE cat_state SET coins = coins + foodPoints WHERE foodPoints > 0")
                database.execSQL("UPDATE cat_state SET foodPoints = 0")
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(database: SupportSQLiteDatabase) {
                // Create cat_interactions table for interaction tracking
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS cat_interactions (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "date TEXT NOT NULL, " +
                    "type TEXT NOT NULL, " +
                    "foodItemId TEXT, " +
                    "timestamp INTEGER NOT NULL, " +
                    "details TEXT" +
                    ")"
                )
                database.execSQL("CREATE INDEX IF NOT EXISTS index_cat_interactions_date ON cat_interactions(date)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_cat_interactions_type ON cat_interactions(type)")
            }
        }

        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS economy_events (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "date TEXT NOT NULL, " +
                        "timestamp INTEGER NOT NULL, " +
                        "source TEXT NOT NULL, " +
                        "delta INTEGER NOT NULL, " +
                        "balanceBefore INTEGER NOT NULL, " +
                        "balanceAfter INTEGER NOT NULL, " +
                        "note TEXT" +
                    ")"
                )
                database.execSQL("CREATE INDEX IF NOT EXISTS index_economy_events_date ON economy_events(date)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_economy_events_source ON economy_events(source)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_economy_events_timestamp ON economy_events(timestamp)")
            }
        }

        // cat_interactions was created in MIGRATION_10_11 without catId/ForeignKey.
        // This migration recreates the table with the correct schema.
        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(database: SupportSQLiteDatabase) {
                normalizeCatInteractions(database)
            }
        }

        val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(database: SupportSQLiteDatabase) {
                normalizeCatInteractions(database)
            }
        }

        val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(database: SupportSQLiteDatabase) {
                normalizeCatInteractions(database)
            }
        }

        val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(database: SupportSQLiteDatabase) {
                // Feature tables that no longer exist
                database.execSQL("DROP TABLE IF EXISTS cat_interactions")
                database.execSQL("DROP TABLE IF EXISTS missions")
                database.execSQL("DROP TABLE IF EXISTS meals")
                database.execSQL("DROP TABLE IF EXISTS reminder_settings")

                // cat_state: happiness -> mood; energy/xp/level/foodPoints/sleep columns dropped
                database.execSQL(
                    "CREATE TABLE cat_state_new (" +
                        "id INTEGER NOT NULL PRIMARY KEY, " +
                        "name TEXT NOT NULL, " +
                        "hunger INTEGER NOT NULL, " +
                        "mood INTEGER NOT NULL, " +
                        "coins INTEGER NOT NULL, " +
                        "lastUpdated INTEGER NOT NULL, " +
                        "lastInteractionTime INTEGER NOT NULL" +
                        ")"
                )
                database.execSQL(
                    "INSERT INTO cat_state_new (id, name, hunger, mood, coins, lastUpdated, lastInteractionTime) " +
                        "SELECT id, name, hunger, happiness, MIN(MAX(coins, 0), 99999), lastUpdated, lastInteractionTime " +
                        "FROM cat_state"
                )
                database.execSQL("DROP TABLE cat_state")
                database.execSQL("ALTER TABLE cat_state_new RENAME TO cat_state")

                // daily_stats: waterMl and caloriesConsumed dropped
                database.execSQL(
                    "CREATE TABLE daily_stats_new (" +
                        "date TEXT NOT NULL PRIMARY KEY, " +
                        "steps INTEGER NOT NULL, " +
                        "caloriesBurned INTEGER NOT NULL, " +
                        "distanceKm REAL NOT NULL, " +
                        "activeMinutes INTEGER NOT NULL, " +
                        "lastSyncTime INTEGER NOT NULL" +
                        ")"
                )
                database.execSQL(
                    "INSERT INTO daily_stats_new (date, steps, caloriesBurned, distanceKm, activeMinutes, lastSyncTime) " +
                        "SELECT date, steps, caloriesBurned, distanceKm, activeMinutes, lastSyncTime FROM daily_stats"
                )
                database.execSQL("DROP TABLE daily_stats")
                database.execSQL("ALTER TABLE daily_stats_new RENAME TO daily_stats")

                // user_profile: water/calorie goals and XP dropped
                database.execSQL(
                    "CREATE TABLE user_profile_new (" +
                        "id INTEGER NOT NULL PRIMARY KEY, " +
                        "name TEXT NOT NULL, " +
                        "gender TEXT NOT NULL, " +
                        "weight REAL NOT NULL, " +
                        "dailyStepGoal INTEGER NOT NULL, " +
                        "currentStreak INTEGER NOT NULL, " +
                        "longestStreak INTEGER NOT NULL" +
                        ")"
                )
                database.execSQL(
                    "INSERT INTO user_profile_new (id, name, gender, weight, dailyStepGoal, currentStreak, longestStreak) " +
                        "SELECT id, name, gender, weight, dailyStepGoal, currentStreak, longestStreak FROM user_profile"
                )
                database.execSQL("DROP TABLE user_profile")
                database.execSQL("ALTER TABLE user_profile_new RENAME TO user_profile")

                // Pantry: keep only the foods that still exist in the shop
                database.execSQL(
                    "DELETE FROM inventory WHERE foodItemId NOT IN ('dry_food', 'canned_food', 'tuna', 'premium_feast')"
                )
            }
        }

        val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(database: SupportSQLiteDatabase) {
                // economy_events entity declares no indices; drop legacy ones from MIGRATION_11_12 so every upgrade path converges
                database.execSQL("DROP INDEX IF EXISTS index_economy_events_date")
                database.execSQL("DROP INDEX IF EXISTS index_economy_events_source")
                database.execSQL("DROP INDEX IF EXISTS index_economy_events_timestamp")
                // Column defaults here must match the @ColumnInfo(defaultValue) values in CatEntity
                database.execSQL("ALTER TABLE cat_state ADD COLUMN playTokens INTEGER NOT NULL DEFAULT 0")
                // welcome gift: existing players start Faz B with the same 3 tokens as new installs
                database.execSQL("UPDATE cat_state SET playTokens = 3")
                database.execSQL("ALTER TABLE cat_state ADD COLUMN equippedHatId TEXT")
                database.execSQL("ALTER TABLE cat_state ADD COLUMN equippedCollarId TEXT")
                database.execSQL("ALTER TABLE cat_state ADD COLUMN equippedSceneId TEXT NOT NULL DEFAULT 'scene_cushion'")

                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS walk_sessions (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "date TEXT NOT NULL, " +
                        "startTime INTEGER NOT NULL, " +
                        "endTime INTEGER NOT NULL, " +
                        "durationSec INTEGER NOT NULL, " +
                        "targetDurationMin INTEGER NOT NULL, " +
                        "steps INTEGER NOT NULL, " +
                        "distanceKm REAL NOT NULL, " +
                        "calories INTEGER NOT NULL, " +
                        "avgCadence INTEGER NOT NULL, " +
                        "briskSeconds INTEGER NOT NULL, " +
                        "coinsEarned INTEGER NOT NULL, " +
                        "tokensEarned INTEGER NOT NULL" +
                        ")"
                )

                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS unlocked_items (" +
                        "itemId TEXT NOT NULL PRIMARY KEY, " +
                        "category TEXT NOT NULL, " +
                        "unlockedAt INTEGER NOT NULL, " +
                        "count INTEGER NOT NULL" +
                        ")"
                )
            }
        }

        val MIGRATION_17_18 = object : Migration(17, 18) {
            override fun migrate(database: SupportSQLiteDatabase) {
                // Remove unused equippedCollarId column from cat_state
                database.execSQL(
                    "CREATE TABLE cat_state_new (" +
                        "id INTEGER NOT NULL PRIMARY KEY, " +
                        "name TEXT NOT NULL, " +
                        "hunger INTEGER NOT NULL, " +
                        "mood INTEGER NOT NULL, " +
                        "coins INTEGER NOT NULL, " +
                        "lastUpdated INTEGER NOT NULL, " +
                        "lastInteractionTime INTEGER NOT NULL, " +
                        "playTokens INTEGER NOT NULL DEFAULT 0, " +
                        "equippedHatId TEXT, " +
                        "equippedSceneId TEXT NOT NULL DEFAULT 'scene_cushion'" +
                        ")"
                )
                database.execSQL(
                    "INSERT INTO cat_state_new (" +
                        "id, name, hunger, mood, coins, lastUpdated, lastInteractionTime, " +
                        "playTokens, equippedHatId, equippedSceneId" +
                        ") SELECT id, name, hunger, mood, coins, lastUpdated, lastInteractionTime, " +
                        "playTokens, equippedHatId, equippedSceneId FROM cat_state"
                )
                database.execSQL("DROP TABLE cat_state")
                database.execSQL("ALTER TABLE cat_state_new RENAME TO cat_state")

                // Persist per-day stepGoal snapshot so raising the goal doesn't erase past wins
                database.execSQL("ALTER TABLE daily_stats ADD COLUMN stepGoal INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_18_19 = object : Migration(18, 19) {
            override fun migrate(database: SupportSQLiteDatabase) {
                // Body weight is no longer collected; rebuild user_profile without it (DROP COLUMN needs API 34+).
                database.execSQL(
                    "CREATE TABLE user_profile_new (" +
                        "id INTEGER NOT NULL PRIMARY KEY, " +
                        "name TEXT NOT NULL, " +
                        "gender TEXT NOT NULL, " +
                        "dailyStepGoal INTEGER NOT NULL, " +
                        "currentStreak INTEGER NOT NULL, " +
                        "longestStreak INTEGER NOT NULL" +
                        ")"
                )
                database.execSQL(
                    "INSERT INTO user_profile_new (id, name, gender, dailyStepGoal, currentStreak, longestStreak) " +
                        "SELECT id, name, gender, dailyStepGoal, currentStreak, longestStreak FROM user_profile"
                )
                database.execSQL("DROP TABLE user_profile")
                database.execSQL("ALTER TABLE user_profile_new RENAME TO user_profile")
            }
        }

        private fun normalizeCatInteractions(database: SupportSQLiteDatabase) {
            ensureCatRow(database)
            database.execSQL("DROP TABLE IF EXISTS cat_interactions_new")
            database.execSQL(
                "CREATE TABLE cat_interactions_new (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "catId INTEGER NOT NULL, " +
                    "date TEXT NOT NULL, " +
                    "type TEXT NOT NULL, " +
                    "foodItemId TEXT, " +
                    "timestamp INTEGER NOT NULL, " +
                    "details TEXT, " +
                    "FOREIGN KEY(catId) REFERENCES cat_state(id) ON DELETE CASCADE" +
                ")"
            )

            if (tableExists(database, "cat_interactions")) {
                database.execSQL(
                    "INSERT INTO cat_interactions_new (id, catId, date, type, foodItemId, timestamp, details) " +
                        "SELECT id, 1, date, type, foodItemId, timestamp, details FROM cat_interactions"
                )
                database.execSQL("DROP TABLE cat_interactions")
            }

            database.execSQL("ALTER TABLE cat_interactions_new RENAME TO cat_interactions")
            database.execSQL("CREATE INDEX IF NOT EXISTS index_cat_interactions_date ON cat_interactions(date)")
            database.execSQL("CREATE INDEX IF NOT EXISTS index_cat_interactions_type ON cat_interactions(type)")
            database.execSQL("DROP INDEX IF EXISTS index_cat_interactions_catId")
        }

        private fun ensureCatRow(database: SupportSQLiteDatabase) {
            val now = System.currentTimeMillis()
            database.execSQL(
                "INSERT OR IGNORE INTO cat_state (" +
                    "id, name, hunger, happiness, energy, xp, level, foodPoints, coins, " +
                    "isSleeping, sleepEndTime, lastUpdated, lastInteractionTime" +
                    ") VALUES (1, 'Mochi', 50, 50, 50, 0, 1, 30, 0, 0, 0, $now, $now)"
            )
        }

        private fun tableExists(database: SupportSQLiteDatabase, tableName: String): Boolean {
            database.query(
                "SELECT name FROM sqlite_master WHERE type = 'table' AND name = ?",
                arrayOf(tableName)
            ).use { cursor ->
                return cursor.moveToFirst()
            }
        }
    }
}
