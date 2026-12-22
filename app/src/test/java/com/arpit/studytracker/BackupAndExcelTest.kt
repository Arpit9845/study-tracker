package com.arpit.studytracker

import com.arpit.studytracker.data.Revision
import com.arpit.studytracker.data.StudySession
import com.arpit.studytracker.data.Subject
import com.arpit.studytracker.data.Topic
import com.arpit.studytracker.data.TopicStatus
import com.arpit.studytracker.util.BackupJson
import com.arpit.studytracker.util.XlsxStudy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.util.zip.ZipInputStream

class BackupAndExcelTest {

    private fun sampleData(): BackupJson.BackupData {
        val subjects = listOf(
            Subject(id = 1, name = "Medicine", colorArgb = 0xFF42A5F5, iconKey = "medical", createdAt = 100),
            Subject(id = 2, name = "Surgery", colorArgb = 0xFF66BB6A, iconKey = "bolt", createdAt = 101)
        )
        val topics = listOf(
            Topic(
                id = 10, subjectId = 1, name = "Congestive Heart Failure",
                status = TopicStatus.COMPLETED, videoStatus = "Watched", theoryRead = true,
                mcqsAttempted = true, mcqCount = 20, mcqCorrect = 15,
                testCompleted = true, testScore = 42.0, testMaxScore = 50.0,
                lastStudiedDate = "2026-12-20", notes = "Note with \"quotes\" and\nnewline", createdAt = 200
            ),
            Topic(id = 11, subjectId = 1, parentTopicId = 10, name = "Diuretics", createdAt = 201),
            Topic(id = 12, subjectId = 2, name = "Hernia", createdAt = 202)
        )
        val sessions = listOf(
            StudySession(id = 100, topicId = 10, startEpochMs = 1000, endEpochMs = 3601000, durationMs = 3600000, date = "2026-12-20", source = "Timer")
        )
        val revisions = listOf(
            Revision(id = 1000, topicId = 10, dueDate = "2026-12-21", createdAt = 300),
            Revision(id = 1001, topicId = 10, dueDate = "2026-12-23", completed = true, completedDate = "2026-12-23", createdAt = 301)
        )
        return BackupJson.BackupData(
            subjects, topics, sessions, revisions,
            themeMode = "Dark", spacedIntervals = "1,3,7", notificationsEnabled = false
        )
    }

    @Test
    fun backupRoundTrip_preservesEverything() {
        val data = sampleData()
        val json = BackupJson.encode(data, "2026-12-21")
        val parsed = BackupJson.parse(json)
        assertTrue(parsed.error ?: "", parsed.isValid)
        val restored = parsed.data!!
        assertEquals(data.subjects, restored.subjects)
        assertEquals(data.topics, restored.topics)
        assertEquals(data.sessions, restored.sessions)
        assertEquals(data.revisions, restored.revisions)
        assertEquals("Dark", restored.themeMode)
        assertEquals("1,3,7", restored.spacedIntervals)
        assertFalse(restored.notificationsEnabled)
    }

    @Test
    fun backupRoundTrip_countsMatch() {
        val data = sampleData()
        val restored = BackupJson.parse(BackupJson.encode(data, "2026-12-21")).data!!
        assertEquals(2, restored.subjects.size)
        assertEquals(3, restored.topics.size)
        assertEquals(1, restored.sessions.size)
        assertEquals(2, restored.revisions.size)
    }

    @Test
    fun v1LiteralBackup_parsesInV11() {
        // A backup file exactly as v1.0 wrote it (format version 1).
        // v1.1 must restore it cleanly: no schema or format change.
        val v1Json = """
        {
          "format": "arpit-studytracker-backup",
          "version": 1,
          "exportedAt": "2026-12-21",
          "settings": {"themeMode": "Dark", "spacedIntervals": "1,3,7,15,30", "notificationsEnabled": true},
          "subjects": [{"id":1,"name":"Medicine","colorArgb":4282234629,"iconKey":"medical","createdAt":100}],
          "topics": [{"id":10,"subjectId":1,"parentTopicId":null,"name":"Heart Failure","status":"Completed","videoStatus":"Watched","theoryRead":true,"mcqsAttempted":true,"mcqCount":20,"mcqCorrect":15,"testCompleted":true,"testScore":42.0,"testMaxScore":50.0,"lastStudiedDate":"2026-12-20","notes":"Diuretics first","createdAt":200}],
          "sessions": [{"id":100,"topicId":10,"startEpochMs":1000,"endEpochMs":3601000,"durationMs":3600000,"date":"2026-12-20","source":"Timer"}],
          "revisions": [{"id":1000,"topicId":10,"dueDate":"2026-12-21","completed":false,"completedDate":"","createdAt":300}]
        }
        """.trimIndent()
        val result = BackupJson.parse(v1Json)
        assertTrue(result.error ?: "", result.isValid)
        val data = result.data!!
        assertEquals(1, data.subjects.size)
        assertEquals("Medicine", data.subjects.first().name)
        assertEquals(1, data.topics.size)
        assertEquals(20, data.topics.first().mcqCount)
        assertTrue(data.topics.first().mcqsAttempted)
        assertEquals(1, data.sessions.size)
        assertEquals(1, data.revisions.size)
        assertEquals("Dark", data.themeMode)
        assertTrue(data.notificationsEnabled)
    }

    @Test
    fun workbook_mcqTotalsExcludeToggleOffTopics() {
        val data = sampleData()
        // Surgery topic with the MCQ toggle OFF but counts stored.
        val topics = data.topics + Topic(
            id = 13, subjectId = 2, name = "Appendicitis",
            mcqsAttempted = false, mcqCount = 50, mcqCorrect = 40, createdAt = 203
        )
        val bytes = XlsxStudy.buildWorkbook(
            data.subjects, topics, data.sessions, data.revisions,
            LocalDate.of(2026, 12, 21)
        )
        val parts = mutableMapOf<String, String>()
        ZipInputStream(bytes.inputStream()).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                parts[entry.name] = zip.readBytes().toString(Charsets.UTF_8)
                entry = zip.nextEntry
            }
        }
        val summary = parts.getValue("xl/worksheets/sheet1.xml")
        // Row 3 = Medicine, row 4 = Surgery, row 5 = TOTAL; column F = MCQs.
        // Surgery's toggle-off 50 must be excluded: F4 = 0, TOTAL F5 = 20 (not 70).
        assertTrue(summary.contains("""r="F4" s="4"><v>0</v>"""))
        assertTrue(summary.contains("""r="F5" s="7"><v>20</v>"""))
        assertFalse(summary.contains("""r="F5" s="7"><v>70</v>"""))
        // The Surgery sheet row for the toggle-off topic shows 0 MCQs.
        val surgerySheet = parts.getValue("xl/worksheets/sheet3.xml")
        assertTrue(surgerySheet.contains("Appendicitis"))
    }

    @Test
    fun backupParse_rejectsGarbage() {
        val result = BackupJson.parse("this is not json {{{")
        assertFalse(result.isValid)
        assertNull(result.data)
        assertNotNull(result.error)
    }

    @Test
    fun backupParse_rejectsWrongFormat() {
        val result = BackupJson.parse("""{"format":"something-else","subjects":[]}""")
        assertFalse(result.isValid)
    }

    @Test
    fun backupParse_rejectsOrphanTopic() {
        val json = BackupJson.encode(
            sampleData().copy(topics = listOf(Topic(id = 99, subjectId = 777, name = "Orphan"))),
            "2026-12-21"
        )
        val result = BackupJson.parse(json)
        assertFalse(result.isValid)
    }

    @Test
    fun backupParse_truncatedFileRejected() {
        val json = BackupJson.encode(sampleData(), "2026-12-21")
        val result = BackupJson.parse(json.substring(0, json.length / 2))
        assertFalse(result.isValid)
    }

    @Test
    fun sheetNameSanitization_removesInvalidChars() {
        val used = mutableSetOf<String>()
        assertEquals("Obstetrics & Gynaecology", XlsxStudy.sanitizeSheetName("Obstetrics & Gynaecology", used))
        assertEquals("A B C", XlsxStudy.sanitizeSheetName("A/B:C", used))
    }

    @Test
    fun sheetNameSanitization_truncatesTo31() {
        val used = mutableSetOf<String>()
        val long = "A very long subject name that goes beyond thirty one characters"
        val result = XlsxStudy.sanitizeSheetName(long, used)
        assertTrue(result.length <= 31)
    }

    @Test
    fun sheetNameSanitization_makesUnique() {
        val used = mutableSetOf<String>()
        val first = XlsxStudy.sanitizeSheetName("Medicine", used)
        val second = XlsxStudy.sanitizeSheetName("Medicine", used)
        assertEquals("Medicine", first)
        assertTrue(second != first)
        assertTrue(second.length <= 31)
    }

    @Test
    fun sheetNameSanitization_emptyFallsBack() {
        val used = mutableSetOf<String>()
        assertEquals("Subject", XlsxStudy.sanitizeSheetName("///", used))
    }

    @Test
    fun excelSerial_knownDate() {
        // 2026-12-21 serial: days since 1899-12-30.
        val expected = java.time.temporal.ChronoUnit.DAYS.between(
            LocalDate.of(1899, 12, 30), LocalDate.of(2026, 12, 21)
        )
        assertEquals(expected, XlsxStudy.excelSerial(LocalDate.of(2026, 12, 21)))
        assertEquals(46377L, expected)
    }

    @Test
    fun colLetter() {
        assertEquals("A", XlsxStudy.colLetter(0))
        assertEquals("Z", XlsxStudy.colLetter(25))
        assertEquals("AA", XlsxStudy.colLetter(26))
        assertEquals("AB", XlsxStudy.colLetter(27))
    }

    @Test
    fun workbook_hasExpectedSheetsAndParts() {
        val data = sampleData()
        val bytes = XlsxStudy.buildWorkbook(
            data.subjects, data.topics, data.sessions, data.revisions,
            LocalDate.of(2026, 12, 21)
        )
        val parts = mutableMapOf<String, String>()
        ZipInputStream(bytes.inputStream()).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                parts[entry.name] = zip.readBytes().toString(Charsets.UTF_8)
                entry = zip.nextEntry
            }
        }
        // Summary + 2 subjects + Sessions + Revisions + Planner = 6 sheets.
        assertTrue(parts.containsKey("xl/workbook.xml"))
        assertTrue(parts.containsKey("xl/worksheets/sheet6.xml"))
        val workbook = parts.getValue("xl/workbook.xml")
        assertTrue(workbook.contains("Summary"))
        assertTrue(workbook.contains("Medicine"))
        assertTrue(workbook.contains("Surgery"))
        assertTrue(workbook.contains("Study Sessions"))
        assertTrue(workbook.contains("Revisions"))
        assertTrue(workbook.contains("Planner"))
        val summary = parts.getValue("xl/worksheets/sheet1.xml")
        assertTrue(summary.contains("TOTAL"))
        assertTrue(summary.contains("Medicine"))
        assertTrue(summary.contains("Today · Overall"))
        assertTrue(summary.contains("This week · Overall"))
        val medicineSheet = parts.getValue("xl/worksheets/sheet2.xml")
        assertTrue(medicineSheet.contains("Congestive Heart Failure"))
        assertTrue(medicineSheet.contains("Diuretics"))
        assertTrue(medicineSheet.contains("Confidence"))
    }

    @Test
    fun workbook_emptyDataStillValid() {
        val bytes = XlsxStudy.buildWorkbook(
            emptyList(), emptyList(), emptyList(), emptyList(), LocalDate.of(2026, 12, 21)
        )
        assertTrue(bytes.isNotEmpty())
        val names = mutableListOf<String>()
        ZipInputStream(bytes.inputStream()).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                names.add(entry.name)
                entry = zip.nextEntry
            }
        }
        assertTrue(names.contains("xl/worksheets/sheet1.xml"))
        assertTrue(names.contains("xl/worksheets/sheet3.xml")) // Summary, Sessions, Revisions
    }
}
