package com.arpit.studytracker

import com.arpit.studytracker.data.Confidence
import com.arpit.studytracker.data.McqActivity
import com.arpit.studytracker.data.PlannerItem
import com.arpit.studytracker.data.Revision
import com.arpit.studytracker.data.StudySession
import com.arpit.studytracker.data.StudyTargets
import com.arpit.studytracker.data.Subject
import com.arpit.studytracker.data.Topic
import com.arpit.studytracker.data.TopicStatus
import com.arpit.studytracker.util.AssistantLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AssistantLogicTest {

    private val today: LocalDate = LocalDate.of(2026, 12, 21) // Monday

    private val og = Subject(id = 1, name = "Obstetrics & Gynaecology", colorArgb = 0, iconKey = "heart")
    private val pharma = Subject(id = 2, name = "Pharmacology", colorArgb = 0, iconKey = "medical")
    private val patho = Subject(id = 3, name = "Pathology", colorArgb = 0, iconKey = "donut")

    private fun topic(
        id: Long,
        subjectId: Long,
        name: String,
        status: String = TopicStatus.NOT_STARTED,
        confidence: String? = null,
        mcqAttempted: Boolean = false,
        mcqCount: Int = 0,
        mcqCorrect: Int = 0,
        completedDate: String? = null,
        createdAt: Long = id
    ) = Topic(
        id = id, subjectId = subjectId, name = name, status = status,
        confidence = confidence, mcqsAttempted = mcqAttempted,
        mcqCount = mcqCount, mcqCorrect = mcqCorrect,
        completedDate = completedDate, createdAt = createdAt
    )

    private val fibroid = topic(
        10, 1, "Uterine Fibroid", status = TopicStatus.COMPLETED,
        confidence = Confidence.STRONG, mcqAttempted = true, mcqCount = 20, mcqCorrect = 16,
        completedDate = "2026-12-18"
    )
    private val contraception = topic(
        11, 1, "Contraception", status = TopicStatus.IN_PROGRESS, confidence = Confidence.WEAK
    )
    private val partogram = topic(12, 1, "Partogram")
    private val betaBlockers = topic(
        13, 2, "Beta Blockers", status = TopicStatus.COMPLETED,
        mcqAttempted = true, mcqCount = 10, mcqCorrect = 7, completedDate = "2026-12-20"
    )
    private val anemia = topic(14, 3, "Anemia", confidence = Confidence.WEAK)

    private fun session(id: Long, topicId: Long, date: LocalDate, minutes: Long) = StudySession(
        id = id, topicId = topicId, startEpochMs = 0, endEpochMs = minutes * 60000,
        durationMs = minutes * 60000, date = date.toString()
    )

    private fun data(
        topics: List<Topic> = listOf(fibroid, contraception, partogram, betaBlockers, anemia),
        sessions: List<StudySession> = listOf(
            session(1, 10, today, 45),
            session(2, 11, today.minusDays(1), 30),
            session(3, 13, today.minusDays(2), 60)
        ),
        revisions: List<Revision> = listOf(
            Revision(id = 1, topicId = 10, dueDate = today.toString()),
            Revision(id = 2, topicId = 13, dueDate = today.minusDays(2).toString()),
            Revision(id = 3, topicId = 11, dueDate = today.plusDays(1).toString())
        ),
        planner: List<PlannerItem> = listOf(
            PlannerItem(id = 1, date = today.toString(), topicId = 12, title = "Partogram", sortOrder = 0)
        ),
        timerBusy: String? = null
    ) = AssistantLogic.Data(
        subjects = listOf(og, pharma, patho),
        topics = topics,
        sessions = sessions,
        revisions = revisions,
        plannerItems = planner,
        mcqActivity = listOf(
            McqActivity(id = 1, date = today.toString(), topicId = 10, deltaAttempted = 5, deltaCorrect = 4)
        ),
        targets = StudyTargets(
            dailyStudyMinutes = 120, dailyMcqs = 50, dailyTopics = 2,
            weeklyStudyMinutes = 840, weeklyMcqs = 350, weeklyTopics = 14
        ),
        today = today,
        timerBusyTopicName = timerBusy
    )

    // ---------- Subject matching ----------

    @Test
    fun matchSubject_aliasesAndShortForms() {
        val subjects = listOf(og, pharma, patho)
        assertEquals(og, AssistantLogic.matchSubject("og kitna complete hai", subjects))
        assertEquals(pharma, AssistantLogic.matchSubject("pharma ke weak topics", subjects))
        assertEquals(patho, AssistantLogic.matchSubject("pathology progress", subjects))
        assertEquals(og, AssistantLogic.matchSubject("obstetrics gynaecology", subjects))
    }

    @Test
    fun matchSubject_unknownReturnsNull() {
        assertEquals(null, AssistantLogic.matchSubject("cricket score kya hai", listOf(og, pharma)))
    }

    // ---------- Plan suggestion ----------

    @Test
    fun planSuggestion_hinglish_ordersRevisionsFirstAndSuggestsAdds() {
        val reply = AssistantLogic.answer("Aaj kya padhun?", data())
        assertTrue(reply.text.contains("Uterine Fibroid"))
        assertTrue(reply.text.contains("Revision aaj due hai"))
        // Partogram is already in today's plan -> not suggested again
        assertTrue(12L !in reply.planSuggestionTopicIds)
        // Weak Contraception should be suggested
        assertTrue(11L in reply.planSuggestionTopicIds)
        // Target line uses real numbers: 45m done of 120m
        assertTrue(reply.text.contains("45m"))
    }

    @Test
    fun planSuggestion_english() {
        val reply = AssistantLogic.answer("What should I study today?", data())
        assertTrue(reply.text.contains("mera plan"))
    }

    @Test
    fun planSuggestion_emptyData() {
        val reply = AssistantLogic.answer("aaj kya padhun", data(topics = emptyList(), revisions = emptyList(), planner = emptyList()))
        assertTrue(reply.text.contains("koi topic hi nahi"))
    }

    // ---------- Weak topics ----------

    @Test
    fun weakTopics_listsAllWeak() {
        val reply = AssistantLogic.answer("weak topics batao", data())
        assertTrue(reply.text.contains("Contraception"))
        assertTrue(reply.text.contains("Anemia"))
        assertTrue(reply.text.contains("(2)"))
    }

    @Test
    fun weakTopics_perSubject() {
        val reply = AssistantLogic.answer("OG ke weak topics", data())
        assertTrue(reply.text.contains("Contraception"))
        assertTrue(!reply.text.contains("Anemia"))
    }

    // ---------- Revisions ----------

    @Test
    fun revisions_dueTodayAndOverdue() {
        val reply = AssistantLogic.answer("revisions due", data())
        assertTrue(reply.text.contains("Uterine Fibroid"))
        assertTrue(reply.text.contains("Overdue"))
    }

    @Test
    fun revisions_tomorrow() {
        val reply = AssistantLogic.answer("kal kya revision hai?", data())
        assertTrue(reply.text.contains("Contraception"))
        assertTrue(reply.text.contains("Kal"))
    }

    // ---------- Stats ----------

    @Test
    fun stats_weekMinutesComeFromSessions() {
        val reply = AssistantLogic.answer("is hafte kitna padha?", data())
        // Mon 21 Dec: week = 21..27 Dec, only today's 45m counts
        assertTrue(reply.text.contains("45m"))
        assertTrue(reply.text.contains("Is hafte"))
    }

    @Test
    fun stats_todayMinutes() {
        val reply = AssistantLogic.answer("aaj kitna padha", data())
        assertTrue(reply.text.contains("Aaj ka progress"))
        assertTrue(reply.text.contains("45m"))
    }

    @Test
    fun streak_countsConsecutiveDays() {
        assertEquals(3, AssistantLogic.streakDays(data().sessions, today))
        val reply = AssistantLogic.answer("mera streak kya hai?", data())
        assertTrue(reply.text.contains("3 din"))
    }

    @Test
    fun streak_zeroWhenNoRecentStudy() {
        val old = listOf(session(9, 10, today.minusDays(5), 30))
        assertEquals(0, AssistantLogic.streakDays(old, today))
    }

    @Test
    fun targets_reportRealPercents() {
        val reply = AssistantLogic.answer("target kitna hua?", data())
        // Today study 45/120 = 37%
        assertTrue(reply.text.contains("37%"))
    }

    @Test
    fun mcq_totalsFromTopics() {
        val reply = AssistantLogic.answer("mcqs kitne hue?", data())
        // 20+10 attempted, 16+7 correct
        assertTrue(reply.text.contains("30 attempted"))
        assertTrue(reply.text.contains("23 correct"))
    }

    // ---------- Subject progress ----------

    @Test
    fun subjectProgress_percentAndCounts() {
        val reply = AssistantLogic.answer("OG kitna complete hai?", data())
        // OG: 1 of 3 completed = 33%
        assertTrue(reply.text.contains("33% complete"))
        assertTrue(reply.text.contains("Weak topics: 1"))
    }

    // ---------- Commands ----------

    @Test
    fun addTopic_hinglishGrammar() {
        val reply = AssistantLogic.answer("OG mein Labour Stages add karo", data())
        val action = reply.actions.single() as AssistantLogic.Action.AddTopic
        assertEquals(1L, action.subjectId)
        assertEquals("Labour Stages", action.topicName)
    }

    @Test
    fun addTopic_englishGrammar() {
        val reply = AssistantLogic.answer("add topic Shock in Pathology", data())
        val action = reply.actions.single() as AssistantLogic.Action.AddTopic
        assertEquals(3L, action.subjectId)
        assertEquals("Shock", action.topicName)
    }

    @Test
    fun addTopic_missingSubjectAsks() {
        val reply = AssistantLogic.answer("add topic Shock", data())
        assertTrue(reply.actions.isEmpty())
        assertTrue(reply.text.contains("kis subject"))
    }

    @Test
    fun addTopic_duplicateRefused() {
        val reply = AssistantLogic.answer("OG mein Partogram add karo", data())
        assertTrue(reply.actions.isEmpty())
        assertTrue(reply.text.contains("pehle se hai"))
    }

    @Test
    fun setStatus_completeHinglish() {
        val reply = AssistantLogic.answer("Contraception complete kar do", data())
        val action = reply.actions.single() as AssistantLogic.Action.SetTopicStatus
        assertEquals(11L, action.topicId)
        assertEquals(TopicStatus.COMPLETED, action.status)
    }

    @Test
    fun setStatus_alreadyCompletedNoAction() {
        val reply = AssistantLogic.answer("mark Uterine Fibroid completed", data())
        assertTrue(reply.actions.isEmpty())
        assertTrue(reply.text.contains("pehle se"))
    }

    @Test
    fun setStatus_unknownTopicNoAction() {
        val reply = AssistantLogic.answer("Quantum Physics complete kar do", data())
        assertTrue(reply.actions.isEmpty())
        assertTrue(reply.text.contains("nahi mila"))
    }

    @Test
    fun addToPlan_tomorrow() {
        val reply = AssistantLogic.answer("Anemia ko kal ke plan mein add karo", data())
        val action = reply.actions.single() as AssistantLogic.Action.AddToPlan
        assertEquals(14L, action.topicId)
        assertEquals(today.plusDays(1), action.date)
    }

    @Test
    fun addToPlan_alreadyPlanned() {
        val reply = AssistantLogic.answer("Partogram ko aaj ke plan mein add karo", data())
        assertTrue(reply.actions.isEmpty())
        assertTrue(reply.text.contains("pehle se"))
    }

    @Test
    fun timer_minutesMeansPomodoro() {
        val reply = AssistantLogic.answer("25 min timer start karo", data())
        val action = reply.actions.single() as AssistantLogic.Action.StartTimer
        assertTrue(action.pomodoro)
        assertEquals(25, action.focusMinutes)
        assertTrue(reply.openTimer)
    }

    @Test
    fun timer_namedTopic() {
        val reply = AssistantLogic.answer("Anemia ka timer start karo", data())
        val action = reply.actions.single() as AssistantLogic.Action.StartTimer
        assertEquals(14L, action.topicId)
        assertTrue(!action.pomodoro)
    }

    @Test
    fun timer_busyDoesNotStart() {
        val reply = AssistantLogic.answer("timer start karo", data(timerBusy = "Uterine Fibroid"))
        assertTrue(reply.actions.isEmpty())
        assertTrue(reply.text.contains("pehle se chal raha"))
        assertTrue(reply.openTimer)
    }

    // ---------- Help & fallback ----------

    @Test
    fun help_listsExamples() {
        val reply = AssistantLogic.answer("help", data())
        assertTrue(reply.text.contains("Aaj kya padhun"))
        assertTrue(reply.text.contains("medical sawalon"))
    }

    @Test
    fun fallback_unknownInput() {
        val reply = AssistantLogic.answer("kal mausam kaisa hoga", data())
        assertTrue(reply.text.contains("samajh nahi aaya"))
        assertTrue(reply.actions.isEmpty())
    }

    @Test
    fun fallback_blankInput() {
        val reply = AssistantLogic.answer("   ", data())
        assertTrue(reply.text.contains("samajh nahi aaya"))
    }

    @Test
    fun ambiguousTopicAsksWhich() {
        val two = listOf(
            topic(20, 1, "Labour"),
            topic(21, 1, "Labour")
        )
        val reply = AssistantLogic.answer("Labour complete kar do", data(topics = two))
        assertTrue(reply.actions.isEmpty())
        assertTrue(reply.text.contains("Kaunsa wala"))
    }
}
