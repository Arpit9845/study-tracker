package com.arpit.studytracker.util

import com.arpit.studytracker.data.Subject
import com.arpit.studytracker.data.Topic

/** Global search over subjects, topics and subtopics (name + topic notes). */
object SearchLogic {

    data class TopicHit(
        val topic: Topic,
        val subjectName: String,
        /** True when the match came from the notes rather than the name. */
        val matchedInNotes: Boolean
    )

    data class Results(
        val subjects: List<Subject>,
        val topics: List<TopicHit>
    ) {
        val isEmpty: Boolean get() = subjects.isEmpty() && topics.isEmpty()
    }

    fun search(query: String, subjects: List<Subject>, topics: List<Topic>): Results {
        val q = query.trim()
        if (q.isEmpty()) return Results(emptyList(), emptyList())
        val subjectById = subjects.associateBy { it.id }
        val subjectHits = subjects
            .filter { it.name.contains(q, ignoreCase = true) }
            .sortedBy { it.name.lowercase() }
        val topicHits = topics
            .filter { topic ->
                topic.name.contains(q, ignoreCase = true) ||
                    topic.notes.contains(q, ignoreCase = true)
            }
            .map { topic ->
                TopicHit(
                    topic = topic,
                    subjectName = subjectById[topic.subjectId]?.name ?: "",
                    matchedInNotes = !topic.name.contains(q, ignoreCase = true) &&
                        topic.notes.contains(q, ignoreCase = true)
                )
            }
            .sortedBy { it.topic.name.lowercase() }
        return Results(subjectHits, topicHits)
    }
}
