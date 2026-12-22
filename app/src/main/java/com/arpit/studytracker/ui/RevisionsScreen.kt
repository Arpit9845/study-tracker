package com.arpit.studytracker.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arpit.studytracker.R
import com.arpit.studytracker.data.Revision
import com.arpit.studytracker.data.RevisionStatus
import com.arpit.studytracker.util.Dates
import com.arpit.studytracker.util.StudyLogic
import java.time.LocalDate

@Composable
fun RevisionsScreen(viewModel: StudyViewModel, onOpenTopic: (Long) -> Unit) {
    val subjects by viewModel.subjects.collectAsStateWithLifecycle()
    val topics by viewModel.topics.collectAsStateWithLifecycle()
    val revisions by viewModel.revisions.collectAsStateWithLifecycle()
    val today = remember { LocalDate.now() }
    val numbers = StudyLogic.revisionNumbers(revisions)
    val topicById = topics.associateBy { it.id }
    val subjectById = subjects.associateBy { it.id }

    val overdue = revisions.filter { StudyLogic.isOverdue(it, today) }.sortedBy { it.dueDate }
    val dueToday = revisions.filter { StudyLogic.isDueToday(it, today) }.sortedBy { it.dueDate }
    val upcoming = revisions.filter {
        !it.completed && !StudyLogic.isOverdue(it, today) && !StudyLogic.isDueToday(it, today)
    }.sortedBy { it.dueDate }
    val completed = revisions.filter { it.completed }
        .sortedByDescending { it.completedDate }.take(20)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                "Revisions",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                "${overdue.size} overdue · ${dueToday.size} due today · ${upcoming.size} upcoming",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (revisions.isEmpty()) {
            item {
                EmptyState(
                    title = "No revisions yet",
                    message = "Open a topic and add a revision, or complete a topic to schedule the spaced plan."
                )
            }
        }

        if (overdue.isNotEmpty()) {
            item { SectionTitle("Overdue") }
            items(overdue, key = { it.id }) { revision ->
                val topic = topicById[revision.topicId]
                RevisionRowCard(
                    modifier = Modifier.animateItem(),
                    revision = revision,
                    revisionNumber = numbers[revision.id] ?: 0,
                    topicName = topic?.name ?: "Topic",
                    subjectName = subjectById[topic?.subjectId]?.name ?: "",
                    today = today,
                    onTopicClick = { topic?.let { onOpenTopic(it.id) } },
                    onComplete = { minutes -> viewModel.completeRevision(revision, minutes) },
                    onReschedule = { date -> viewModel.rescheduleRevision(revision, date) },
                    onDelete = { viewModel.deleteRevision(revision) }
                )
            }
        }

        if (dueToday.isNotEmpty()) {
            item { SectionTitle("Due today") }
            items(dueToday, key = { it.id }) { revision ->
                val topic = topicById[revision.topicId]
                RevisionRowCard(
                    modifier = Modifier.animateItem(),
                    revision = revision,
                    revisionNumber = numbers[revision.id] ?: 0,
                    topicName = topic?.name ?: "Topic",
                    subjectName = subjectById[topic?.subjectId]?.name ?: "",
                    today = today,
                    onTopicClick = { topic?.let { onOpenTopic(it.id) } },
                    onComplete = { minutes -> viewModel.completeRevision(revision, minutes) },
                    onReschedule = { date -> viewModel.rescheduleRevision(revision, date) },
                    onDelete = { viewModel.deleteRevision(revision) }
                )
            }
        }

        if (upcoming.isNotEmpty()) {
            item { SectionTitle("Upcoming") }
            items(upcoming, key = { it.id }) { revision ->
                val topic = topicById[revision.topicId]
                RevisionRowCard(
                    modifier = Modifier.animateItem(),
                    revision = revision,
                    revisionNumber = numbers[revision.id] ?: 0,
                    topicName = topic?.name ?: "Topic",
                    subjectName = subjectById[topic?.subjectId]?.name ?: "",
                    today = today,
                    onTopicClick = { topic?.let { onOpenTopic(it.id) } },
                    onComplete = { minutes -> viewModel.completeRevision(revision, minutes) },
                    onReschedule = { date -> viewModel.rescheduleRevision(revision, date) },
                    onDelete = { viewModel.deleteRevision(revision) }
                )
            }
        }

        if (completed.isNotEmpty()) {
            item { SectionTitle("Completed recently") }
            items(completed, key = { it.id }) { revision ->
                val topic = topicById[revision.topicId]
                RevisionRowCard(
                    modifier = Modifier.animateItem(),
                    revision = revision,
                    revisionNumber = numbers[revision.id] ?: 0,
                    topicName = topic?.name ?: "Topic",
                    subjectName = subjectById[topic?.subjectId]?.name ?: "",
                    today = today,
                    onTopicClick = { topic?.let { onOpenTopic(it.id) } },
                    onComplete = { minutes -> viewModel.completeRevision(revision, minutes) },
                    onReschedule = { date -> viewModel.rescheduleRevision(revision, date) },
                    onDelete = { viewModel.deleteRevision(revision) }
                )
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RevisionRowCard(
    revision: Revision,
    revisionNumber: Int,
    topicName: String,
    subjectName: String,
    today: LocalDate,
    onTopicClick: (() -> Unit)? = null,
    onComplete: (Int) -> Unit,
    onReschedule: (LocalDate) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val status = StudyLogic.revisionStatus(revision, today)
    val statusColor = when (status) {
        RevisionStatus.COMPLETED -> Color(0xFF66BB6A)
        RevisionStatus.OVERDUE -> Color(0xFFEF5350)
        else -> Color(0xFFFFA726)
    }
    var showComplete by remember { mutableStateOf(false) }
    var showReschedule by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(R.drawable.ic_calendar),
                    contentDescription = null,
                    tint = statusColor,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .then(if (onTopicClick != null) Modifier.clickable { onTopicClick() } else Modifier)
                ) {
                    Text(
                        topicName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        buildString {
                            if (subjectName.isNotBlank()) append("$subjectName · ")
                            append("Revision $revisionNumber · ")
                            append(
                                if (revision.completed) {
                                    "done ${Dates.formatDisplay(revision.completedDate)}"
                                } else {
                                    "due ${Dates.formatDisplay(revision.dueDate)}"
                                }
                            )
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                DuePill(
                    text = when {
                        status == RevisionStatus.COMPLETED -> "Done"
                        status == RevisionStatus.OVERDUE -> "Overdue"
                        StudyLogic.isDueToday(revision, today) -> "Due today"
                        else -> "Pending"
                    },
                    color = statusColor
                )
            }
            if (!revision.completed) {
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { showComplete = true },
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_check),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Done", maxLines = 1, softWrap = false, fontSize = 13.sp)
                    }
                    OutlinedButton(
                        onClick = { showReschedule = true },
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text("Reschedule", maxLines = 1, softWrap = false, fontSize = 13.sp)
                    }
                    IconButton(onClick = { showDelete = true }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_delete),
                            contentDescription = "Delete revision",
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            } else {
                Spacer(Modifier.height(6.dp))
                Row {
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { showDelete = true }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_delete),
                            contentDescription = "Delete revision",
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }

    if (showComplete) {
        CompleteRevisionDialog(
            topicName = topicName,
            onDismiss = { showComplete = false },
            onComplete = { minutes ->
                onComplete(minutes)
                showComplete = false
            }
        )
    }
    if (showReschedule) {
        DatePickDialog(
            title = "Reschedule revision",
            initial = Dates.parse(revision.dueDate) ?: today.plusDays(1),
            onDismiss = { showReschedule = false },
            onPick = { date ->
                onReschedule(date)
                showReschedule = false
            }
        )
    }
    if (showDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            title = { Text("Delete revision?") },
            text = { Text("Delete Revision $revisionNumber for \"$topicName\"?") },
            confirmButton = {
                Button(onClick = {
                    onDelete()
                    showDelete = false
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { showDelete = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun CompleteRevisionDialog(
    topicName: String,
    onDismiss: () -> Unit,
    onComplete: (Int) -> Unit
) {
    var minutes by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Revision done") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Mark the revision of \"$topicName\" as completed today?")
                OutlinedTextField(
                    value = minutes,
                    onValueChange = { minutes = it.filter { c -> c.isDigit() } },
                    label = { Text("Study minutes (optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "If you enter minutes, they are added to the topic's study time.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(onClick = { onComplete(minutes.toIntOrNull() ?: 0) }) {
                Text("Mark done", maxLines = 1, softWrap = false)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
