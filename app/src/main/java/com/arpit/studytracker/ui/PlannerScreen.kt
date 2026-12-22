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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arpit.studytracker.R
import com.arpit.studytracker.data.PlannerItem
import com.arpit.studytracker.data.Topic
import com.arpit.studytracker.data.TopicStatus
import com.arpit.studytracker.util.Dates
import com.arpit.studytracker.util.PlannerLogic
import com.arpit.studytracker.util.StudyLogic
import java.time.LocalDate

/**
 * Smart Study Planner (v1.2): date-wise to-do lists. Plan today,
 * tomorrow or any date; pending items can be pushed to tomorrow in
 * one tap; overdue items surface with a move-to-today action.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlannerScreen(
    viewModel: StudyViewModel,
    initialDate: LocalDate,
    onBack: () -> Unit,
    onOpenTopic: (Long) -> Unit,
    onOpenTimer: () -> Unit
) {
    val subjects by viewModel.subjects.collectAsStateWithLifecycle()
    val topics by viewModel.topics.collectAsStateWithLifecycle()
    val plannerItems by viewModel.plannerItems.collectAsStateWithLifecycle()
    val timerState by viewModel.timerState.collectAsStateWithLifecycle()
    val pomodoroState by viewModel.pomodoroState.collectAsStateWithLifecycle()

    val today = remember { LocalDate.now() }
    var selectedDate by remember(initialDate) { mutableStateOf(initialDate) }
    var upcomingMode by remember { mutableStateOf(false) }
    var showAdd by remember { mutableStateOf(false) }
    var showDatePick by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    val topicById = topics.associateBy { it.id }
    val subjectById = subjects.associateBy { it.id }
    val dayItems = PlannerLogic.itemsForDate(plannerItems, selectedDate)
    val overdue = PlannerLogic.overdueItems(plannerItems, today)
    val todayPending = PlannerLogic.itemsForDate(plannerItems, today).count { !it.done }
    val upcoming = PlannerLogic.upcomingGrouped(plannerItems, today, 14)
    val anyTimerActive = timerState?.isActive == true || pomodoroState.isActive

    fun startTimerFor(topic: Topic) {
        if (!anyTimerActive) {
            viewModel.startTimer(topic.id, topic.subjectId)
        }
        onOpenTimer()
    }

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
                        "Study planner",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Plan today, tomorrow and the next 14 days",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (message != null) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            message!!,
                            modifier = Modifier.weight(1f),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        IconButton(onClick = { message = null }) {
                            Icon(
                                painter = painterResource(R.drawable.ic_close),
                                contentDescription = "Dismiss",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = !upcomingMode && selectedDate == today,
                    onClick = {
                        upcomingMode = false
                        selectedDate = today
                    },
                    label = { Text("Today", fontSize = 13.sp, maxLines = 1, softWrap = false) }
                )
                FilterChip(
                    selected = !upcomingMode && selectedDate == today.plusDays(1),
                    onClick = {
                        upcomingMode = false
                        selectedDate = today.plusDays(1)
                    },
                    label = { Text("Tomorrow", fontSize = 13.sp, maxLines = 1, softWrap = false) }
                )
                FilterChip(
                    selected = upcomingMode,
                    onClick = { upcomingMode = true },
                    label = { Text("Next 14 days", fontSize = 13.sp, maxLines = 1, softWrap = false) }
                )
                OutlinedButton(
                    onClick = { showDatePick = true },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_calendar),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        Dates.formatDisplay(selectedDate.toString()),
                        fontSize = 13.sp, maxLines = 1, softWrap = false
                    )
                }
            }
        }

        if (!upcomingMode) {
            if (selectedDate == today && (todayPending > 0 || overdue.isNotEmpty())) {
                item {
                    OutlinedButton(
                        onClick = {
                            viewModel.movePendingToTomorrow { moved ->
                                message = "Moved ${StudyLogic.countLabel(moved, "item")} to tomorrow."
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "Move pending to tomorrow",
                            maxLines = 1, softWrap = false, fontSize = 13.sp
                        )
                    }
                }
            }

            if (selectedDate == today && overdue.isNotEmpty()) {
                item {
                    Text(
                        "Overdue · ${StudyLogic.countLabel(overdue.size, "item")}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFEF5350)
                    )
                }
                items(overdue, key = { "overdue-${it.id}" }) { item ->
                    PlannerItemCard(
                        item = item,
                        topic = item.topicId?.let { topicById[it] },
                        subjectName = item.topicId?.let { topicById[it] }
                            ?.let { subjectById[it.subjectId]?.name } ?: "",
                        dateLabel = Dates.formatDisplay(item.date),
                        onToggleDone = { done -> viewModel.setPlannerItemDone(item, done) },
                        onOpenTopic = { item.topicId?.let(onOpenTopic) },
                        onStartTimer = {
                            item.topicId?.let { topicById[it] }?.let { startTimerFor(it) }
                        },
                        onMarkCompleted = { viewModel.markPlannerTopicCompleted(item) },
                        onReschedule = { viewModel.movePlannerItemToDate(item, today) },
                        rescheduleLabel = "Move to today",
                        onDelete = { viewModel.deletePlannerItem(item) }
                    )
                }
            }

            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        when (selectedDate) {
                            today -> "Today's to-do"
                            today.plusDays(1) -> "Tomorrow's plan"
                            else -> Dates.formatDisplay(selectedDate.toString())
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    if (dayItems.isNotEmpty()) {
                        Text(
                            "${PlannerLogic.doneCount(dayItems)}/${dayItems.size} done",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (dayItems.isEmpty()) {
                item {
                    EmptyState(
                        title = "Nothing planned",
                        message = "Add a topic or a custom task for ${Dates.formatDisplay(selectedDate.toString())}."
                    )
                }
            } else {
                items(dayItems, key = { "day-${it.id}" }) { item ->
                    PlannerItemCard(
                        item = item,
                        topic = item.topicId?.let { topicById[it] },
                        subjectName = item.topicId?.let { topicById[it] }
                            ?.let { subjectById[it.subjectId]?.name } ?: "",
                        dateLabel = null,
                        onToggleDone = { done -> viewModel.setPlannerItemDone(item, done) },
                        onOpenTopic = { item.topicId?.let(onOpenTopic) },
                        onStartTimer = {
                            item.topicId?.let { topicById[it] }?.let { startTimerFor(it) }
                        },
                        onMarkCompleted = { viewModel.markPlannerTopicCompleted(item) },
                        onReschedule = { viewModel.reschedulePlannerItemPlusOne(item) },
                        rescheduleLabel = "+1 day",
                        onDelete = { viewModel.deletePlannerItem(item) }
                    )
                }
            }

            item {
                Button(
                    onClick = { showAdd = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_add),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "Add to plan · ${Dates.formatDisplay(selectedDate.toString())}",
                        maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis
                    )
                }
            }
        } else {
            if (upcoming.isEmpty()) {
                item {
                    EmptyState(
                        title = "Nothing planned in the next 14 days",
                        message = "Switch to Today or Tomorrow and add topics to build your plan."
                    )
                }
            } else {
                upcoming.forEach { (date, dateItems) ->
                    item(key = "head-$date") {
                        Text(
                            Dates.formatDisplay(date.toString()) + when (date) {
                                today -> " · Today"
                                today.plusDays(1) -> " · Tomorrow"
                                else -> ""
                            } + " · ${PlannerLogic.doneCount(dateItems)}/${dateItems.size} done",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    items(dateItems, key = { "up-${it.id}" }) { item ->
                        PlannerItemCard(
                            item = item,
                            topic = item.topicId?.let { topicById[it] },
                            subjectName = item.topicId?.let { topicById[it] }
                                ?.let { subjectById[it.subjectId]?.name } ?: "",
                            dateLabel = null,
                            onToggleDone = { done -> viewModel.setPlannerItemDone(item, done) },
                            onOpenTopic = { item.topicId?.let(onOpenTopic) },
                            onStartTimer = {
                                item.topicId?.let { topicById[it] }?.let { startTimerFor(it) }
                            },
                            onMarkCompleted = { viewModel.markPlannerTopicCompleted(item) },
                            onReschedule = { viewModel.reschedulePlannerItemPlusOne(item) },
                            rescheduleLabel = "+1 day",
                            onDelete = { viewModel.deletePlannerItem(item) }
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showAdd) {
        AddPlannerItemDialog(
            topics = topics,
            subjectNameById = subjectById.mapValues { it.value.name },
            date = selectedDate,
            onDismiss = { showAdd = false },
            onAddTopic = { topic ->
                viewModel.addPlannerItem(selectedDate, topic.id, topic.name)
                showAdd = false
            },
            onAddCustom = { title ->
                viewModel.addPlannerItem(selectedDate, null, title)
                showAdd = false
            }
        )
    }

    if (showDatePick) {
        DatePickDialog(
            title = "Plan date",
            initial = selectedDate,
            onDismiss = { showDatePick = false },
            onPick = { date ->
                selectedDate = date
                upcomingMode = false
                showDatePick = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlannerItemCard(
    item: PlannerItem,
    topic: Topic?,
    subjectName: String,
    dateLabel: String?,
    onToggleDone: (Boolean) -> Unit,
    onOpenTopic: () -> Unit,
    onStartTimer: () -> Unit,
    onMarkCompleted: () -> Unit,
    onReschedule: () -> Unit,
    rescheduleLabel: String,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = topic != null) { onOpenTopic() },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = item.done,
                    onCheckedChange = onToggleDone
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        item.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = if (item.done) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                    Text(
                        buildString {
                            if (dateLabel != null) append("$dateLabel · ")
                            if (topic != null) {
                                append(subjectName)
                                append(" · ")
                                append(topic.status)
                            } else {
                                append("Custom task")
                            }
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (topic?.confidence != null) {
                    ConfidenceDot(topic.confidence)
                    Spacer(Modifier.width(6.dp))
                }
                if (topic != null) {
                    DuePill(
                        topic.status,
                        when (topic.status) {
                            TopicStatus.COMPLETED -> Color(0xFF66BB6A)
                            TopicStatus.IN_PROGRESS -> Color(0xFF42A5F5)
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        painter = painterResource(R.drawable.ic_delete),
                        contentDescription = "Delete plan item",
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (topic != null) {
                    OutlinedButton(
                        onClick = onStartTimer,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_play),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Study now", fontSize = 12.sp, maxLines = 1, softWrap = false)
                    }
                    if (topic.status != TopicStatus.COMPLETED) {
                        OutlinedButton(
                            onClick = onMarkCompleted,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                "Mark topic completed",
                                fontSize = 12.sp, maxLines = 1, softWrap = false
                            )
                        }
                    }
                }
                TextButton(onClick = onReschedule) {
                    Text(rescheduleLabel, fontSize = 12.sp, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
private fun AddPlannerItemDialog(
    topics: List<Topic>,
    subjectNameById: Map<Long, String>,
    date: LocalDate,
    onDismiss: () -> Unit,
    onAddTopic: (Topic) -> Unit,
    onAddCustom: (String) -> Unit
) {
    var customMode by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var customTitle by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    val filtered = topics.filter { topic ->
        val q = query.trim().lowercase()
        q.isEmpty() ||
            topic.name.lowercase().contains(q) ||
            (subjectNameById[topic.subjectId]?.lowercase()?.contains(q) == true)
    }.sortedWith(
        compareBy<Topic> { subjectNameById[it.subjectId]?.lowercase() ?: "" }
            .thenBy { it.name.lowercase() }
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add to plan · ${Dates.formatDisplay(date.toString())}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !customMode,
                        onClick = { customMode = false },
                        label = { Text("Topic", fontSize = 13.sp, maxLines = 1, softWrap = false) }
                    )
                    FilterChip(
                        selected = customMode,
                        onClick = { customMode = true },
                        label = { Text("Custom task", fontSize = 13.sp, maxLines = 1, softWrap = false) }
                    )
                }
                if (customMode) {
                    OutlinedTextField(
                        value = customTitle,
                        onValueChange = {
                            customTitle = it
                            error = null
                        },
                        label = { Text("Task title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text("Search topics") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (filtered.isEmpty()) {
                        Text(
                            "No topics match. Add topics from the Subjects tab first.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 280.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(filtered, key = { it.id }) { topic ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onAddTopic(topic) }
                                        .padding(vertical = 8.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (topic.confidence != null) {
                                        ConfidenceDot(topic.confidence)
                                        Spacer(Modifier.width(8.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            topic.name,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "${subjectNameById[topic.subjectId] ?: ""} · ${topic.status}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(
                                        painter = painterResource(R.drawable.ic_add),
                                        contentDescription = "Add ${topic.name} to plan",
                                        modifier = Modifier.size(20.dp),
                                        tint = MaterialTheme.colorScheme.primary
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
            if (customMode) {
                Button(onClick = {
                    if (customTitle.isBlank()) {
                        error = "Enter a task title"
                    } else {
                        onAddCustom(customTitle.trim())
                    }
                }) { Text("Add") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
