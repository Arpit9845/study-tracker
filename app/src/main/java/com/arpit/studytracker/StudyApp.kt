package com.arpit.studytracker

import android.app.Application
import com.arpit.studytracker.notify.LiveTimerNotifications
import com.arpit.studytracker.notify.PomodoroNotifications
import com.arpit.studytracker.notify.RevisionNotifications
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class StudyApp : Application() {
    override fun onCreate() {
        super.onCreate()
        RevisionNotifications.ensureChannel(this)
        RevisionNotifications.scheduleDailyCheck(this)
        PomodoroNotifications.ensureChannel(this)
        LiveTimerNotifications.ensureChannel(this)
        // Re-post the live timer notification if a timer was running
        // when the process died (also triggers the DB migration).
        CoroutineScope(Dispatchers.IO).launch {
            LiveTimerNotifications.refresh(this@StudyApp)
        }
    }
}
