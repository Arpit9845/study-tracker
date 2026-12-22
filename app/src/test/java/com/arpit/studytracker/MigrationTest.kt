package com.arpit.studytracker

import com.arpit.studytracker.data.Migrations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.sql.Connection
import java.sql.DriverManager

/**
 * Migration 1 -> 2 against a real SQLite database (JDBC): builds the exact
 * v1 schema Room generated for v1/v1.1, fills it with sample data like
 * Arpit's, runs the same SQL the Room migration runs, and checks that every
 * row survives and the new schema is exactly what Room v2 expects.
 */
class MigrationTest {

    private fun openDb(): Connection {
        Class.forName("org.sqlite.JDBC")
        val connection = DriverManager.getConnection("jdbc:sqlite::memory:")
        connection.createStatement().use { it.execute("PRAGMA foreign_keys=ON") }
        return connection
    }

    private fun createV1Schema(connection: Connection) {
        // Exact DDL Room generated for database version 1 (v1.0/v1.1).
        val ddl = listOf(
            "CREATE TABLE IF NOT EXISTS `subjects` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `colorArgb` INTEGER NOT NULL, `iconKey` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)",
            "CREATE TABLE IF NOT EXISTS `topics` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `subjectId` INTEGER NOT NULL, `parentTopicId` INTEGER, `name` TEXT NOT NULL, `status` TEXT NOT NULL, `videoStatus` TEXT NOT NULL, `theoryRead` INTEGER NOT NULL, `mcqsAttempted` INTEGER NOT NULL, `mcqCount` INTEGER NOT NULL, `mcqCorrect` INTEGER NOT NULL, `testCompleted` INTEGER NOT NULL, `testScore` REAL, `testMaxScore` REAL, `lastStudiedDate` TEXT NOT NULL, `notes` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, FOREIGN KEY(`subjectId`) REFERENCES `subjects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE INDEX IF NOT EXISTS `index_topics_subjectId` ON `topics` (`subjectId`)",
            "CREATE INDEX IF NOT EXISTS `index_topics_parentTopicId` ON `topics` (`parentTopicId`)",
            "CREATE TABLE IF NOT EXISTS `study_sessions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `topicId` INTEGER NOT NULL, `startEpochMs` INTEGER NOT NULL, `endEpochMs` INTEGER NOT NULL, `durationMs` INTEGER NOT NULL, `date` TEXT NOT NULL, `source` TEXT NOT NULL, FOREIGN KEY(`topicId`) REFERENCES `topics`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE INDEX IF NOT EXISTS `index_study_sessions_topicId` ON `study_sessions` (`topicId`)",
            "CREATE TABLE IF NOT EXISTS `revisions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `topicId` INTEGER NOT NULL, `dueDate` TEXT NOT NULL, `completed` INTEGER NOT NULL, `completedDate` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, FOREIGN KEY(`topicId`) REFERENCES `topics`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE INDEX IF NOT EXISTS `index_revisions_topicId` ON `revisions` (`topicId`)",
            "CREATE TABLE IF NOT EXISTS `timer_state` (`id` INTEGER NOT NULL, `topicId` INTEGER NOT NULL, `subjectId` INTEGER NOT NULL, `isRunning` INTEGER NOT NULL, `isActive` INTEGER NOT NULL, `resumedAtEpochMs` INTEGER NOT NULL, `accumulatedMs` INTEGER NOT NULL, `sessionStartEpochMs` INTEGER NOT NULL, PRIMARY KEY(`id`))"
        )
        connection.createStatement().use { statement ->
            ddl.forEach { statement.execute(it) }
        }
    }

    private fun insertV1SampleData(connection: Connection) {
        connection.createStatement().use { s ->
            s.execute("INSERT INTO subjects (id, name, colorArgb, iconKey, createdAt) VALUES (1, 'Medicine', 4282234629, 'medical', 100)")
            s.execute("INSERT INTO subjects (id, name, colorArgb, iconKey, createdAt) VALUES (2, 'Anaesthesia', 4283215696, 'bolt', 101)")
            s.execute(
                "INSERT INTO topics (id, subjectId, parentTopicId, name, status, videoStatus, theoryRead, " +
                    "mcqsAttempted, mcqCount, mcqCorrect, testCompleted, testScore, testMaxScore, " +
                    "lastStudiedDate, notes, createdAt) VALUES " +
                    "(10, 1, NULL, 'Heart Failure', 'Completed', 'Watched', 1, 1, 20, 15, 1, 42.0, 50.0, '2026-12-20', 'Diuretics first', 200)"
            )
            s.execute(
                "INSERT INTO topics (id, subjectId, parentTopicId, name, status, videoStatus, theoryRead, " +
                    "mcqsAttempted, mcqCount, mcqCorrect, testCompleted, testScore, testMaxScore, " +
                    "lastStudiedDate, notes, createdAt) VALUES " +
                    "(11, 1, 10, 'Diuretics', 'In Progress', 'Not started', 0, 0, 0, 0, 0, NULL, NULL, '', '', 201)"
            )
            s.execute(
                "INSERT INTO topics (id, subjectId, parentTopicId, name, status, videoStatus, theoryRead, " +
                    "mcqsAttempted, mcqCount, mcqCorrect, testCompleted, testScore, testMaxScore, " +
                    "lastStudiedDate, notes, createdAt) VALUES " +
                    "(12, 2, NULL, 'boka', 'Not Started', 'Not started', 0, 0, 0, 0, 0, NULL, NULL, '', '', 202)"
            )
            s.execute("INSERT INTO study_sessions (id, topicId, startEpochMs, endEpochMs, durationMs, date, source) VALUES (100, 12, 1000, 121000, 120000, '2026-12-21', 'Pomodoro')")
            s.execute("INSERT INTO study_sessions (id, topicId, startEpochMs, endEpochMs, durationMs, date, source) VALUES (101, 10, 2000, 3602000, 3600000, '2026-12-20', 'Timer')")
            s.execute("INSERT INTO revisions (id, topicId, dueDate, completed, completedDate, createdAt) VALUES (1000, 10, '2026-12-21', 0, '', 300)")
            s.execute("INSERT INTO timer_state (id, topicId, subjectId, isRunning, isActive, resumedAtEpochMs, accumulatedMs, sessionStartEpochMs) VALUES (1, 0, 0, 0, 0, 0, 0, 0)")
        }
    }

    private fun count(connection: Connection, sql: String): Int {
        connection.createStatement().use { s ->
            s.executeQuery(sql).use { rs ->
                assertTrue(rs.next())
                return rs.getInt(1)
            }
        }
    }

    private fun columns(connection: Connection, table: String): List<String> {
        val names = mutableListOf<String>()
        connection.createStatement().use { s ->
            s.executeQuery("PRAGMA table_info($table)").use { rs ->
                while (rs.next()) names.add(rs.getString(2))
            }
        }
        return names
    }

    @Test
    fun migration1to2_preservesAllDataAndAddsSchema() {
        val connection = openDb()
        createV1Schema(connection)
        insertV1SampleData(connection)

        connection.createStatement().use { s ->
            Migrations.SQL_1_2.forEach { s.execute(it) }
        }

        // Every v1 row survives.
        assertEquals(2, count(connection, "SELECT COUNT(*) FROM subjects"))
        assertEquals(3, count(connection, "SELECT COUNT(*) FROM topics"))
        assertEquals(2, count(connection, "SELECT COUNT(*) FROM study_sessions"))
        assertEquals(1, count(connection, "SELECT COUNT(*) FROM revisions"))
        assertEquals(1, count(connection, "SELECT COUNT(*) FROM timer_state"))

        // Values intact, including the completed topic and MCQ counts.
        connection.createStatement().use { s ->
            s.executeQuery("SELECT name, status, mcqCount, mcqCorrect, confidence, completedDate FROM topics WHERE id = 10").use { rs ->
                assertTrue(rs.next())
                assertEquals("Heart Failure", rs.getString(1))
                assertEquals("Completed", rs.getString(2))
                assertEquals(20, rs.getInt(3))
                assertEquals(15, rs.getInt(4))
                // Pre-v1.2 completed topics keep null confidence/completedDate.
                assertEquals(null, rs.getString(5))
                assertEquals(null, rs.getString(6))
            }
            s.executeQuery("SELECT durationMs, source FROM study_sessions WHERE id = 100").use { rs ->
                assertTrue(rs.next())
                assertEquals(120000, rs.getInt(1))
                assertEquals("Pomodoro", rs.getString(2))
            }
        }

        // New schema present with the exact column sets Room v2 expects.
        assertEquals(
            listOf(
                "id", "subjectId", "parentTopicId", "name", "status", "videoStatus", "theoryRead",
                "mcqsAttempted", "mcqCount", "mcqCorrect", "testCompleted", "testScore", "testMaxScore",
                "lastStudiedDate", "notes", "createdAt", "confidence", "completedDate"
            ),
            columns(connection, "topics")
        )
        assertEquals(
            listOf("id", "date", "topicId", "title", "done", "sortOrder", "createdAt"),
            columns(connection, "planner_items")
        )
        assertEquals(
            listOf("id", "date", "topicId", "deltaAttempted", "deltaCorrect", "createdAt"),
            columns(connection, "mcq_activity")
        )
        assertEquals(0, count(connection, "SELECT COUNT(*) FROM planner_items"))
        assertEquals(0, count(connection, "SELECT COUNT(*) FROM mcq_activity"))

        // New columns accept values; new tables accept rows.
        connection.createStatement().use { s ->
            s.execute("UPDATE topics SET confidence = 'Weak', completedDate = '2026-12-21' WHERE id = 10")
            s.execute("INSERT INTO planner_items (date, topicId, title, done, sortOrder, createdAt) VALUES ('2026-12-22', 11, 'Diuretics', 0, 0, 500)")
            s.execute("INSERT INTO planner_items (date, topicId, title, done, sortOrder, createdAt) VALUES ('2026-12-22', NULL, 'Revise notes', 1, 1, 501)")
            s.execute("INSERT INTO mcq_activity (date, topicId, deltaAttempted, deltaCorrect, createdAt) VALUES ('2026-12-21', 10, 20, 15, 502)")
        }
        assertEquals(2, count(connection, "SELECT COUNT(*) FROM planner_items"))
        assertEquals(1, count(connection, "SELECT COUNT(*) FROM mcq_activity"))

        // Deleting a topic keeps the plan item (SET NULL) but removes MCQ history (CASCADE).
        connection.createStatement().use { s ->
            s.execute("DELETE FROM topics WHERE id = 10")
            s.execute("DELETE FROM topics WHERE id = 11")
        }
        assertEquals(2, count(connection, "SELECT COUNT(*) FROM planner_items"))
        assertEquals(2, count(connection, "SELECT COUNT(*) FROM planner_items WHERE topicId IS NULL"))
        assertEquals(0, count(connection, "SELECT COUNT(*) FROM mcq_activity"))
        assertEquals(1, count(connection, "SELECT COUNT(*) FROM topics"))

        connection.close()
    }

    @Test
    fun migration_isRegisteredFor1to2() {
        assertEquals(1, Migrations.MIGRATION_1_2.startVersion)
        assertEquals(2, Migrations.MIGRATION_1_2.endVersion)
    }
}
