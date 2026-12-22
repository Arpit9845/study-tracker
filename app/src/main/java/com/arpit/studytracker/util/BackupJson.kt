package com.arpit.studytracker.util

import com.arpit.studytracker.data.Confidence
import com.arpit.studytracker.data.McqActivity
import com.arpit.studytracker.data.PlannerItem
import com.arpit.studytracker.data.Revision
import com.arpit.studytracker.data.StudySession
import com.arpit.studytracker.data.StudyTargets
import com.arpit.studytracker.data.Subject
import com.arpit.studytracker.data.Topic

/**
 * Backup export/import as JSON. Hand-written encoder + parser (pure
 * Kotlin, no Android dependency) so the round-trip is unit-testable and
 * the app needs no JSON library. Restore validates the whole file
 * before anything is replaced.
 */
object BackupJson {

    const val FORMAT = "arpit-studytracker-backup"

    /** v2 (v1.2) adds confidence/completedDate, planner items, MCQ
     * activity and targets. Version 1 files (v1/v1.1) still parse:
     * missing fields fall back to clean defaults. */
    const val VERSION = 2

    data class BackupData(
        val subjects: List<Subject>,
        val topics: List<Topic>,
        val sessions: List<StudySession>,
        val revisions: List<Revision>,
        val themeMode: String,
        val spacedIntervals: String,
        val notificationsEnabled: Boolean,
        val plannerItems: List<PlannerItem> = emptyList(),
        val mcqActivity: List<McqActivity> = emptyList(),
        val targets: StudyTargets = StudyTargets(),
        /** v1.3: per-subject filter/sort prefs, keyed by subject id. */
        val subjectListPrefs: Map<Long, TopicFilterLogic.SubjectListPrefs> = emptyMap()
    )

    data class ParseResult(val data: BackupData?, val error: String?) {
        val isValid: Boolean get() = data != null
    }

    fun encode(data: BackupData, exportedAtIso: String): String {
        val sb = StringBuilder()
        sb.append("{\n")
        sb.append("  \"format\": ").append(str(FORMAT)).append(",\n")
        sb.append("  \"version\": ").append(VERSION).append(",\n")
        sb.append("  \"exportedAt\": ").append(str(exportedAtIso)).append(",\n")
        sb.append("  \"settings\": {")
        sb.append("\"themeMode\": ").append(str(data.themeMode)).append(", ")
        sb.append("\"spacedIntervals\": ").append(str(data.spacedIntervals)).append(", ")
        sb.append("\"notificationsEnabled\": ").append(data.notificationsEnabled).append(", ")
        sb.append("\"targetDailyStudyMinutes\": ").append(data.targets.dailyStudyMinutes).append(", ")
        sb.append("\"targetDailyMcqs\": ").append(data.targets.dailyMcqs).append(", ")
        sb.append("\"targetDailyTopics\": ").append(data.targets.dailyTopics).append(", ")
        sb.append("\"targetWeeklyStudyMinutes\": ").append(data.targets.weeklyStudyMinutes).append(", ")
        sb.append("\"targetWeeklyMcqs\": ").append(data.targets.weeklyMcqs).append(", ")
        sb.append("\"targetWeeklyTopics\": ").append(data.targets.weeklyTopics).append(", ")
        // v1.3: per-subject list prefs as one compact string. Older
        // app versions ignore unknown settings keys, and backups
        // without this key restore with default prefs.
        sb.append("\"subjectListPrefs\": ")
            .append(str(TopicFilterLogic.encodePrefsMap(data.subjectListPrefs)))
        sb.append("},\n")

        sb.append("  \"subjects\": [")
        sb.append(data.subjects.joinToString(",") { s ->
            "{\"id\":${s.id},\"name\":${str(s.name)},\"colorArgb\":${s.colorArgb}," +
                "\"iconKey\":${str(s.iconKey)},\"createdAt\":${s.createdAt}}"
        })
        sb.append("],\n")

        sb.append("  \"topics\": [")
        sb.append(data.topics.joinToString(",") { t ->
            "{\"id\":${t.id},\"subjectId\":${t.subjectId}," +
                "\"parentTopicId\":${t.parentTopicId?.toString() ?: "null"}," +
                "\"name\":${str(t.name)},\"status\":${str(t.status)}," +
                "\"videoStatus\":${str(t.videoStatus)},\"theoryRead\":${t.theoryRead}," +
                "\"mcqsAttempted\":${t.mcqsAttempted},\"mcqCount\":${t.mcqCount}," +
                "\"mcqCorrect\":${t.mcqCorrect},\"testCompleted\":${t.testCompleted}," +
                "\"testScore\":${t.testScore?.toString() ?: "null"}," +
                "\"testMaxScore\":${t.testMaxScore?.toString() ?: "null"}," +
                "\"lastStudiedDate\":${str(t.lastStudiedDate)},\"notes\":${str(t.notes)}," +
                "\"createdAt\":${t.createdAt}," +
                "\"confidence\":${t.confidence?.let { str(it) } ?: "null"}," +
                "\"completedDate\":${t.completedDate?.let { str(it) } ?: "null"}}"
        })
        sb.append("],\n")

        sb.append("  \"sessions\": [")
        sb.append(data.sessions.joinToString(",") { s ->
            "{\"id\":${s.id},\"topicId\":${s.topicId},\"startEpochMs\":${s.startEpochMs}," +
                "\"endEpochMs\":${s.endEpochMs},\"durationMs\":${s.durationMs}," +
                "\"date\":${str(s.date)},\"source\":${str(s.source)}}"
        })
        sb.append("],\n")

        sb.append("  \"revisions\": [")
        sb.append(data.revisions.joinToString(",") { r ->
            "{\"id\":${r.id},\"topicId\":${r.topicId},\"dueDate\":${str(r.dueDate)}," +
                "\"completed\":${r.completed},\"completedDate\":${str(r.completedDate)}," +
                "\"createdAt\":${r.createdAt}}"
        })
        sb.append("],\n")

        sb.append("  \"plannerItems\": [")
        sb.append(data.plannerItems.joinToString(",") { p ->
            "{\"id\":${p.id},\"date\":${str(p.date)}," +
                "\"topicId\":${p.topicId?.toString() ?: "null"}," +
                "\"title\":${str(p.title)},\"done\":${p.done}," +
                "\"sortOrder\":${p.sortOrder},\"createdAt\":${p.createdAt}}"
        })
        sb.append("],\n")

        sb.append("  \"mcqActivity\": [")
        sb.append(data.mcqActivity.joinToString(",") { a ->
            "{\"id\":${a.id},\"date\":${str(a.date)},\"topicId\":${a.topicId}," +
                "\"deltaAttempted\":${a.deltaAttempted},\"deltaCorrect\":${a.deltaCorrect}," +
                "\"createdAt\":${a.createdAt}}"
        })
        sb.append("]\n}\n")
        return sb.toString()
    }

    fun parse(json: String): ParseResult {
        val root = try {
            JsonParser(json).parseValue()
        } catch (e: Exception) {
            return ParseResult(null, "This file is not a valid Study Tracker backup (could not be read).")
        }
        val obj = root as? Map<*, *>
            ?: return ParseResult(null, "This file is not a valid Study Tracker backup.")
        if (obj["format"] != FORMAT) {
            return ParseResult(null, "This file is not a Study Tracker backup.")
        }
        return try {
            val settings = obj["settings"] as? Map<*, *> ?: emptyMap<String, Any?>()
            val subjects = (obj["subjects"] as? List<*> ?: emptyList<Any?>()).map { item ->
                val m = item as Map<*, *>
                Subject(
                    id = numLong(m["id"]),
                    name = m["name"] as String,
                    colorArgb = numLong(m["colorArgb"]),
                    iconKey = (m["iconKey"] as? String) ?: "book",
                    createdAt = numLong(m["createdAt"])
                )
            }
            val topics = (obj["topics"] as? List<*> ?: emptyList<Any?>()).map { item ->
                val m = item as Map<*, *>
                Topic(
                    id = numLong(m["id"]),
                    subjectId = numLong(m["subjectId"]),
                    parentTopicId = (m["parentTopicId"] as? Number)?.toLong(),
                    name = m["name"] as String,
                    status = (m["status"] as? String) ?: "Not Started",
                    videoStatus = (m["videoStatus"] as? String) ?: "Not Watched",
                    theoryRead = m["theoryRead"] == true,
                    mcqsAttempted = m["mcqsAttempted"] == true,
                    mcqCount = numLong(m["mcqCount"]).toInt(),
                    mcqCorrect = numLong(m["mcqCorrect"]).toInt(),
                    testCompleted = m["testCompleted"] == true,
                    testScore = (m["testScore"] as? Number)?.toDouble(),
                    testMaxScore = (m["testMaxScore"] as? Number)?.toDouble(),
                    lastStudiedDate = (m["lastStudiedDate"] as? String) ?: "",
                    notes = (m["notes"] as? String) ?: "",
                    createdAt = numLong(m["createdAt"]),
                    // v2 fields; absent in v1/v1.1 backups -> null.
                    confidence = (m["confidence"] as? String)?.takeIf { Confidence.isValid(it) },
                    completedDate = (m["completedDate"] as? String)?.takeIf { it.isNotBlank() }
                )
            }
            val sessions = (obj["sessions"] as? List<*> ?: emptyList<Any?>()).map { item ->
                val m = item as Map<*, *>
                StudySession(
                    id = numLong(m["id"]),
                    topicId = numLong(m["topicId"]),
                    startEpochMs = numLong(m["startEpochMs"]),
                    endEpochMs = numLong(m["endEpochMs"]),
                    durationMs = numLong(m["durationMs"]),
                    date = m["date"] as String,
                    source = (m["source"] as? String) ?: "Timer"
                )
            }
            val revisions = (obj["revisions"] as? List<*> ?: emptyList<Any?>()).map { item ->
                val m = item as Map<*, *>
                Revision(
                    id = numLong(m["id"]),
                    topicId = numLong(m["topicId"]),
                    dueDate = m["dueDate"] as String,
                    completed = m["completed"] == true,
                    completedDate = (m["completedDate"] as? String) ?: "",
                    createdAt = numLong(m["createdAt"])
                )
            }
            // v2 additions; absent in v1/v1.1 backups -> empty/defaults.
            val topicIdSet = topics.map { it.id }.toSet()
            val plannerItems = (obj["plannerItems"] as? List<*> ?: emptyList<Any?>()).map { item ->
                val m = item as Map<*, *>
                val linkedTopic = (m["topicId"] as? Number)?.toLong()
                PlannerItem(
                    id = numLong(m["id"]),
                    date = m["date"] as String,
                    // Matches ON DELETE SET NULL: a missing topic keeps
                    // the plan text instead of damaging the restore.
                    topicId = linkedTopic?.takeIf { it in topicIdSet },
                    title = (m["title"] as? String) ?: "",
                    done = m["done"] == true,
                    sortOrder = numLong(m["sortOrder"]).toInt(),
                    createdAt = numLong(m["createdAt"])
                )
            }
            val mcqActivity = (obj["mcqActivity"] as? List<*> ?: emptyList<Any?>()).map { item ->
                val m = item as Map<*, *>
                McqActivity(
                    id = numLong(m["id"]),
                    date = m["date"] as String,
                    topicId = numLong(m["topicId"]),
                    deltaAttempted = numLong(m["deltaAttempted"]).toInt(),
                    deltaCorrect = numLong(m["deltaCorrect"]).toInt(),
                    createdAt = numLong(m["createdAt"])
                )
            }
            val targetDefaults = StudyTargets()
            val targets = StudyTargets(
                dailyStudyMinutes = numOrDefault(settings["targetDailyStudyMinutes"], targetDefaults.dailyStudyMinutes),
                dailyMcqs = numOrDefault(settings["targetDailyMcqs"], targetDefaults.dailyMcqs),
                dailyTopics = numOrDefault(settings["targetDailyTopics"], targetDefaults.dailyTopics),
                weeklyStudyMinutes = numOrDefault(settings["targetWeeklyStudyMinutes"], targetDefaults.weeklyStudyMinutes),
                weeklyMcqs = numOrDefault(settings["targetWeeklyMcqs"], targetDefaults.weeklyMcqs),
                weeklyTopics = numOrDefault(settings["targetWeeklyTopics"], targetDefaults.weeklyTopics)
            ).sanitized()
            // Referential sanity: every topic's subject must exist.
            val subjectIds = subjects.map { it.id }.toSet()
            if (topics.any { it.subjectId !in subjectIds }) {
                return ParseResult(null, "Backup is damaged: some topics belong to missing subjects.")
            }
            val topicIds = topics.map { it.id }.toSet()
            if (sessions.any { it.topicId !in topicIds } || revisions.any { it.topicId !in topicIds } ||
                mcqActivity.any { it.topicId !in topicIds }
            ) {
                return ParseResult(null, "Backup is damaged: some records belong to missing topics.")
            }
            ParseResult(
                BackupData(
                    subjects = subjects,
                    topics = topics,
                    sessions = sessions,
                    revisions = revisions,
                    themeMode = (settings["themeMode"] as? String) ?: "System",
                    spacedIntervals = (settings["spacedIntervals"] as? String) ?: "1,3,7,15,30",
                    notificationsEnabled = settings["notificationsEnabled"] != false,
                    plannerItems = plannerItems,
                    mcqActivity = mcqActivity,
                    targets = targets,
                    subjectListPrefs = TopicFilterLogic.decodePrefsMap(
                        settings["subjectListPrefs"] as? String
                    ).filterKeys { it in subjectIds }
                ),
                null
            )
        } catch (e: Exception) {
            ParseResult(null, "Backup file is damaged and cannot be restored. Your current data is unchanged.")
        }
    }

    private fun numLong(value: Any?): Long = (value as Number).toLong()

    private fun numOrDefault(value: Any?, default: Int): Int =
        (value as? Number)?.toInt() ?: default

    private fun str(value: String): String {
        val sb = StringBuilder("\"")
        for (c in value) {
            when (c) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> {
                    if (c.code < 0x20) {
                        sb.append("\\u").append(c.code.toString(16).padStart(4, '0'))
                    } else {
                        sb.append(c)
                    }
                }
            }
        }
        sb.append('"')
        return sb.toString()
    }

    /** Minimal JSON parser producing Map/List/String/Double/Boolean/null. */
    private class JsonParser(private val text: String) {
        private var pos = 0

        fun parseValue(): Any? {
            skipWs()
            val value = readValue()
            skipWs()
            if (pos != text.length) throw IllegalArgumentException("Trailing content")
            return value
        }

        private fun skipWs() {
            while (pos < text.length && text[pos].isWhitespace()) pos++
        }

        private fun readValue(): Any? {
            if (pos >= text.length) throw IllegalArgumentException("Unexpected end")
            return when (text[pos]) {
                '{' -> readObject()
                '[' -> readArray()
                '"' -> readString()
                't' -> { expect("true"); true }
                'f' -> { expect("false"); false }
                'n' -> { expect("null"); null }
                else -> readNumber()
            }
        }

        private fun expect(literal: String) {
            if (!text.startsWith(literal, pos)) throw IllegalArgumentException("Bad literal")
            pos += literal.length
        }

        private fun readObject(): Map<String, Any?> {
            pos++ // {
            val map = LinkedHashMap<String, Any?>()
            skipWs()
            if (pos < text.length && text[pos] == '}') {
                pos++
                return map
            }
            while (true) {
                skipWs()
                val key = readString()
                skipWs()
                if (pos >= text.length || text[pos] != ':') throw IllegalArgumentException("Expected :")
                pos++
                skipWs()
                map[key] = readValue()
                skipWs()
                if (pos >= text.length) throw IllegalArgumentException("Unclosed object")
                when (text[pos]) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return map
                    }
                    else -> throw IllegalArgumentException("Expected , or }")
                }
            }
        }

        private fun readArray(): List<Any?> {
            pos++ // [
            val list = mutableListOf<Any?>()
            skipWs()
            if (pos < text.length && text[pos] == ']') {
                pos++
                return list
            }
            while (true) {
                skipWs()
                list.add(readValue())
                skipWs()
                if (pos >= text.length) throw IllegalArgumentException("Unclosed array")
                when (text[pos]) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        return list
                    }
                    else -> throw IllegalArgumentException("Expected , or ]")
                }
            }
        }

        private fun readString(): String {
            if (text[pos] != '"') throw IllegalArgumentException("Expected string")
            pos++
            val sb = StringBuilder()
            while (pos < text.length) {
                val c = text[pos++]
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= text.length) throw IllegalArgumentException("Bad escape")
                        when (val e = text[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('')
                            'u' -> {
                                if (pos + 4 > text.length) throw IllegalArgumentException("Bad unicode escape")
                                sb.append(text.substring(pos, pos + 4).toInt(16).toChar())
                                pos += 4
                            }
                            else -> throw IllegalArgumentException("Bad escape $e")
                        }
                    }
                    else -> sb.append(c)
                }
            }
            throw IllegalArgumentException("Unclosed string")
        }

        private fun readNumber(): Double {
            val start = pos
            if (pos < text.length && text[pos] == '-') pos++
            while (pos < text.length && (text[pos].isDigit() || text[pos] in ".eE+-")) pos++
            if (start == pos) throw IllegalArgumentException("Bad number")
            return text.substring(start, pos).toDouble()
        }
    }
}
