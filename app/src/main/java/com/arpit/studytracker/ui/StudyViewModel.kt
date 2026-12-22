package com.arpit.studytracker.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.arpit.studytracker.data.AppDatabase
import com.arpit.studytracker.data.MbbsSeed
import com.arpit.studytracker.data.McqActivity
import com.arpit.studytracker.data.PlannerItem
import com.arpit.studytracker.data.Revision
import com.arpit.studytracker.data.SessionSource
import com.arpit.studytracker.data.SettingsStore
import com.arpit.studytracker.data.StudySession
import com.arpit.studytracker.data.StudyTargets
import com.arpit.studytracker.data.Subject
import com.arpit.studytracker.data.TimerState
import com.arpit.studytracker.data.Topic
import com.arpit.studytracker.data.TopicStatus
import com.arpit.studytracker.notify.LiveTimerNotifications
import com.arpit.studytracker.pomodoro.PomodoroEngine
import com.arpit.studytracker.timer.TimerEngine
import com.arpit.studytracker.util.BackupJson
import com.arpit.studytracker.util.Dates
import com.arpit.studytracker.util.PlannerLogic
import com.arpit.studytracker.util.PomodoroPhase
import com.arpit.studytracker.util.PomodoroState
import com.arpit.studytracker.util.StudyLogic
import com.arpit.studytracker.util.TimerLogic
import com.arpit.studytracker.util.TopicFilterLogic
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

class StudyViewModel(application: Application) : AndroidViewModel(application) {

    private val dao = AppDatabase.get(application).studyDao()
    val settings = SettingsStore(application)

    val subjects: StateFlow<List<Subject>> =
        dao.observeSubjects().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val topics: StateFlow<List<Topic>> =
        dao.observeTopics().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val sessions: StateFlow<List<StudySession>> =
        dao.observeSessions().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val revisions: StateFlow<List<Revision>> =
        dao.observeRevisions().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val timerState: StateFlow<TimerState?> =
        dao.observeTimerState().stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val plannerItems: StateFlow<List<PlannerItem>> =
        dao.observePlannerItems().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val mcqActivity: StateFlow<List<McqActivity>> =
        dao.observeMcqActivity().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _targets = MutableStateFlow(settings.targets)
    val targets: StateFlow<StudyTargets> = _targets.asStateFlow()

    private val _themeMode = MutableStateFlow(settings.themeMode)
    val themeMode: StateFlow<String> = _themeMode.asStateFlow()

    private val _spacedIntervals = MutableStateFlow(settings.spacedIntervals)
    val spacedIntervals: StateFlow<String> = _spacedIntervals.asStateFlow()

    private val _notificationsEnabled = MutableStateFlow(settings.notificationsEnabled)
    val notificationsEnabled: StateFlow<Boolean> = _notificationsEnabled.asStateFlow()

    private val _seedChoiceMade = MutableStateFlow(settings.seedChoiceMade)
    val seedChoiceMade: StateFlow<Boolean> = _seedChoiceMade.asStateFlow()

    // ---------- Pomodoro ----------

    private val _pomodoroState = MutableStateFlow(settings.pomodoroState)
    val pomodoroState: StateFlow<PomodoroState> = _pomodoroState.asStateFlow()

    private val _timerMode = MutableStateFlow(settings.timerMode)
    val timerMode: StateFlow<String> = _timerMode.asStateFlow()

    private val _pomodoroMessage = MutableStateFlow<String?>(null)
    val pomodoroMessage: StateFlow<String?> = _pomodoroMessage.asStateFlow()

    init {
        // Recompute after process death: advance a phase that ended
        // while the app was closed (logs focus time + notifies).
        viewModelScope.launch {
            PomodoroEngine.advanceIfDue(getApplication())
            refreshPomodoro()
            LiveTimerNotifications.refresh(getApplication())
        }
    }

    private fun refreshPomodoro() {
        _pomodoroState.value = settings.pomodoroState
    }

    fun setTimerMode(mode: String) {
        settings.timerMode = mode
        _timerMode.value = mode
    }

    fun startPomodoro(topicId: Long, subjectId: Long, focusMinutes: Int, breakMinutes: Int) {
        viewModelScope.launch {
            PomodoroEngine.start(getApplication(), topicId, subjectId, focusMinutes, breakMinutes)
            _pomodoroMessage.value = null
            refreshPomodoro()
        }
    }

    fun pausePomodoro() {
        viewModelScope.launch {
            PomodoroEngine.pause(getApplication())
            refreshPomodoro()
        }
    }

    fun resumePomodoro() {
        viewModelScope.launch {
            PomodoroEngine.resume(getApplication())
            refreshPomodoro()
        }
    }

    /** Stops the Pomodoro, logging whole focus minutes when >= 1. */
    fun stopPomodoro(onDone: (Int) -> Unit = {}) {
        viewModelScope.launch {
            val minutes = PomodoroEngine.stop(getApplication())
            refreshPomodoro()
            onDone(minutes)
        }
    }

    fun skipPomodoroPhase() {
        viewModelScope.launch {
            val outcome = PomodoroEngine.skip(getApplication())
            if (outcome != null && outcome.logFocusMinutes >= 1) {
                _pomodoroMessage.value =
                    "Skipped · ${outcome.logFocusMinutes}m saved. Break time."
            }
            refreshPomodoro()
        }
    }

    fun discardPomodoro() {
        viewModelScope.launch {
            PomodoroEngine.discard(getApplication())
            refreshPomodoro()
        }
    }

    /** Called by the Timer screen tick; advances a finished phase. */
    fun onPomodoroTick() {
        viewModelScope.launch {
            val outcome = PomodoroEngine.advanceIfDue(getApplication()) ?: return@launch
            _pomodoroMessage.value = when (outcome.finishedPhase) {
                PomodoroPhase.FOCUS ->
                    "Focus complete · ${outcome.logFocusMinutes}m saved. " +
                        if (outcome.nextPhase == PomodoroPhase.LONG_BREAK) {
                            "Long break — set complete!"
                        } else {
                            "Break time."
                        }
                PomodoroPhase.LONG_BREAK -> "Long break over · back to focus, cycle 1 of 4."
                else -> "Break over · back to focus."
            }
            refreshPomodoro()
        }
    }

    fun clearPomodoroMessage() {
        _pomodoroMessage.value = null
    }

    // ---------- Subjects ----------

    fun loadMbbsSubjects() {
        viewModelScope.launch {
            MbbsSeed.SUBJECTS.forEach { seed ->
                dao.insertSubject(
                    Subject(name = seed.name, colorArgb = seed.colorArgb, iconKey = seed.iconKey)
                )
            }
            markSeedChoiceMade()
        }
    }

    fun markSeedChoiceMade() {
        settings.seedChoiceMade = true
        _seedChoiceMade.value = true
    }

    fun saveSubject(subject: Subject) {
        viewModelScope.launch {
            if (subject.id == 0L) dao.insertSubject(subject) else dao.updateSubject(subject)
        }
    }

    fun deleteSubject(subject: Subject) {
        viewModelScope.launch {
            val state = dao.getTimerState()
            if (state != null && state.isActive && state.subjectId == subject.id) {
                TimerEngine.discard(getApplication())
            }
            val pomodoro = settings.pomodoroState
            if (pomodoro.isActive && pomodoro.subjectId == subject.id) {
                PomodoroEngine.discard(getApplication())
                refreshPomodoro()
            }
            dao.deleteSubject(subject) // cascades topics, sessions, revisions
        }
    }

    // ---------- Topics ----------

    /**
     * Single funnel for every topic write (editor, quick update,
     * status chips): maintains completedDate and appends an
     * mcq_activity row when the MCQ counts changed.
     */
    private suspend fun persistTopic(topic: Topic): Long {
        val previous = if (topic.id != 0L) dao.getTopicById(topic.id) else null
        val todayIso = LocalDate.now().toString()
        val adjusted = StudyLogic.applyStatusChange(previous, topic, todayIso)
        val id = if (adjusted.id == 0L) {
            dao.insertTopic(adjusted)
        } else {
            dao.updateTopic(adjusted)
            adjusted.id
        }
        val delta = StudyLogic.mcqActivityDelta(previous, adjusted)
        if (delta != null) {
            dao.insertMcqActivity(
                McqActivity(
                    date = todayIso,
                    topicId = id,
                    deltaAttempted = delta.first,
                    deltaCorrect = delta.second
                )
            )
        }
        return id
    }

    fun saveTopic(topic: Topic, onSaved: (Long) -> Unit = {}) {
        viewModelScope.launch {
            onSaved(persistTopic(topic))
        }
    }

    fun deleteTopic(topic: Topic) {
        viewModelScope.launch {
            val state = dao.getTimerState()
            if (state != null && state.isActive && state.topicId == topic.id) {
                TimerEngine.discard(getApplication())
            }
            val pomodoro = settings.pomodoroState
            if (pomodoro.isActive && pomodoro.topicId == topic.id) {
                PomodoroEngine.discard(getApplication())
                refreshPomodoro()
            }
            // Detach subtopics so they are not orphaned.
            topics.value.filter { it.parentTopicId == topic.id }.forEach {
                dao.updateTopic(it.copy(parentTopicId = null))
            }
            dao.deleteTopic(topic)
        }
    }

    fun setTopicStatus(topic: Topic, status: String, scheduleSpaced: Boolean = false) {
        viewModelScope.launch {
            persistTopic(topic.copy(status = status))
            if (status == TopicStatus.COMPLETED && scheduleSpaced) {
                scheduleSpacedRevisions(topic.id, LocalDate.now())
            }
        }
    }

    fun updateTopicQuick(topic: Topic) {
        viewModelScope.launch { persistTopic(topic) }
    }

    fun setTopicConfidence(topic: Topic, confidence: String?) {
        viewModelScope.launch { persistTopic(topic.copy(confidence = confidence)) }
    }

    // ---------- Subject topic-list filter/sort (v1.3) ----------

    fun subjectListPrefs(subjectId: Long): TopicFilterLogic.SubjectListPrefs =
        settings.subjectListPrefs(subjectId)

    fun setSubjectListPrefs(subjectId: Long, prefs: TopicFilterLogic.SubjectListPrefs) {
        settings.setSubjectListPrefs(subjectId, prefs)
    }

    // ---------- Planner (v1.2) ----------

    fun addPlannerItem(date: LocalDate, topicId: Long?, title: String) {
        viewModelScope.launch {
            val items = dao.getPlannerItems()
            dao.insertPlannerItem(
                PlannerItem(
                    date = date.toString(),
                    topicId = topicId,
                    title = title.trim(),
                    done = false,
                    sortOrder = PlannerLogic.nextSortOrder(items, date)
                )
            )
        }
    }

    fun setPlannerItemDone(item: PlannerItem, done: Boolean) {
        viewModelScope.launch { dao.updatePlannerItem(item.copy(done = done)) }
    }

    fun deletePlannerItem(item: PlannerItem) {
        viewModelScope.launch { dao.deletePlannerItem(item) }
    }

    fun reschedulePlannerItemPlusOne(item: PlannerItem) {
        viewModelScope.launch {
            val items = dao.getPlannerItems()
            dao.updatePlannerItem(PlannerLogic.reschedulePlusOneDay(items, item))
        }
    }

    fun movePlannerItemToDate(item: PlannerItem, date: LocalDate) {
        viewModelScope.launch {
            val items = dao.getPlannerItems()
            dao.updatePlannerItem(PlannerLogic.reschedule(items, item, date))
        }
    }

    /** Moves today's + overdue pending items to tomorrow. Returns via callback how many moved. */
    fun movePendingToTomorrow(onDone: (Int) -> Unit = {}) {
        viewModelScope.launch {
            val items = dao.getPlannerItems()
            val today = LocalDate.now()
            val updated = PlannerLogic.movePendingToTomorrow(items, today)
            val changed = updated.filter { newItem ->
                items.firstOrNull { it.id == newItem.id } != newItem
            }
            changed.forEach { dao.updatePlannerItem(it) }
            onDone(changed.size)
        }
    }

    /** Marks a planner item's linked topic Completed (separate from the checkbox). */
    fun markPlannerTopicCompleted(item: PlannerItem) {
        val topicId = item.topicId ?: return
        viewModelScope.launch {
            val topic = dao.getTopicById(topicId) ?: return@launch
            persistTopic(topic.copy(status = TopicStatus.COMPLETED))
        }
    }

    // ---------- Targets (v1.2) ----------

    fun setTargets(newTargets: StudyTargets) {
        settings.targets = newTargets
        _targets.value = settings.targets
    }

    // ---------- Timer ----------

    fun startTimer(topicId: Long, subjectId: Long) {
        viewModelScope.launch {
            TimerEngine.start(getApplication(), topicId, subjectId)
        }
    }

    fun pauseTimer() {
        viewModelScope.launch { TimerEngine.pause(getApplication()) }
    }

    fun resumeTimer() {
        viewModelScope.launch { TimerEngine.resume(getApplication()) }
    }

    /** Stops the timer and persists a session. Returns via callback the saved duration. */
    fun stopTimer(onDone: (Long) -> Unit = {}) {
        viewModelScope.launch {
            onDone(TimerEngine.stop(getApplication()))
        }
    }

    fun discardTimer() {
        viewModelScope.launch { TimerEngine.discard(getApplication()) }
    }

    fun addManualSession(topicId: Long, date: LocalDate, durationMs: Long) {
        viewModelScope.launch {
            val start = date.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            dao.insertSession(
                StudySession(
                    topicId = topicId,
                    startEpochMs = start,
                    endEpochMs = start + durationMs,
                    durationMs = durationMs,
                    date = date.toString(),
                    source = SessionSource.MANUAL
                )
            )
            touchTopicAfterStudy(topicId, date.toString())
        }
    }

    fun deleteSession(session: StudySession) {
        viewModelScope.launch { dao.deleteSession(session) }
    }

    private suspend fun touchTopicAfterStudy(topicId: Long, dateIso: String) {
        TimerEngine.touchTopicAfterStudy(getApplication(), topicId, dateIso)
    }

    // ---------- Revisions ----------

    fun addRevision(topicId: Long, dueDate: LocalDate) {
        viewModelScope.launch {
            dao.insertRevision(Revision(topicId = topicId, dueDate = dueDate.toString()))
        }
    }

    fun scheduleSpacedRevisions(topicId: Long, from: LocalDate = LocalDate.now()) {
        viewModelScope.launch {
            val intervals = StudyLogic.parseIntervals(settings.spacedIntervals)
            StudyLogic.spacedDates(from, intervals).forEach { date ->
                dao.insertRevision(Revision(topicId = topicId, dueDate = date.toString()))
            }
        }
    }

    fun completeRevision(revision: Revision, logMinutes: Int = 0) {
        viewModelScope.launch {
            val today = LocalDate.now()
            dao.updateRevision(
                revision.copy(completed = true, completedDate = today.toString())
            )
            if (logMinutes > 0) {
                val start = today.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                dao.insertSession(
                    StudySession(
                        topicId = revision.topicId,
                        startEpochMs = start,
                        endEpochMs = start + logMinutes * 60000L,
                        durationMs = logMinutes * 60000L,
                        date = today.toString(),
                        source = SessionSource.MANUAL
                    )
                )
                touchTopicAfterStudy(revision.topicId, today.toString())
            }
        }
    }

    fun rescheduleRevision(revision: Revision, newDate: LocalDate) {
        viewModelScope.launch {
            dao.updateRevision(
                revision.copy(dueDate = newDate.toString(), completed = false, completedDate = "")
            )
        }
    }

    fun deleteRevision(revision: Revision) {
        viewModelScope.launch { dao.deleteRevision(revision) }
    }

    // ---------- Settings ----------

    fun setThemeMode(mode: String) {
        settings.themeMode = mode
        _themeMode.value = mode
    }

    fun setSpacedIntervals(text: String) {
        settings.spacedIntervals = text
        _spacedIntervals.value = text
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        settings.notificationsEnabled = enabled
        _notificationsEnabled.value = enabled
    }

    // ---------- Backup ----------

    suspend fun buildBackupJson(): String {
        val data = BackupJson.BackupData(
            subjects = dao.getSubjects(),
            topics = dao.getTopics(),
            sessions = dao.getSessions(),
            revisions = dao.getRevisions(),
            themeMode = settings.themeMode,
            spacedIntervals = settings.spacedIntervals,
            notificationsEnabled = settings.notificationsEnabled,
            plannerItems = dao.getPlannerItems(),
            mcqActivity = dao.getMcqActivity(),
            targets = settings.targets,
            subjectListPrefs = settings.allSubjectListPrefs()
        )
        return BackupJson.encode(data, LocalDate.now().toString())
    }

    /** Replaces ALL data with the backup contents. Caller must have validated first. */
    fun restoreBackup(data: BackupJson.BackupData, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            PomodoroEngine.discard(getApplication())
            refreshPomodoro()
            dao.deleteTimerState()
            dao.deleteAllMcqActivity()
            dao.deleteAllPlannerItems()
            dao.deleteAllRevisions()
            dao.deleteAllSessions()
            dao.deleteAllTopics()
            dao.deleteAllSubjects()
            // Insert with original ids so references stay intact. Room
            // autoGenerate keeps an explicitly set id when inserting.
            data.subjects.forEach { dao.insertSubject(it) }
            data.topics.forEach { dao.insertTopic(it) }
            data.sessions.forEach { dao.insertSession(it) }
            data.revisions.forEach { dao.insertRevision(it) }
            data.plannerItems.forEach { dao.insertPlannerItem(it) }
            data.mcqActivity.forEach { dao.insertMcqActivity(it) }
            settings.themeMode = data.themeMode
            _themeMode.value = data.themeMode
            settings.spacedIntervals = data.spacedIntervals
            _spacedIntervals.value = data.spacedIntervals
            settings.notificationsEnabled = data.notificationsEnabled
            _notificationsEnabled.value = data.notificationsEnabled
            settings.targets = data.targets
            _targets.value = settings.targets
            settings.replaceAllSubjectListPrefs(data.subjectListPrefs)
            settings.seedChoiceMade = true
            _seedChoiceMade.value = true
            LiveTimerNotifications.refresh(getApplication())
            onDone()
        }
    }
}
