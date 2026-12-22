package com.arpit.studytracker.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Room migrations. The SQL statement lists are kept as plain constants
 * so unit tests can execute the exact same statements against a real
 * v1-schema SQLite database and verify data preservation.
 */
object Migrations {

    /**
     * v1 → v2 (v1.2): additive only.
     * - topics gains nullable confidence + completedDate columns
     *   (existing rows keep NULL: not rated / completion date unknown).
     * - new planner_items table (topic link ON DELETE SET NULL so
     *   deleting a topic keeps the plan text).
     * - new mcq_activity table (per-day MCQ count changes).
     */
    val SQL_1_2: List<String> = listOf(
        "ALTER TABLE topics ADD COLUMN confidence TEXT",
        "ALTER TABLE topics ADD COLUMN completedDate TEXT",
        "CREATE TABLE IF NOT EXISTS planner_items (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
            "date TEXT NOT NULL, " +
            "topicId INTEGER, " +
            "title TEXT NOT NULL, " +
            "done INTEGER NOT NULL, " +
            "sortOrder INTEGER NOT NULL, " +
            "createdAt INTEGER NOT NULL, " +
            "FOREIGN KEY(topicId) REFERENCES topics(id) " +
            "ON UPDATE NO ACTION ON DELETE SET NULL)",
        "CREATE INDEX IF NOT EXISTS index_planner_items_topicId " +
            "ON planner_items (topicId)",
        "CREATE INDEX IF NOT EXISTS index_planner_items_date " +
            "ON planner_items (date)",
        "CREATE TABLE IF NOT EXISTS mcq_activity (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
            "date TEXT NOT NULL, " +
            "topicId INTEGER NOT NULL, " +
            "deltaAttempted INTEGER NOT NULL, " +
            "deltaCorrect INTEGER NOT NULL, " +
            "createdAt INTEGER NOT NULL, " +
            "FOREIGN KEY(topicId) REFERENCES topics(id) " +
            "ON UPDATE NO ACTION ON DELETE CASCADE)",
        "CREATE INDEX IF NOT EXISTS index_mcq_activity_topicId " +
            "ON mcq_activity (topicId)",
        "CREATE INDEX IF NOT EXISTS index_mcq_activity_date " +
            "ON mcq_activity (date)"
    )

    val MIGRATION_1_2: Migration = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            SQL_1_2.forEach { db.execSQL(it) }
        }
    }
}
