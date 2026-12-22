package com.arpit.studytracker.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "subjects")
data class Subject(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorArgb: Long,
    val iconKey: String,
    val createdAt: Long = System.currentTimeMillis()
)

object TopicStatus {
    const val NOT_STARTED = "Not Started"
    const val IN_PROGRESS = "In Progress"
    const val COMPLETED = "Completed"
    val ALL = listOf(NOT_STARTED, IN_PROGRESS, COMPLETED)
}

object VideoStatus {
    const val WATCHED = "Watched"
    const val PARTIAL = "Partially Watched"
    const val NOT_WATCHED = "Not Watched"
    val ALL = listOf(WATCHED, PARTIAL, NOT_WATCHED)
}

/** Topic confidence (v1.2). Null on a topic means "not rated". */
object Confidence {
    const val WEAK = "Weak"
    const val AVERAGE = "Average"
    const val STRONG = "Strong"
    val ALL = listOf(WEAK, AVERAGE, STRONG)

    fun isValid(value: String?): Boolean = value == null || value in ALL
}

@Entity(
    tableName = "topics",
    foreignKeys = [
        ForeignKey(
            entity = Subject::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("subjectId"), Index("parentTopicId")]
)
data class Topic(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subjectId: Long,
    val parentTopicId: Long? = null,
    val name: String,
    val status: String = TopicStatus.NOT_STARTED,
    val videoStatus: String = VideoStatus.NOT_WATCHED,
    val theoryRead: Boolean = false,
    val mcqsAttempted: Boolean = false,
    val mcqCount: Int = 0,
    val mcqCorrect: Int = 0,
    val testCompleted: Boolean = false,
    val testScore: Double? = null,
    val testMaxScore: Double? = null,
    /** ISO date yyyy-MM-dd, or empty when never studied. */
    val lastStudiedDate: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    /** v1.2: Weak / Average / Strong, or null when not rated. */
    val confidence: String? = null,
    /**
     * v1.2: ISO date yyyy-MM-dd when the topic became Completed;
     * null while not completed (and for topics completed before v1.2).
     */
    val completedDate: String? = null
)

/**
 * One study-plan item for a date (v1.2). [topicId] is nullable: custom
 * tasks have no topic, and deleting a topic keeps the plan text
 * (ON DELETE SET NULL).
 */
@Entity(
    tableName = "planner_items",
    foreignKeys = [
        ForeignKey(
            entity = Topic::class,
            parentColumns = ["id"],
            childColumns = ["topicId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("topicId"), Index("date")]
)
data class PlannerItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** ISO date yyyy-MM-dd the item is planned for. */
    val date: String,
    val topicId: Long? = null,
    val title: String,
    val done: Boolean = false,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * One MCQ count change (v1.2). Appended whenever a topic's MCQ counts
 * change: positive deltas for new attempts, negative deltas for
 * corrections, so daily/weekly MCQ totals stay honest.
 */
@Entity(
    tableName = "mcq_activity",
    foreignKeys = [
        ForeignKey(
            entity = Topic::class,
            parentColumns = ["id"],
            childColumns = ["topicId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("topicId"), Index("date")]
)
data class McqActivity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** ISO date yyyy-MM-dd of the change. */
    val date: String,
    val topicId: Long,
    val deltaAttempted: Int,
    val deltaCorrect: Int,
    val createdAt: Long = System.currentTimeMillis()
)

object SessionSource {
    const val TIMER = "Timer"
    const val MANUAL = "Manual"
}

@Entity(
    tableName = "study_sessions",
    foreignKeys = [
        ForeignKey(
            entity = Topic::class,
            parentColumns = ["id"],
            childColumns = ["topicId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("topicId")]
)
data class StudySession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val topicId: Long,
    val startEpochMs: Long,
    val endEpochMs: Long,
    val durationMs: Long,
    /** ISO date yyyy-MM-dd of the session day. */
    val date: String,
    val source: String = SessionSource.TIMER
)

object RevisionStatus {
    const val PENDING = "Pending"
    const val COMPLETED = "Completed"
    const val OVERDUE = "Overdue"
}

@Entity(
    tableName = "revisions",
    foreignKeys = [
        ForeignKey(
            entity = Topic::class,
            parentColumns = ["id"],
            childColumns = ["topicId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("topicId")]
)
data class Revision(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val topicId: Long,
    /** ISO date yyyy-MM-dd. */
    val dueDate: String,
    val completed: Boolean = false,
    /** ISO date yyyy-MM-dd, empty while pending. */
    val completedDate: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

/** Single-row persisted timer state; survives process death. */
@Entity(tableName = "timer_state")
data class TimerState(
    @PrimaryKey val id: Int = 1,
    val topicId: Long = 0,
    val subjectId: Long = 0,
    val isRunning: Boolean = false,
    val isActive: Boolean = false,
    /** Epoch ms when the timer was last (re)started. */
    val resumedAtEpochMs: Long = 0,
    /** Milliseconds accumulated before the current running stretch. */
    val accumulatedMs: Long = 0,
    /** Epoch ms when the session originally started. */
    val sessionStartEpochMs: Long = 0
)

object SubjectIcons {
    val KEYS = listOf(
        "book", "heart", "science", "school", "eye", "medical",
        "bolt", "shield", "star", "palette", "face", "hearing", "bone", "donut"
    )
}

object SubjectPalette {
    val COLORS = listOf(
        0xFF42A5F5, 0xFF66BB6A, 0xFFAB47BC, 0xFFFFA726, 0xFFEF5350,
        0xFF26A69A, 0xFF5C6BC0, 0xFFEC407A, 0xFF8D6E63, 0xFF78909C,
        0xFF9CCC65, 0xFFFFCA28, 0xFF7E57C2, 0xFF29B6F6, 0xFFFF7043,
        0xFF26C6DA, 0xFFD4E157, 0xFF8E24AA, 0xFF00897B
    )
}

object MbbsSeed {
    data class SeedSubject(val name: String, val colorArgb: Long, val iconKey: String)

    val SUBJECTS = listOf(
        SeedSubject("Anatomy", 0xFFEF5350, "bone"),
        SeedSubject("Physiology", 0xFF42A5F5, "heart"),
        SeedSubject("Biochemistry", 0xFFAB47BC, "science"),
        SeedSubject("Pathology", 0xFFEC407A, "donut"),
        SeedSubject("Pharmacology", 0xFF66BB6A, "medical"),
        SeedSubject("Microbiology", 0xFF26A69A, "science"),
        SeedSubject("Forensic Medicine", 0xFF78909C, "shield"),
        SeedSubject("Community Medicine", 0xFF9CCC65, "school"),
        SeedSubject("ENT", 0xFFFFA726, "hearing"),
        SeedSubject("Ophthalmology", 0xFF29B6F6, "eye"),
        SeedSubject("Medicine", 0xFF5C6BC0, "medical"),
        SeedSubject("Surgery", 0xFF26C6DA, "bolt"),
        SeedSubject("Obstetrics & Gynaecology", 0xFFD4E157, "heart"),
        SeedSubject("Paediatrics", 0xFFFFCA28, "face"),
        SeedSubject("Orthopaedics", 0xFF8D6E63, "bone"),
        SeedSubject("Dermatology", 0xFFFF7043, "palette"),
        SeedSubject("Psychiatry", 0xFF7E57C2, "face"),
        SeedSubject("Radiology", 0xFF8E24AA, "donut"),
        SeedSubject("Anaesthesia", 0xFF00897B, "star")
    )
}
