package com.arpit.studytracker.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arpit.studytracker.R
import com.arpit.studytracker.data.TopicStatus
import com.arpit.studytracker.util.Dates
import com.arpit.studytracker.util.StudyLogic

/** All Weak-confidence topics grouped by subject (v1.2). */
@Composable
fun WeakTopicsScreen(
    viewModel: StudyViewModel,
    onBack: () -> Unit,
    onOpenTopic: (Long) -> Unit
) {
    val subjects by viewModel.subjects.collectAsStateWithLifecycle()
    val topics by viewModel.topics.collectAsStateWithLifecycle()
    val subjectNameById = subjects.associate { it.id to it.name }
    val subjectColorById = subjects.associate { it.id to it.colorArgb }
    val grouped = StudyLogic.weakTopicsGrouped(topics, subjectNameById)
    val weakCount = topics.count { it.confidence == "Weak" }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(
                        painter = painterResource(R.drawable.ic_back),
                        contentDescription = "Back",
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Weak topics",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        if (weakCount == 0) {
                            "Topics you rate Weak will collect here"
                        } else {
                            "${StudyLogic.countLabel(weakCount, "topic")} to strengthen"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                ConfidenceDot("Weak")
            }
        }

        if (grouped.isEmpty()) {
            item {
                EmptyState(
                    title = "No weak topics",
                    message = "Open any topic and set its confidence to Weak — it will appear here for focused revision."
                )
            }
        } else {
            grouped.forEach { (subjectName, weakTopics) ->
                item(key = "head-$subjectName") {
                    Text(
                        "$subjectName · ${StudyLogic.countLabel(weakTopics.size, "topic")}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(weakTopics, key = { it.id }) { topic ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem()
                            .clickable { onOpenTopic(topic.id) },
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ConfidenceDot(topic.confidence)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    topic.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    buildString {
                                        append(topic.status)
                                        append(" · last studied ")
                                        append(
                                            if (topic.lastStudiedDate.isBlank()) {
                                                "never"
                                            } else {
                                                Dates.formatDisplay(topic.lastStudiedDate)
                                            }
                                        )
                                        if (topic.parentTopicId != null) append(" · subtopic")
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            ColorDot(subjectColorById[topic.subjectId] ?: 0xFF42A5F5)
                            Spacer(Modifier.width(8.dp))
                            DuePill(
                                topic.status,
                                when (topic.status) {
                                    TopicStatus.COMPLETED -> Color(0xFF66BB6A)
                                    TopicStatus.IN_PROGRESS -> Color(0xFF42A5F5)
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}
