package com.arpit.studytracker

import com.arpit.studytracker.data.McqActivity
import com.arpit.studytracker.data.PlannerItem
import com.arpit.studytracker.util.PomodoroPhase
import com.arpit.studytracker.util.PomodoroState
import com.arpit.studytracker.data.Revision
import com.arpit.studytracker.data.StudySession
import com.arpit.studytracker.data.StudyTargets
import com.arpit.studytracker.data.Subject
import com.arpit.studytracker.data.TimerState
import com.arpit.studytracker.data.Topic
import com.arpit.studytracker.data.TopicStatus
import com.arpit.studytracker.util.BackupJson
import com.arpit.studytracker.util.TimerNotificationLogic
import com.arpit.studytracker.util.XlsxStudy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.util.zip.ZipInputStream

class BackupV2Test {

    private fun v2SampleData(): BackupJson.BackupData {
        val subjects = listOf(
            Subject(id = 1, name = "Medicine", colorArgb = 0xFF42A5F5, iconKey = "medical", createdAt = 100)
        )
        val topics = listOf(
            Topic(
                id = 10, subjectId = 1, name = "Heart Failure",
                status = TopicStatus.COMPLETED, mcqsAttempted = true, mcqCount = 20, mcqCorrect = 15,
                confidence = "Weak", completedDate = "2026-12-20",
                lastStudiedDate = "2026-12-20", createdAt = 200
            ),
            Topic(
                id = 11, subjectId = 1, name = "Diuretics",
                confidence = "Strong", createdAt = 201
            )
        )
        val sessions = listOf(
            StudySession(id = 100, topicId = 10, startEpochMs = 1000, endEpochMs = 3601000, durationMs = 3600000, date = "2026-12-20", source = "Timer")
        )
        val revisions = listOf(Revision(id = 1000, topicId = 10, dueDate = "2026-12-21", createdAt = 300))
        val planner = listOf(
            PlannerItem(id = 5, date = "2026-12-22", topicId = 11, title = "Diuretics", done = false, sortOrder = 0, createdAt = 400),
            PlannerItem(id = 6, date = "2026-12-22", topicId = null, title = "Revise notes", done = true, sortOrder = 1, createdAt = 401)
        )
        val mcqActivity = listOf(
            McqActivity(id = 7, date = "2026-12-20", topicId = 10, deltaAttempted = 20, deltaCorrect = 15, createdAt = 500),
            McqActivity(id = 8, date = "2026-12-21", topicId = 10, deltaAttempted = -2, deltaCorrect = -1, createdAt = 501)
        )
        return BackupJson.BackupData(
            subjects, topics, sessions, revisions,
            themeMode = "Dark", spacedIntervals = "1,3,7", notificationsEnabled = true,
            plannerItems = planner, mcqActivity = mcqActivity,
            targets = StudyTargets(
                dailyStudyMinutes = 180, dailyMcqs = 80, dailyTopics = 3,
                weeklyStudyMinutes = 1000, weeklyMcqs = 400, weeklyTopics = 20
            )
        )
    }

    @Test
    fun backupV2_roundTripPreservesNewFields() {
        val data = v2SampleData()
        val json = BackupJson.encode(data, "2026-12-21")
        assertTrue(json.contains("\"version\": 2"))
        val parsed = BackupJson.parse(json)
        assertTrue(parsed.error ?: "", parsed.isValid)
        val restored = parsed.data!!
        assertEquals(data.topics, restored.topics)
        assertEquals("Weak", restored.topics.first { it.id == 10L }.confidence)
        assertEquals("2026-12-20", restored.topics.first { it.id == 10L }.completedDate)
        assertEquals(data.plannerItems, restored.plannerItems)
        assertEquals(data.mcqActivity, restored.mcqActivity)
        assertEquals(data.targets, restored.targets)
        assertEquals(data.subjects, restored.subjects)
        assertEquals(data.sessions, restored.sessions)
        assertEquals(data.revisions, restored.revisions)
    }

    @Test
    fun v1FormatBackup_defaultsNewFieldsCleanly() {
        // A backup exactly as v1.0/v1.1 wrote it (format version 1, no new fields).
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
        assertEquals(1, data.topics.size)
        assertNull(data.topics.first().confidence)
        assertNull(data.topics.first().completedDate)
        assertTrue(data.plannerItems.isEmpty())
        assertTrue(data.mcqActivity.isEmpty())
        assertEquals(StudyTargets(), data.targets)
    }

    @Test
    fun v2Backup_invalidConfidenceBecomesNotRated() {
        val json = BackupJson.encode(v2SampleData(), "2026-12-21")
            .replace("\"confidence\":\"Weak\"", "\"confidence\":\"Bogus\"")
        val parsed = BackupJson.parse(json)
        assertTrue(parsed.error ?: "", parsed.isValid)
        assertNull(parsed.data!!.topics.first { it.id == 10L }.confidence)
        assertEquals("Strong", parsed.data!!.topics.first { it.id == 11L }.confidence)
    }

    @Test
    fun v2Backup_plannerItemWithMissingTopicKeepsText() {
        val json = BackupJson.encode(v2SampleData(), "2026-12-21")
            .replace("\"topicId\":11", "\"topicId\":999")
        val parsed = BackupJson.parse(json)
        assertTrue(parsed.error ?: "", parsed.isValid)
        val item = parsed.data!!.plannerItems.first { it.id == 5L }
        assertNull(item.topicId)
        assertEquals("Diuretics", item.title)
    }

    @Test
    fun v2Backup_mcqActivityWithMissingTopicIsDamaged() {
        val json = BackupJson.encode(v2SampleData(), "2026-12-21")
        val edited = json.replace(
            "{\"id\":7,\"date\":\"2026-12-20\",\"topicId\":10,",
            "{\"id\":7,\"date\":\"2026-12-20\",\"topicId\":999,"
        )
        assertTrue(edited != json)
        val parsed = BackupJson.parse(edited)
        assertFalse(parsed.isValid)
    }

    @Test
    fun workbook_hasPlannerSheetConfidenceAndTargetRows() {
        val data = v2SampleData()
        val bytes = XlsxStudy.buildWorkbook(
            data.subjects, data.topics, data.sessions, data.revisions,
            LocalDate.of(2026, 12, 21),
            plannerItems = data.plannerItems,
            mcqActivity = data.mcqActivity,
            targets = data.targets
        )
        val parts = mutableMapOf<String, String>()
        ZipInputStream(bytes.inputStream()).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                parts[entry.name] = zip.readBytes().toString(Charsets.UTF_8)
                entry = zip.nextEntry
            }
        }
        val workbook = parts.getValue("xl/workbook.xml")
        assertTrue(workbook.contains("Planner"))
        // Summary + 1 subject + Sessions + Revisions + Planner = 5 sheets.
        assertTrue(parts.containsKey("xl/worksheets/sheet5.xml"))
        val summary = parts.getValue("xl/worksheets/sheet1.xml")
        assertTrue(summary.contains("Today · Study"))
        assertTrue(summary.contains("Today · MCQs"))
        assertTrue(summary.contains("Today · Overall"))
        assertTrue(summary.contains("This week · Overall"))
        val subjectSheet = parts.getValue("xl/worksheets/sheet2.xml")
        assertTrue(subjectSheet.contains("Confidence"))
        assertTrue(subjectSheet.contains("Weak"))
        val plannerSheet = parts.getValue("xl/worksheets/sheet5.xml")
        assertTrue(plannerSheet.contains("Diuretics"))
        assertTrue(plannerSheet.contains("Revise notes"))
        assertTrue(plannerSheet.contains("Medicine"))
    }
}

class TimerNotificationLogicTest {

    private val now = 1_700_000_000_000L

    @Test
    fun normalRunning_chronometerCountsUpFromElapsed() {
        val state = TimerState(
            topicId = 10, subjectId = 1, isRunning = true, isActive = true,
            resumedAtEpochMs = now - 5 * 60_000, accumulatedMs = 10 * 60_000,
            sessionStartEpochMs = now - 15 * 60_000
        )
        val content = TimerNotificationLogic.forNormalTimer(state, "Heart Failure", "Medicine", now)
        assertTrue(content.isVisible)
        assertEquals(TimerNotificationLogic.Kind.NORMAL, content.kind)
        assertTrue(content.running)
        assertFalse(content.countDown)
        // Elapsed = 15 minutes, so the chronometer base is now - 15 min.
        assertEquals(now - 15 * 60_000, content.chronometerBaseEpochMs)
        assertEquals("Heart Failure", content.title)
        assertEquals(
            listOf(TimerNotificationLogic.Action.PAUSE, TimerNotificationLogic.Action.STOP),
            content.actions
        )
    }

    @Test
    fun normalPaused_frozenTextAndResumeAction() {
        val state = TimerState(
            topicId = 10, subjectId = 1, isRunning = false, isActive = true,
            resumedAtEpochMs = 0, accumulatedMs = 25 * 60_000,
            sessionStartEpochMs = now - 40 * 60_000
        )
        val content = TimerNotificationLogic.forNormalTimer(state, "Heart Failure", "Medicine", now)
        assertTrue(content.isVisible)
        assertFalse(content.running)
        assertNull(content.chronometerBaseEpochMs)
        assertTrue(content.text.contains("Paused"))
        assertTrue(content.text.contains("25:00"))
        assertEquals(
            listOf(TimerNotificationLogic.Action.RESUME, TimerNotificationLogic.Action.STOP),
            content.actions
        )
    }

    @Test
    fun normalInactive_noNotification() {
        val content = TimerNotificationLogic.forNormalTimer(TimerState(), "X", "Y", now)
        assertFalse(content.isVisible)
        assertEquals(TimerNotificationLogic.Kind.NONE, content.kind)
        assertTrue(content.actions.isEmpty())
        val nullState = TimerNotificationLogic.forNormalTimer(null, "X", "Y", now)
        assertFalse(nullState.isVisible)
    }

    @Test
    fun pomodoroRunning_chronometerCountsDownToPhaseEnd() {
        val state = PomodoroState(
            topicId = 10, subjectId = 1, isRunning = true, isActive = true,
            phase = PomodoroPhase.FOCUS, cyclesInSet = 1,
            phaseResumedAtEpochMs = now - 60_000, phaseAccumulatedMs = 0,
            phaseStartEpochMs = now - 60_000, focusStartEpochMs = now - 60_000,
            focusMinutes = 25, breakMinutes = 5, longBreakMinutes = 15
        )
        val content = TimerNotificationLogic.forPomodoro(state, "Heart Failure", "Medicine", now)
        assertTrue(content.isVisible)
        assertEquals(TimerNotificationLogic.Kind.POMODORO, content.kind)
        assertTrue(content.running)
        assertTrue(content.countDown)
        // Phase ends 24 minutes from now (25m focus, 1m elapsed).
        assertEquals(now + 24 * 60_000, content.chronometerBaseEpochMs)
        assertTrue(content.title.contains("Focus"))
        assertTrue(content.title.contains("Heart Failure"))
        assertEquals(
            listOf(
                TimerNotificationLogic.Action.PAUSE,
                TimerNotificationLogic.Action.SKIP_PHASE,
                TimerNotificationLogic.Action.STOP
            ),
            content.actions
        )
    }

    @Test
    fun pomodoroPaused_frozenRemainingAndResumeAction() {
        val state = PomodoroState(
            topicId = 10, subjectId = 1, isRunning = false, isActive = true,
            phase = PomodoroPhase.BREAK, cyclesInSet = 1,
            phaseResumedAtEpochMs = 0, phaseAccumulatedMs = 2 * 60_000,
            phaseStartEpochMs = now - 30 * 60_000, focusStartEpochMs = now - 55 * 60_000,
            focusMinutes = 25, breakMinutes = 5, longBreakMinutes = 15
        )
        val content = TimerNotificationLogic.forPomodoro(state, "Heart Failure", "Medicine", now)
        assertTrue(content.isVisible)
        assertFalse(content.running)
        assertNull(content.chronometerBaseEpochMs)
        assertTrue(content.text.contains("Paused"))
        assertTrue(content.text.contains("03:00"))
        assertTrue(content.title.contains("Break"))
        assertEquals(
            listOf(
                TimerNotificationLogic.Action.RESUME,
                TimerNotificationLogic.Action.SKIP_PHASE,
                TimerNotificationLogic.Action.STOP
            ),
            content.actions
        )
    }

    @Test
    fun pomodoroInactive_noNotification() {
        val content = TimerNotificationLogic.forPomodoro(PomodoroState(), "X", "Y", now)
        assertFalse(content.isVisible)
    }

    @Test
    fun current_normalWinsAndNoneWhenIdle() {
        val normal = TimerState(
            topicId = 10, subjectId = 1, isRunning = true, isActive = true,
            resumedAtEpochMs = now, accumulatedMs = 0, sessionStartEpochMs = now
        )
        val pomodoro = PomodoroState(
            topicId = 11, subjectId = 1, isRunning = true, isActive = true,
            phase = PomodoroPhase.FOCUS, phaseResumedAtEpochMs = now,
            phaseAccumulatedMs = 0, phaseStartEpochMs = now, focusStartEpochMs = now,
            focusMinutes = 25, breakMinutes = 5, longBreakMinutes = 15
        )
        val topics = mapOf(10L to "Normal Topic", 11L to "Pomo Topic")
        val subjects = mapOf(1L to "Medicine")
        val both = TimerNotificationLogic.current(
            normal, pomodoro, { topics[it] ?: "" }, { subjects[it] ?: "" }, now
        )
        assertEquals(TimerNotificationLogic.Kind.NORMAL, both.kind)
        assertEquals("Normal Topic", both.title)
        val pomoOnly = TimerNotificationLogic.current(
            TimerState(), pomodoro, { topics[it] ?: "" }, { subjects[it] ?: "" }, now
        )
        assertEquals(TimerNotificationLogic.Kind.POMODORO, pomoOnly.kind)
        assertTrue(pomoOnly.title.contains("Pomo Topic"))
        val idle = TimerNotificationLogic.current(
            TimerState(), PomodoroState(), { "" }, { "" }, now
        )
        assertFalse(idle.isVisible)
    }
}
