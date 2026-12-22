package com.arpit.studytracker.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arpit.studytracker.R
import com.arpit.studytracker.data.Subject
import com.arpit.studytracker.data.SubjectIcons
import com.arpit.studytracker.data.SubjectPalette
import com.arpit.studytracker.data.Topic
import com.arpit.studytracker.data.TopicStatus
import com.arpit.studytracker.data.VideoStatus
import com.arpit.studytracker.util.Dates
import com.arpit.studytracker.util.StudyLogic
import com.arpit.studytracker.util.TopicFilterLogic
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

// ---------------- Subjects list ----------------

@Composable
fun SubjectsScreen(
    viewModel: StudyViewModel,
    onOpenSubject: (Long) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenWeakTopics: () -> Unit = {}
) {
    val subjects by viewModel.subjects.collectAsStateWithLifecycle()
    val topics by viewModel.topics.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    var showAdd by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Subjects",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onOpenSearch) {
                    Icon(
                        painter = painterResource(R.drawable.ic_search),
                        contentDescription = "Search subjects and topics",
                        modifier = Modifier.size(26.dp)
                    )
                }
                Button(onClick = { showAdd = true }) {
                    Icon(
                        painter = painterResource(R.drawable.ic_add),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Add", maxLines = 1, softWrap = false)
                }
            }
            Spacer(Modifier.height(10.dp))
            val weakCount = topics.count { it.confidence == "Weak" }
            OutlinedButton(
                onClick = onOpenWeakTopics,
                modifier = Modifier.fillMaxWidth()
            ) {
                ConfidenceDot("Weak")
                Spacer(Modifier.width(8.dp))
                Text(
                    "Weak topics ($weakCount)",
                    maxLines = 1, softWrap = false, fontSize = 13.sp
                )
            }
        }
        if (subjects.isEmpty()) {
            item {
                EmptyState(
                    title = "No subjects yet",
                    message = "Tap Add to create your first subject."
                )
            }
        } else {
            items(subjects, key = { it.id }) { subject ->
                val subjectTopics = topics.filter { it.subjectId == subject.id }
                val ids = subjectTopics.map { it.id }.toSet()
                val percent = StudyLogic.completionPercent(subjectTopics)
                val ms = StudyLogic.subjectDurationMs(ids, sessions)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                        .clickable { onOpenSubject(subject.id) },
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SubjectIconTile(subject.iconKey, subject.colorArgb)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    subject.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${StudyLogic.countLabel(subjectTopics.size, "topic")} · ${StudyLogic.formatDuration(ms)} studied",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                "$percent%",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color(subject.colorArgb)
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        SubjectProgressBar(
                            StudyLogic.completionFraction(subjectTopics),
                            subject.colorArgb
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showAdd) {
        SubjectEditorDialog(
            initial = null,
            onDismiss = { showAdd = false },
            onSave = {
                viewModel.saveSubject(it)
                showAdd = false
            }
        )
    }
}

// ---------------- Subject detail ----------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SubjectDetailScreen(
    viewModel: StudyViewModel,
    subjectId: Long,
    onBack: () -> Unit,
    onOpenTopic: (Long) -> Unit
) {
    val subjects by viewModel.subjects.collectAsStateWithLifecycle()
    val topics by viewModel.topics.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val subject = subjects.firstOrNull { it.id == subjectId }
    var showEdit by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var showAddTopic by remember { mutableStateOf(false) }

    if (subject == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp)
        ) {
            Text("Subject not found.")
            Spacer(Modifier.height(12.dp))
            Button(onClick = onBack) { Text("Back") }
        }
        return
    }

    val subjectTopics = topics.filter { it.subjectId == subject.id }
    val percent = StudyLogic.completionPercent(subjectTopics)
    // v1.3: filter dimension + sort, remembered per subject. Value
    // selections start at All each time the subject is opened.
    var listPrefs by remember(subjectId) {
        mutableStateOf(viewModel.subjectListPrefs(subjectId))
    }
    var selectedValues by remember(subjectId) { mutableStateOf<Set<String>>(emptySet()) }
    val durationsMs = remember(subjectTopics, sessions) {
        subjectTopics.associate { it.id to StudyLogic.topicDurationMs(it.id, sessions) }
    }
    val matchingCount = TopicFilterLogic
        .matchingTopics(subjectTopics, listPrefs.dimension, selectedValues).size
    val rows = TopicFilterLogic.buildRows(
        subjectTopics, durationsMs, listPrefs.dimension, selectedValues, listPrefs.sort
    )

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
                SubjectIconTile(subject.iconKey, subject.colorArgb)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    // Long subject names wrap to two lines instead of
                    // truncating ("Obstetrics & Gynaecology").
                    Text(
                        subject.name,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "$percent% complete · ${StudyLogic.countLabel(subjectTopics.size, "topic")}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { showEdit = true }) {
                    Icon(
                        painter = painterResource(R.drawable.ic_edit),
                        contentDescription = "Edit subject",
                        modifier = Modifier.size(22.dp)
                    )
                }
                IconButton(onClick = { showDelete = true }) {
                    Icon(
                        painter = painterResource(R.drawable.ic_delete),
                        contentDescription = "Delete subject",
                        modifier = Modifier.size(22.dp),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            SubjectProgressBar(StudyLogic.completionFraction(subjectTopics), subject.colorArgb)
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { showAddTopic = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_add),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("Add topic", maxLines = 1, softWrap = false)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Filter by",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            // v1.3.1: single horizontally scrollable line (was a wrapping
            // FlowRow that took two lines and pushed the topics down).
            val dimensionRowState = rememberLazyListState()
            LaunchedEffect(listPrefs.dimension) {
                val index = TopicFilterLogic.Dimension.entries.indexOf(listPrefs.dimension)
                if (index >= 0) dimensionRowState.animateScrollToItem(index)
            }
            LazyRow(
                state = dimensionRowState,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(TopicFilterLogic.Dimension.entries, key = { it.name }) { dimension ->
                    FilterChip(
                        selected = listPrefs.dimension == dimension,
                        onClick = {
                            if (listPrefs.dimension != dimension) {
                                val updated = listPrefs.copy(dimension = dimension)
                                listPrefs = updated
                                selectedValues = emptySet()
                                viewModel.setSubjectListPrefs(subjectId, updated)
                            }
                        },
                        label = {
                            Text(
                                dimension.label,
                                fontSize = 12.sp, maxLines = 1, softWrap = false
                            )
                        }
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "all") {
                    FilterChip(
                        selected = selectedValues.isEmpty(),
                        onClick = { selectedValues = emptySet() },
                        label = { Text("All", fontSize = 12.sp, maxLines = 1, softWrap = false) }
                    )
                }
                items(
                    TopicFilterLogic.filterValues(listPrefs.dimension),
                    key = { "${listPrefs.dimension.name}-$it" }
                ) { value ->
                    FilterChip(
                        selected = value in selectedValues,
                        onClick = {
                            selectedValues =
                                if (value in selectedValues) selectedValues - value
                                else selectedValues + value
                        },
                        label = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (value == "Weak" || value == "Average" || value == "Strong") {
                                    ConfidenceDot(value)
                                    Spacer(Modifier.width(6.dp))
                                }
                                Text(value, fontSize = 12.sp, maxLines = 1, softWrap = false)
                            }
                        }
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Sort",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            val sortRowState = rememberLazyListState()
            LaunchedEffect(listPrefs.sort) {
                val index = TopicFilterLogic.Sort.entries.indexOf(listPrefs.sort)
                if (index >= 0) sortRowState.animateScrollToItem(index)
            }
            LazyRow(
                state = sortRowState,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(TopicFilterLogic.Sort.entries, key = { it.name }) { sort ->
                    FilterChip(
                        selected = listPrefs.sort == sort,
                        onClick = {
                            if (listPrefs.sort != sort) {
                                val updated = listPrefs.copy(sort = sort)
                                listPrefs = updated
                                viewModel.setSubjectListPrefs(subjectId, updated)
                            }
                        },
                        label = {
                            Text(
                                sort.label,
                                fontSize = 12.sp, maxLines = 1, softWrap = false
                            )
                        }
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                if (selectedValues.isEmpty()) {
                    StudyLogic.countLabel(matchingCount, "topic")
                } else {
                    "${StudyLogic.countLabel(matchingCount, "topic")} of ${subjectTopics.size}"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (subjectTopics.isEmpty()) {
            item {
                EmptyState(
                    title = "No topics yet",
                    message = "Add topics for ${subject.name} to start tracking."
                )
            }
        } else if (rows.isEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    EmptyState(
                        title = "No topics match this filter",
                        message = "No topics in ${subject.name} match the selected " +
                            "${listPrefs.dimension.label} filter."
                    )
                    Button(
                        onClick = { selectedValues = emptySet() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Clear filter", maxLines = 1, softWrap = false)
                    }
                }
            }
        } else {
            itemsIndexed(
                rows,
                key = { index, row ->
                    when (row) {
                        is TopicFilterLogic.Row.GroupHeader -> "group-$index-${row.value}"
                        is TopicFilterLogic.Row.ParentHeader -> "parent-$index-${row.parent.id}"
                        is TopicFilterLogic.Row.TopicRow -> "topic-$index-${row.topic.id}"
                    }
                }
            ) { _, row ->
                when (row) {
                    is TopicFilterLogic.Row.GroupHeader -> {
                        Row(
                            modifier = Modifier
                                .animateItem()
                                .padding(top = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (row.value == "Weak" || row.value == "Average" || row.value == "Strong") {
                                ConfidenceDot(row.value)
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(
                                row.value,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                StudyLogic.countLabel(row.count, "topic"),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    is TopicFilterLogic.Row.ParentHeader -> {
                        Row(
                            modifier = Modifier
                                .animateItem()
                                .clickable { onOpenTopic(row.parent.id) }
                                .padding(start = 4.dp, top = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ColorDot(subject.colorArgb)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                row.parent.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "· parent topic",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    is TopicFilterLogic.Row.TopicRow -> {
                        Box(
                            modifier = Modifier
                                .animateItem()
                                .padding(start = if (row.isSubtopic) 24.dp else 0.dp)
                        ) {
                            TopicRowCard(
                                topic = row.topic,
                                durationMs = durationsMs[row.topic.id] ?: 0L,
                                subjectColor = subject.colorArgb,
                                isSubtopic = row.isSubtopic,
                                dimension = listPrefs.dimension,
                                onClick = { onOpenTopic(row.topic.id) },
                                onQuickStatus = { status ->
                                    viewModel.setTopicStatus(row.topic, status)
                                }
                            )
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showEdit) {
        SubjectEditorDialog(
            initial = subject,
            onDismiss = { showEdit = false },
            onSave = {
                viewModel.saveSubject(it)
                showEdit = false
            }
        )
    }
    if (showAddTopic) {
        TopicEditorDialog(
            viewModel = viewModel,
            initial = null,
            presetSubjectId = subject.id,
            onDismiss = { showAddTopic = false },
            onSave = {
                viewModel.saveTopic(it)
                showAddTopic = false
            }
        )
    }
    if (showDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            title = { Text("Delete subject?") },
            text = {
                Text(
                    "Delete \"${subject.name}\" and all its topics, study sessions and revisions? " +
                        "This cannot be undone."
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.deleteSubject(subject)
                    showDelete = false
                    onBack()
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { showDelete = false }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TopicRowCard(
    topic: Topic,
    durationMs: Long,
    subjectColor: Long,
    isSubtopic: Boolean,
    onClick: () -> Unit,
    onQuickStatus: (String) -> Unit,
    // v1.3: the top-right pill reflects the active filter dimension.
    // Topic detail keeps the default Status badge.
    dimension: TopicFilterLogic.Dimension = TopicFilterLogic.Dimension.STATUS
) {
    val badge = TopicFilterLogic.badgeFor(topic, dimension)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ColorDot(subjectColor)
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
                        TopicFilterLogic.subtitleFor(topic, durationMs, dimension),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                // Under the Confidence dimension the badge carries the
                // dot itself; other dimensions keep the dot beside it.
                if (dimension != TopicFilterLogic.Dimension.CONFIDENCE &&
                    topic.confidence != null
                ) {
                    ConfidenceDot(topic.confidence)
                    Spacer(Modifier.width(6.dp))
                }
                TopicBadgePill(badge)
            }
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TopicStatus.ALL.forEach { status ->
                    FilterChip(
                        selected = topic.status == status,
                        onClick = { onQuickStatus(status) },
                        label = {
                            Text(
                                status,
                                fontSize = 11.sp,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    )
                }
            }
        }
    }
}

// ---------------- Topic detail ----------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TopicDetailScreen(
    viewModel: StudyViewModel,
    topicId: Long,
    onBack: () -> Unit,
    onOpenTimer: () -> Unit,
    onOpenTopic: (Long) -> Unit,
    onDeleted: () -> Unit
) {
    val subjects by viewModel.subjects.collectAsStateWithLifecycle()
    val topics by viewModel.topics.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val revisions by viewModel.revisions.collectAsStateWithLifecycle()
    val topic = topics.firstOrNull { it.id == topicId }
    var showEdit by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var showManual by remember { mutableStateOf(false) }
    var showAddSubtopic by remember { mutableStateOf(false) }
    var showAddRevision by remember { mutableStateOf(false) }
    var showSpacedConfirm by remember { mutableStateOf(false) }
    // MCQ quick-entry fields. Keyed on the topic's stored counts so
    // turning the toggle back ON restores the retained numbers.
    var mcqAttemptedText by remember(topicId, topic?.mcqsAttempted, topic?.mcqCount) {
        mutableStateOf((topic?.mcqCount ?: 0).toString())
    }
    var mcqCorrectText by remember(topicId, topic?.mcqsAttempted, topic?.mcqCorrect) {
        mutableStateOf((topic?.mcqCorrect ?: 0).toString())
    }
    var mcqError by remember(topicId) { mutableStateOf<String?>(null) }
    var mcqSaved by remember(topicId) { mutableStateOf(false) }

    if (topic == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp)
        ) {
            Text("Topic not found.")
            Spacer(Modifier.height(12.dp))
            Button(onClick = onBack) { Text("Back") }
        }
        return
    }

    val subject = subjects.firstOrNull { it.id == topic.subjectId }
    val parent = topics.firstOrNull { it.id == topic.parentTopicId }
    val subtopics = topics.filter { it.parentTopicId == topic.id }
    val topicSessions = sessions.filter { it.topicId == topic.id }
    val durationMs = topicSessions.sumOf { it.durationMs }
    val topicRevisions = revisions.filter { it.topicId == topic.id }
    val numbers = StudyLogic.revisionNumbers(revisions)
    val accuracy = StudyLogic.accuracyPercent(topic.mcqCount, topic.mcqCorrect)
    val today = LocalDate.now()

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
                        topic.name,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        buildString {
                            append(subject?.name ?: "")
                            if (parent != null) append(" · subtopic of ${parent.name}")
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { showEdit = true }) {
                    Icon(
                        painter = painterResource(R.drawable.ic_edit),
                        contentDescription = "Edit topic",
                        modifier = Modifier.size(22.dp)
                    )
                }
                IconButton(onClick = { showDelete = true }) {
                    Icon(
                        painter = painterResource(R.drawable.ic_delete),
                        contentDescription = "Delete topic",
                        modifier = Modifier.size(22.dp),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        item {
            // FlowRow keeps "Study now" / "Add time" / "Subtopic" fully
            // visible instead of truncating them in fixed-width thirds.
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onOpenTimer,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_play),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Study now", maxLines = 1, softWrap = false, fontSize = 13.sp)
                }
                OutlinedButton(
                    onClick = { showManual = true },
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text("Add time", maxLines = 1, softWrap = false, fontSize = 13.sp)
                }
                if (topic.parentTopicId == null) {
                    OutlinedButton(
                        onClick = { showAddSubtopic = true },
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Text("Subtopic", maxLines = 1, softWrap = false, fontSize = 13.sp)
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Details", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    LabelValueRow("Status", topic.status)
                    LabelValueRow("Confidence", topic.confidence ?: "Not rated")
                    if (topic.completedDate != null) {
                        LabelValueRow("Completed on", Dates.formatDisplay(topic.completedDate))
                    }
                    LabelValueRow("Study time", StudyLogic.formatDuration(durationMs))
                    LabelValueRow("Video lecture", topic.videoStatus)
                    LabelValueRow("Theory read", if (topic.theoryRead) "Yes" else "No")
                    LabelValueRow(
                        "MCQs",
                        if (topic.mcqsAttempted) {
                            if (topic.mcqCount > 0) {
                                "${topic.mcqCorrect}/${topic.mcqCount}" +
                                    if (accuracy != null) " · $accuracy% accurate" else ""
                            } else {
                                "Attempted · 0 recorded"
                            }
                        } else {
                            "Not attempted"
                        }
                    )
                    LabelValueRow(
                        "Test",
                        if (topic.testCompleted) {
                            val score = topic.testScore
                            val max = topic.testMaxScore
                            when {
                                score != null && max != null -> "Done · ${fmtScore(score)}/${fmtScore(max)}"
                                score != null -> "Done · ${fmtScore(score)}"
                                else -> "Done"
                            }
                        } else {
                            "Not done"
                        }
                    )
                    LabelValueRow(
                        "Last studied",
                        if (topic.lastStudiedDate.isBlank()) "Never" else Dates.formatDisplay(topic.lastStudiedDate)
                    )
                    LabelValueRow(
                        "Revisions done",
                        StudyLogic.completedRevisionCount(topic.id, revisions).toString()
                    )
                    LabelValueRow(
                        "Last revision",
                        StudyLogic.lastRevisionDate(topic.id, revisions)
                            ?.let { Dates.formatDisplay(it) } ?: "—"
                    )
                    LabelValueRow(
                        "Next revision",
                        StudyLogic.nextRevisionDate(topic.id, revisions)
                            ?.let { Dates.formatDisplay(it) } ?: "—"
                    )
                    if (topic.notes.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text("Notes", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(topic.notes, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Quick update", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text("Status", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TopicStatus.ALL.forEach { status ->
                            FilterChip(
                                selected = topic.status == status,
                                onClick = {
                                    if (status == TopicStatus.COMPLETED &&
                                        topic.status != TopicStatus.COMPLETED
                                    ) {
                                        showSpacedConfirm = true
                                    } else {
                                        viewModel.setTopicStatus(topic, status)
                                    }
                                },
                                label = { Text(status, fontSize = 12.sp, maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Video lecture", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VideoStatus.ALL.forEach { video ->
                            FilterChip(
                                selected = topic.videoStatus == video,
                                onClick = { viewModel.updateTopicQuick(topic.copy(videoStatus = video)) },
                                label = {
                                    Text(
                                        when (video) {
                                            VideoStatus.PARTIAL -> "Partial"
                                            VideoStatus.NOT_WATCHED -> "Not watched"
                                            else -> "Watched"
                                        },
                                        fontSize = 12.sp, maxLines = 1, softWrap = false
                                    )
                                }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Theory read", modifier = Modifier.weight(1f))
                        Switch(
                            checked = topic.theoryRead,
                            onCheckedChange = { viewModel.updateTopicQuick(topic.copy(theoryRead = it)) }
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("MCQs attempted", modifier = Modifier.weight(1f))
                        Switch(
                            checked = topic.mcqsAttempted,
                            onCheckedChange = { checked ->
                                // OFF keeps the entered counts stored but
                                // excludes them from every total; ON
                                // restores them.
                                mcqError = null
                                mcqSaved = false
                                viewModel.updateTopicQuick(topic.copy(mcqsAttempted = checked))
                            }
                        )
                    }
                    AnimatedVisibility(
                        visible = topic.mcqsAttempted,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = mcqAttemptedText,
                                    onValueChange = {
                                        mcqAttemptedText = it.filter { c -> c.isDigit() }
                                        mcqSaved = false
                                    },
                                    label = { Text("MCQs attempted") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = mcqCorrectText,
                                    onValueChange = {
                                        mcqCorrectText = it.filter { c -> c.isDigit() }
                                        mcqSaved = false
                                    },
                                    label = { Text("Correct") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (mcqError != null) {
                                Text(mcqError!!, color = MaterialTheme.colorScheme.error)
                            }
                            if (mcqSaved) {
                                Text(
                                    "MCQs saved.",
                                    color = MaterialTheme.colorScheme.primary,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            Button(onClick = {
                                val attempted = mcqAttemptedText.toIntOrNull() ?: 0
                                val correct = mcqCorrectText.toIntOrNull() ?: 0
                                if (!StudyLogic.isValidMcq(attempted, correct)) {
                                    mcqError = "Correct answers cannot be more than MCQs attempted"
                                    mcqSaved = false
                                } else {
                                    mcqError = null
                                    viewModel.updateTopicQuick(
                                        topic.copy(
                                            mcqsAttempted = true,
                                            mcqCount = attempted,
                                            mcqCorrect = correct
                                        )
                                    )
                                    mcqSaved = true
                                }
                            }) {
                                Text("Save MCQs", maxLines = 1, softWrap = false, fontSize = 13.sp)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Confidence", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    ConfidenceSelector(
                        selected = topic.confidence,
                        onSelect = { confidence ->
                            viewModel.setTopicConfidence(topic, confidence)
                        }
                    )
                }
            }
        }

        if (subtopics.isNotEmpty()) {
            item { SectionTitle("Subtopics") }
            items(subtopics, key = { it.id }) { sub ->
                Box(modifier = Modifier.animateItem()) {
                TopicRowCard(
                    topic = sub,
                    durationMs = StudyLogic.topicDurationMs(sub.id, sessions),
                    subjectColor = subject?.colorArgb ?: 0xFF42A5F5,
                    isSubtopic = true,
                    onClick = { onOpenTopic(sub.id) },
                    onQuickStatus = { status -> viewModel.setTopicStatus(sub, status) }
                )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionTitle("Revisions", modifier = Modifier.weight(1f))
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { showAddRevision = true },
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text("Add revision", maxLines = 1, softWrap = false, fontSize = 13.sp)
                }
                OutlinedButton(
                    onClick = { viewModel.scheduleSpacedRevisions(topic.id, today) },
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text("Spaced plan", maxLines = 1, softWrap = false, fontSize = 13.sp)
                }
            }
        }
        if (topicRevisions.isEmpty()) {
            item {
                EmptyState(
                    title = "No revisions scheduled",
                    message = "Add a revision date or use the spaced plan (1, 3, 7, 15, 30 days)."
                )
            }
        } else {
            items(topicRevisions.sortedBy { it.dueDate }, key = { it.id }) { revision ->
                Box(modifier = Modifier.animateItem()) {
                RevisionRowCard(
                    revision = revision,
                    revisionNumber = numbers[revision.id] ?: 0,
                    topicName = topic.name,
                    subjectName = subject?.name ?: "",
                    today = today,
                    onComplete = { minutes -> viewModel.completeRevision(revision, minutes) },
                    onReschedule = { date -> viewModel.rescheduleRevision(revision, date) },
                    onDelete = { viewModel.deleteRevision(revision) }
                )
                }
            }
        }

        item { SectionTitle("Study sessions") }
        if (topicSessions.isEmpty()) {
            item {
                EmptyState(
                    title = "No sessions yet",
                    message = "Use the timer or Add time to record study sessions."
                )
            }
        } else {
            items(topicSessions, key = { it.id }) { session ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_timer),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                StudyLogic.formatDuration(session.durationMs),
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "${Dates.formatDisplay(session.date)} · ${session.source}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { viewModel.deleteSession(session) }) {
                            Icon(
                                painter = painterResource(R.drawable.ic_delete),
                                contentDescription = "Delete session",
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showEdit) {
        TopicEditorDialog(
            viewModel = viewModel,
            initial = topic,
            presetSubjectId = topic.subjectId,
            onDismiss = { showEdit = false },
            onSave = {
                viewModel.saveTopic(it)
                showEdit = false
            }
        )
    }
    if (showAddSubtopic) {
        TopicEditorDialog(
            viewModel = viewModel,
            initial = null,
            presetSubjectId = topic.subjectId,
            presetParentId = topic.id,
            onDismiss = { showAddSubtopic = false },
            onSave = {
                viewModel.saveTopic(it)
                showAddSubtopic = false
            }
        )
    }
    if (showManual) {
        ManualTimeDialog(
            onDismiss = { showManual = false },
            onSave = { date, durationMs ->
                viewModel.addManualSession(topic.id, date, durationMs)
                showManual = false
            }
        )
    }
    if (showAddRevision) {
        DatePickDialog(
            title = "Revision date",
            initial = today.plusDays(1),
            onDismiss = { showAddRevision = false },
            onPick = { date ->
                viewModel.addRevision(topic.id, date)
                showAddRevision = false
            }
        )
    }
    if (showSpacedConfirm) {
        AlertDialog(
            onDismissRequest = { showSpacedConfirm = false },
            title = { Text("Topic completed") },
            text = {
                Text(
                    "Schedule spaced revisions at ${viewModel.spacedIntervals.value} days from today?"
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.setTopicStatus(topic, TopicStatus.COMPLETED, scheduleSpaced = true)
                    showSpacedConfirm = false
                }) { Text("Schedule", maxLines = 1, softWrap = false, fontSize = 13.sp) }
            },
            dismissButton = {
                TextButton(onClick = {
                    viewModel.setTopicStatus(topic, TopicStatus.COMPLETED, scheduleSpaced = false)
                    showSpacedConfirm = false
                }) { Text("Just complete", maxLines = 1, softWrap = false, fontSize = 13.sp) }
            }
        )
    }
    if (showDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            title = { Text("Delete topic?") },
            text = {
                Text(
                    "Delete \"${topic.name}\" with its sessions and revisions? Subtopics will be kept as normal topics."
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.deleteTopic(topic)
                    showDelete = false
                    onDeleted()
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { showDelete = false }) { Text("Cancel") }
            }
        )
    }
}

private fun fmtScore(value: Double): String =
    if (value == value.toLong().toDouble()) value.toLong().toString() else "%.1f".format(value)

// ---------------- Editors ----------------

@Composable
fun SubjectEditorDialog(
    initial: Subject?,
    onDismiss: () -> Unit,
    onSave: (Subject) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var color by remember { mutableStateOf(initial?.colorArgb ?: SubjectPalette.COLORS[0]) }
    var iconKey by remember { mutableStateOf(initial?.iconKey ?: "book") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add subject" else "Edit subject") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Subject name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Colour", fontWeight = FontWeight.Bold)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SubjectPalette.COLORS.chunked(6).forEach { rowColors ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            rowColors.forEach { c ->
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(Color(c))
                                        .clickable { color = c },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (color == c) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_check),
                                            contentDescription = "Selected",
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Text("Icon", fontWeight = FontWeight.Bold)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SubjectIcons.KEYS.chunked(6).forEach { rowKeys ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            rowKeys.forEach { key ->
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (iconKey == key) {
                                                Color(color).copy(alpha = 0.3f)
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant
                                            }
                                        )
                                        .clickable { iconKey = key },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        painter = painterResource(subjectIconRes(key)),
                                        contentDescription = key,
                                        tint = Color(color),
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                if (error != null) {
                    Text(error!!, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (name.isBlank()) {
                    error = "Enter a subject name"
                } else {
                    onSave(
                        (initial ?: Subject(name = "", colorArgb = color, iconKey = iconKey))
                            .copy(name = name.trim(), colorArgb = color, iconKey = iconKey)
                    )
                }
            }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TopicEditorDialog(
    viewModel: StudyViewModel,
    initial: Topic?,
    presetSubjectId: Long?,
    presetParentId: Long? = null,
    onDismiss: () -> Unit,
    onSave: (Topic) -> Unit
) {
    val subjects by viewModel.subjects.collectAsStateWithLifecycle()
    val topics by viewModel.topics.collectAsStateWithLifecycle()

    var name by remember { mutableStateOf(initial?.name ?: "") }
    var subjectId by remember {
        mutableStateOf(initial?.subjectId ?: presetSubjectId ?: subjects.firstOrNull()?.id ?: 0L)
    }
    var parentId by remember { mutableStateOf(initial?.parentTopicId ?: presetParentId) }
    var status by remember { mutableStateOf(initial?.status ?: TopicStatus.NOT_STARTED) }
    var video by remember { mutableStateOf(initial?.videoStatus ?: VideoStatus.NOT_WATCHED) }
    var theory by remember { mutableStateOf(initial?.theoryRead ?: false) }
    var mcqDone by remember { mutableStateOf(initial?.mcqsAttempted ?: false) }
    var mcqCount by remember { mutableStateOf((initial?.mcqCount ?: 0).toString()) }
    var mcqCorrect by remember { mutableStateOf((initial?.mcqCorrect ?: 0).toString()) }
    var testDone by remember { mutableStateOf(initial?.testCompleted ?: false) }
    var testScore by remember { mutableStateOf(initial?.testScore?.let { fmtScore(it) } ?: "") }
    var testMax by remember { mutableStateOf(initial?.testMaxScore?.let { fmtScore(it) } ?: "") }
    var lastStudied by remember { mutableStateOf(initial?.lastStudiedDate ?: "") }
    var confidence by remember { mutableStateOf(initial?.confidence) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var error by remember { mutableStateOf<String?>(null) }
    var showDatePick by remember { mutableStateOf(false) }

    val parentCandidates = topics.filter {
        it.subjectId == subjectId && it.parentTopicId == null && it.id != (initial?.id ?: -1L)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add topic" else "Edit topic") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (subjects.isEmpty()) {
                    Text("Add a subject first, then add topics under it.")
                } else {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Topic name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Subject", fontWeight = FontWeight.Bold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        subjects.forEach { subject ->
                            FilterChip(
                                selected = subjectId == subject.id,
                                onClick = {
                                    subjectId = subject.id
                                    parentId = null
                                },
                                label = {
                                    Text(
                                        subject.name,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            )
                        }
                    }
                    if (parentCandidates.isNotEmpty()) {
                        Text("Subtopic of (optional)", fontWeight = FontWeight.Bold)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = parentId == null,
                                onClick = { parentId = null },
                                label = { Text("None", fontSize = 12.sp, maxLines = 1, softWrap = false) }
                            )
                            parentCandidates.forEach { parent ->
                                FilterChip(
                                    selected = parentId == parent.id,
                                    onClick = { parentId = parent.id },
                                    label = {
                                        Text(
                                            parent.name,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                )
                            }
                        }
                    }
                    Text("Status", fontWeight = FontWeight.Bold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TopicStatus.ALL.forEach { s ->
                            FilterChip(
                                selected = status == s,
                                onClick = { status = s },
                                label = { Text(s, fontSize = 12.sp, maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                    Text("Video lecture", fontWeight = FontWeight.Bold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VideoStatus.ALL.forEach { v ->
                            FilterChip(
                                selected = video == v,
                                onClick = { video = v },
                                label = {
                                    Text(
                                        when (v) {
                                            VideoStatus.PARTIAL -> "Partial"
                                            VideoStatus.NOT_WATCHED -> "Not watched"
                                            else -> "Watched"
                                        },
                                        fontSize = 12.sp, maxLines = 1, softWrap = false
                                    )
                                }
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Theory read", modifier = Modifier.weight(1f))
                        Switch(checked = theory, onCheckedChange = { theory = it })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("MCQs attempted", modifier = Modifier.weight(1f))
                        Switch(checked = mcqDone, onCheckedChange = { mcqDone = it })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = mcqCount,
                            onValueChange = {
                                mcqCount = it.filter { c -> c.isDigit() }
                                // Typing a count means MCQs were attempted.
                                if ((mcqCount.toIntOrNull() ?: 0) > 0) mcqDone = true
                            },
                            label = { Text("MCQs") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = mcqCorrect,
                            onValueChange = { mcqCorrect = it.filter { c -> c.isDigit() } },
                            label = { Text("Correct") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text("Confidence", fontWeight = FontWeight.Bold)
                    ConfidenceSelector(
                        selected = confidence,
                        onSelect = { confidence = it }
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Test completed", modifier = Modifier.weight(1f))
                        Switch(checked = testDone, onCheckedChange = { testDone = it })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = testScore,
                            onValueChange = { testScore = it.filter { c -> c.isDigit() || c == '.' } },
                            label = { Text("Score") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = testMax,
                            onValueChange = { testMax = it.filter { c -> c.isDigit() || c == '.' } },
                            label = { Text("Out of") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Last studied: ${if (lastStudied.isBlank()) "Never" else Dates.formatDisplay(lastStudied)}",
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { showDatePick = true }) {
                            Text("Pick date", maxLines = 1, softWrap = false)
                        }
                    }
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        maxLines = 5
                    )
                    if (error != null) {
                        Text(error!!, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = subjects.isNotEmpty(),
                onClick = {
                    val count = mcqCount.toIntOrNull() ?: 0
                    val correct = mcqCorrect.toIntOrNull() ?: 0
                    when {
                        name.isBlank() -> error = "Enter a topic name"
                        subjectId == 0L -> error = "Pick a subject"
                        !StudyLogic.isValidMcq(count, correct) ->
                            error = "Correct answers cannot be more than MCQs attempted"
                        else -> {
                            onSave(
                                (initial ?: Topic(subjectId = subjectId, name = ""))
                                    .copy(
                                        subjectId = subjectId,
                                        parentTopicId = parentId,
                                        name = name.trim(),
                                        status = status,
                                        videoStatus = video,
                                        theoryRead = theory,
                                        // The toggle is the source of truth:
                                        // OFF retains counts but excludes
                                        // them from every total.
                                        mcqsAttempted = mcqDone,
                                        mcqCount = count,
                                        mcqCorrect = correct,
                                        testCompleted = testDone,
                                        testScore = testScore.toDoubleOrNull(),
                                        testMaxScore = testMax.toDoubleOrNull(),
                                        lastStudiedDate = lastStudied,
                                        notes = notes,
                                        confidence = confidence
                                    )
                            )
                        }
                    }
                }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (showDatePick) {
        DatePickDialog(
            title = "Last studied date",
            initial = Dates.parse(lastStudied) ?: LocalDate.now(),
            onDismiss = { showDatePick = false },
            onPick = { date ->
                lastStudied = date.toString()
                showDatePick = false
            }
        )
    }
}

@Composable
fun ManualTimeDialog(
    onDismiss: () -> Unit,
    onSave: (LocalDate, Long) -> Unit
) {
    var hours by remember { mutableStateOf("1") }
    var minutes by remember { mutableStateOf("0") }
    var date by remember { mutableStateOf(LocalDate.now()) }
    var error by remember { mutableStateOf<String?>(null) }
    var showDatePick by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add study time") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = hours,
                        onValueChange = { hours = it.filter { c -> c.isDigit() } },
                        label = { Text("Hours") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = minutes,
                        onValueChange = { minutes = it.filter { c -> c.isDigit() } },
                        label = { Text("Minutes") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Date: ${Dates.formatDisplay(date.toString())}", modifier = Modifier.weight(1f))
                    TextButton(onClick = { showDatePick = true }) {
                        Text("Pick date", maxLines = 1, softWrap = false)
                    }
                }
                if (error != null) {
                    Text(error!!, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val h = hours.toIntOrNull() ?: 0
                val m = minutes.toIntOrNull() ?: 0
                val totalMinutes = h * 60 + m
                if (totalMinutes <= 0) {
                    error = "Enter a duration above zero"
                } else {
                    onSave(date, totalMinutes * 60000L)
                }
            }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (showDatePick) {
        DatePickDialog(
            title = "Session date",
            initial = date,
            onDismiss = { showDatePick = false },
            onPick = {
                date = it
                showDatePick = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePickDialog(
    title: String,
    initial: LocalDate,
    onDismiss: () -> Unit,
    onPick: (LocalDate) -> Unit
) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                val millis = state.selectedDateMillis
                if (millis != null) {
                    onPick(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate())
                } else {
                    onDismiss()
                }
            }) { Text("OK") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    ) {
        Column {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 24.dp, top = 16.dp)
            )
            DatePicker(state = state, showModeToggle = false)
        }
    }
}
