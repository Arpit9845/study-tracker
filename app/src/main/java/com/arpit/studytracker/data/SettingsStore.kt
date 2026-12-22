package com.arpit.studytracker.data

import android.content.Context
import com.arpit.studytracker.util.PomodoroLogic
import com.arpit.studytracker.util.PomodoroState
import com.arpit.studytracker.util.TopicFilterLogic

object ThemeMode {
    const val SYSTEM = "System"
    const val LIGHT = "Light"
    const val DARK = "Dark"
    val ALL = listOf(SYSTEM, LIGHT, DARK)
}

/**
 * Daily and weekly study targets (v1.2). Weekly values default to
 * daily × 7 but are stored and editable independently.
 */
data class StudyTargets(
    val dailyStudyMinutes: Int = 120,
    val dailyMcqs: Int = 50,
    val dailyTopics: Int = 2,
    val weeklyStudyMinutes: Int = 840,
    val weeklyMcqs: Int = 350,
    val weeklyTopics: Int = 14
) {
    fun sanitized(): StudyTargets = StudyTargets(
        dailyStudyMinutes = dailyStudyMinutes.coerceAtLeast(0),
        dailyMcqs = dailyMcqs.coerceAtLeast(0),
        dailyTopics = dailyTopics.coerceAtLeast(0),
        weeklyStudyMinutes = weeklyStudyMinutes.coerceAtLeast(0),
        weeklyMcqs = weeklyMcqs.coerceAtLeast(0),
        weeklyTopics = weeklyTopics.coerceAtLeast(0)
    )
}

/** Small settings persisted in SharedPreferences. */
class SettingsStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("study_tracker_settings", Context.MODE_PRIVATE)

    var themeMode: String
        get() = prefs.getString(KEY_THEME, ThemeMode.SYSTEM) ?: ThemeMode.SYSTEM
        set(value) = prefs.edit().putString(KEY_THEME, value).apply()

    var spacedIntervals: String
        get() = prefs.getString(KEY_INTERVALS, "1,3,7,15,30") ?: "1,3,7,15,30"
        set(value) = prefs.edit().putString(KEY_INTERVALS, value).apply()

    var notificationsEnabled: Boolean
        get() = prefs.getBoolean(KEY_NOTIFICATIONS, true)
        set(value) = prefs.edit().putBoolean(KEY_NOTIFICATIONS, value).apply()

    /** True once the user has seen the first-launch seed choice. */
    var seedChoiceMade: Boolean
        get() = prefs.getBoolean(KEY_SEED_CHOICE, false)
        set(value) = prefs.edit().putBoolean(KEY_SEED_CHOICE, value).apply()

    // ---------- Pomodoro (v1.1; settings store, not Room) ----------

    /** Persisted Pomodoro state; recomputes after process death. */
    var pomodoroState: PomodoroState
        get() = PomodoroLogic.decode(prefs.getString(KEY_POMODORO_STATE, null))
        set(value) = prefs.edit().putString(KEY_POMODORO_STATE, PomodoroLogic.encode(value)).apply()

    /** "Normal" or "Pomodoro" — the Timer tab mode last used. */
    var timerMode: String
        get() = prefs.getString(KEY_TIMER_MODE, TIMER_MODE_NORMAL) ?: TIMER_MODE_NORMAL
        set(value) = prefs.edit().putString(KEY_TIMER_MODE, value).apply()

    var pomodoroFocusMinutes: Int
        get() = prefs.getInt(KEY_POMODORO_FOCUS, 25)
        set(value) = prefs.edit().putInt(KEY_POMODORO_FOCUS, value).apply()

    var pomodoroBreakMinutes: Int
        get() = prefs.getInt(KEY_POMODORO_BREAK, 5)
        set(value) = prefs.edit().putInt(KEY_POMODORO_BREAK, value).apply()

    /** Selected preset label ("25/5", "45/10", "50/10" or "Custom"). */
    var pomodoroPreset: String
        get() = prefs.getString(KEY_POMODORO_PRESET, "25/5") ?: "25/5"
        set(value) = prefs.edit().putString(KEY_POMODORO_PRESET, value).apply()

    // ---------- Study targets (v1.2) ----------

    var targets: StudyTargets
        get() {
            val defaults = StudyTargets()
            return StudyTargets(
                dailyStudyMinutes = prefs.getInt(KEY_TARGET_DAILY_STUDY, defaults.dailyStudyMinutes),
                dailyMcqs = prefs.getInt(KEY_TARGET_DAILY_MCQ, defaults.dailyMcqs),
                dailyTopics = prefs.getInt(KEY_TARGET_DAILY_TOPICS, defaults.dailyTopics),
                weeklyStudyMinutes = prefs.getInt(KEY_TARGET_WEEKLY_STUDY, defaults.weeklyStudyMinutes),
                weeklyMcqs = prefs.getInt(KEY_TARGET_WEEKLY_MCQ, defaults.weeklyMcqs),
                weeklyTopics = prefs.getInt(KEY_TARGET_WEEKLY_TOPICS, defaults.weeklyTopics)
            ).sanitized()
        }
        set(value) {
            val clean = value.sanitized()
            prefs.edit()
                .putInt(KEY_TARGET_DAILY_STUDY, clean.dailyStudyMinutes)
                .putInt(KEY_TARGET_DAILY_MCQ, clean.dailyMcqs)
                .putInt(KEY_TARGET_DAILY_TOPICS, clean.dailyTopics)
                .putInt(KEY_TARGET_WEEKLY_STUDY, clean.weeklyStudyMinutes)
                .putInt(KEY_TARGET_WEEKLY_MCQ, clean.weeklyMcqs)
                .putInt(KEY_TARGET_WEEKLY_TOPICS, clean.weeklyTopics)
                .apply()
        }

    // ---------- Subject topic-list filter/sort (v1.3) ----------

    /** Filter dimension + sort remembered per subject. */
    fun subjectListPrefs(subjectId: Long): TopicFilterLogic.SubjectListPrefs =
        TopicFilterLogic.decodePrefs(prefs.getString(KEY_SUBJECT_LIST_PREFS + subjectId, null))

    fun setSubjectListPrefs(subjectId: Long, prefsValue: TopicFilterLogic.SubjectListPrefs) {
        prefs.edit()
            .putString(KEY_SUBJECT_LIST_PREFS + subjectId, TopicFilterLogic.encodePrefs(prefsValue))
            .apply()
    }

    /** All stored per-subject prefs (for backup). */
    fun allSubjectListPrefs(): Map<Long, TopicFilterLogic.SubjectListPrefs> {
        val result = mutableMapOf<Long, TopicFilterLogic.SubjectListPrefs>()
        for ((key, value) in prefs.all) {
            if (!key.startsWith(KEY_SUBJECT_LIST_PREFS)) continue
            val subjectId = key.removePrefix(KEY_SUBJECT_LIST_PREFS).toLongOrNull() ?: continue
            result[subjectId] = TopicFilterLogic.decodePrefs(value as? String)
        }
        return result
    }

    /** Replaces every stored per-subject pref (backup restore). */
    fun replaceAllSubjectListPrefs(prefsBySubject: Map<Long, TopicFilterLogic.SubjectListPrefs>) {
        val editor = prefs.edit()
        for (key in prefs.all.keys) {
            if (key.startsWith(KEY_SUBJECT_LIST_PREFS)) editor.remove(key)
        }
        for ((subjectId, prefsValue) in prefsBySubject) {
            editor.putString(KEY_SUBJECT_LIST_PREFS + subjectId, TopicFilterLogic.encodePrefs(prefsValue))
        }
        editor.apply()
    }

    companion object {
        const val TIMER_MODE_NORMAL = "Normal"
        const val TIMER_MODE_POMODORO = "Pomodoro"

        private const val KEY_THEME = "theme_mode"
        private const val KEY_INTERVALS = "spaced_intervals"
        private const val KEY_NOTIFICATIONS = "notifications_enabled"
        private const val KEY_SEED_CHOICE = "seed_choice_made"
        private const val KEY_POMODORO_STATE = "pomodoro_state"
        private const val KEY_TIMER_MODE = "timer_mode"
        private const val KEY_POMODORO_FOCUS = "pomodoro_focus_minutes"
        private const val KEY_POMODORO_BREAK = "pomodoro_break_minutes"
        private const val KEY_POMODORO_PRESET = "pomodoro_preset"
        private const val KEY_TARGET_DAILY_STUDY = "target_daily_study_minutes"
        private const val KEY_TARGET_DAILY_MCQ = "target_daily_mcqs"
        private const val KEY_TARGET_DAILY_TOPICS = "target_daily_topics"
        private const val KEY_TARGET_WEEKLY_STUDY = "target_weekly_study_minutes"
        private const val KEY_TARGET_WEEKLY_MCQ = "target_weekly_mcqs"
        private const val KEY_TARGET_WEEKLY_TOPICS = "target_weekly_topics"
        private const val KEY_SUBJECT_LIST_PREFS = "subject_list_prefs_"
    }
}
