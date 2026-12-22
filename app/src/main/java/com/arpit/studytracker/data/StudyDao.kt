package com.arpit.studytracker.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface StudyDao {

    @Query("SELECT * FROM subjects ORDER BY name COLLATE NOCASE")
    fun observeSubjects(): Flow<List<Subject>>

    @Query("SELECT * FROM subjects ORDER BY name COLLATE NOCASE")
    suspend fun getSubjects(): List<Subject>

    @Insert
    suspend fun insertSubject(subject: Subject): Long

    @Update
    suspend fun updateSubject(subject: Subject)

    @Delete
    suspend fun deleteSubject(subject: Subject)

    @Query("SELECT * FROM topics ORDER BY name COLLATE NOCASE")
    fun observeTopics(): Flow<List<Topic>>

    @Query("SELECT * FROM topics ORDER BY name COLLATE NOCASE")
    suspend fun getTopics(): List<Topic>

    @Insert
    suspend fun insertTopic(topic: Topic): Long

    @Update
    suspend fun updateTopic(topic: Topic)

    @Delete
    suspend fun deleteTopic(topic: Topic)

    @Query("SELECT * FROM study_sessions ORDER BY startEpochMs DESC")
    fun observeSessions(): Flow<List<StudySession>>

    @Query("SELECT * FROM study_sessions ORDER BY startEpochMs DESC")
    suspend fun getSessions(): List<StudySession>

    @Insert
    suspend fun insertSession(session: StudySession): Long

    @Delete
    suspend fun deleteSession(session: StudySession)

    @Query("SELECT * FROM revisions ORDER BY dueDate ASC, id ASC")
    fun observeRevisions(): Flow<List<Revision>>

    @Query("SELECT * FROM revisions ORDER BY dueDate ASC, id ASC")
    suspend fun getRevisions(): List<Revision>

    @Insert
    suspend fun insertRevision(revision: Revision): Long

    @Update
    suspend fun updateRevision(revision: Revision)

    @Delete
    suspend fun deleteRevision(revision: Revision)

    @Query("SELECT * FROM topics WHERE id = :topicId")
    suspend fun getTopicById(topicId: Long): Topic?

    // ---------- Planner (v1.2) ----------

    @Query("SELECT * FROM planner_items ORDER BY date ASC, sortOrder ASC, createdAt ASC, id ASC")
    fun observePlannerItems(): Flow<List<PlannerItem>>

    @Query("SELECT * FROM planner_items ORDER BY date ASC, sortOrder ASC, createdAt ASC, id ASC")
    suspend fun getPlannerItems(): List<PlannerItem>

    @Insert
    suspend fun insertPlannerItem(item: PlannerItem): Long

    @Update
    suspend fun updatePlannerItem(item: PlannerItem)

    @Delete
    suspend fun deletePlannerItem(item: PlannerItem)

    // ---------- MCQ activity (v1.2) ----------

    @Query("SELECT * FROM mcq_activity ORDER BY date ASC, createdAt ASC, id ASC")
    fun observeMcqActivity(): Flow<List<McqActivity>>

    @Query("SELECT * FROM mcq_activity ORDER BY date ASC, createdAt ASC, id ASC")
    suspend fun getMcqActivity(): List<McqActivity>

    @Insert
    suspend fun insertMcqActivity(activity: McqActivity): Long

    @Query("SELECT * FROM timer_state WHERE id = 1")
    fun observeTimerState(): Flow<TimerState?>

    @Query("SELECT * FROM timer_state WHERE id = 1")
    suspend fun getTimerState(): TimerState?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveTimerState(state: TimerState)

    @Query("DELETE FROM subjects")
    suspend fun deleteAllSubjects()

    @Query("DELETE FROM topics")
    suspend fun deleteAllTopics()

    @Query("DELETE FROM study_sessions")
    suspend fun deleteAllSessions()

    @Query("DELETE FROM revisions")
    suspend fun deleteAllRevisions()

    @Query("DELETE FROM timer_state")
    suspend fun deleteTimerState()

    @Query("DELETE FROM planner_items")
    suspend fun deleteAllPlannerItems()

    @Query("DELETE FROM mcq_activity")
    suspend fun deleteAllMcqActivity()
}
