package com.arpit.studytracker.timer

import android.content.Context
import com.arpit.studytracker.data.AppDatabase
import com.arpit.studytracker.data.SessionSource
import com.arpit.studytracker.data.StudySession
import com.arpit.studytracker.data.TimerState
import com.arpit.studytracker.data.TopicStatus
import com.arpit.studytracker.notify.LiveTimerNotifications
import com.arpit.studytracker.util.Dates
import com.arpit.studytracker.util.StudyLogic
import com.arpit.studytracker.util.TimerLogic
import java.time.LocalDate

/**
 * Normal study-timer operations shared by the UI (StudyViewModel) and
 * the live-notification action receiver, so both paths behave
 * identically: same persisted state, same session logging, same
 * topic updates. Every operation refreshes the live notification.
 */
object TimerEngine {

    suspend fun start(context: Context, topicId: Long, subjectId: Long) {
        val dao = AppDatabase.get(context).studyDao()
        dao.saveTimerState(TimerLogic.start(topicId, subjectId, System.currentTimeMillis()))
        LiveTimerNotifications.refresh(context)
    }

    suspend fun pause(context: Context) {
        val dao = AppDatabase.get(context).studyDao()
        val state = dao.getTimerState() ?: return
        if (state.isActive && state.isRunning) {
            dao.saveTimerState(TimerLogic.pause(state, System.currentTimeMillis()))
        }
        LiveTimerNotifications.refresh(context)
    }

    suspend fun resume(context: Context) {
        val dao = AppDatabase.get(context).studyDao()
        val state = dao.getTimerState() ?: return
        if (state.isActive && !state.isRunning) {
            dao.saveTimerState(TimerLogic.resume(state, System.currentTimeMillis()))
        }
        LiveTimerNotifications.refresh(context)
    }

    /** Stops the timer, saves the session (when ≥ 1s), returns saved ms. */
    suspend fun stop(context: Context): Long {
        val dao = AppDatabase.get(context).studyDao()
        val state = dao.getTimerState()
        if (state == null || !state.isActive) {
            LiveTimerNotifications.refresh(context)
            return 0L
        }
        val now = System.currentTimeMillis()
        val duration = TimerLogic.stopDurationMs(state, now)
        if (duration >= 1000) {
            val date = LocalDate.now().toString()
            dao.insertSession(
                StudySession(
                    topicId = state.topicId,
                    startEpochMs = state.sessionStartEpochMs,
                    endEpochMs = now,
                    durationMs = duration,
                    date = date,
                    source = SessionSource.TIMER
                )
            )
            touchTopicAfterStudy(context, state.topicId, date)
        }
        dao.saveTimerState(TimerState())
        LiveTimerNotifications.refresh(context)
        return duration
    }

    suspend fun discard(context: Context) {
        val dao = AppDatabase.get(context).studyDao()
        dao.saveTimerState(TimerState())
        LiveTimerNotifications.refresh(context)
    }

    /**
     * Topic update after a study session is saved: Not Started becomes
     * In Progress and last-studied advances. Shared with Pomodoro.
     */
    suspend fun touchTopicAfterStudy(context: Context, topicId: Long, dateIso: String) {
        val dao = AppDatabase.get(context).studyDao()
        val topic = dao.getTopicById(topicId) ?: return
        val newStatus = if (topic.status == TopicStatus.NOT_STARTED) {
            TopicStatus.IN_PROGRESS
        } else {
            topic.status
        }
        val lastDate = Dates.parse(topic.lastStudiedDate)
        val sessionDate = Dates.parse(dateIso)
        val newLast = if (sessionDate != null && (lastDate == null || sessionDate.isAfter(lastDate))) {
            dateIso
        } else {
            topic.lastStudiedDate
        }
        val updated = StudyLogic.applyStatusChange(
            topic,
            topic.copy(status = newStatus, lastStudiedDate = newLast),
            LocalDate.now().toString()
        )
        dao.updateTopic(updated)
    }
}
