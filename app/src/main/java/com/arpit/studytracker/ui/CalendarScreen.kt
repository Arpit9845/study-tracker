package com.arpit.studytracker.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arpit.studytracker.R
import com.arpit.studytracker.data.RevisionStatus
import com.arpit.studytracker.util.CalendarLogic
import com.arpit.studytracker.util.Dates
import com.arpit.studytracker.util.StudyLogic
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun CalendarScreen(
    viewModel: StudyViewModel,
    onBack: () -> Unit,
    onOpenTopic: (Long) -> Unit,
    onOpenPlanner: (LocalDate) -> Unit = {}
) {
    val subjects by viewModel.subjects.collectAsStateWithLifecycle()
    val topics by viewModel.topics.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val revisions by viewModel.revisions.collectAsStateWithLifecycle()
    val plannerItems by viewModel.plannerItems.collectAsStateWithLifecycle()
    val mcqActivity by viewModel.mcqActivity.collectAsStateWithLifecycle()

    val today = remember { LocalDate.now() }
    var month by remember { mutableStateOf(YearMonth.from(today)) }
    var selectedDate by remember { mutableStateOf(today) }
    var slideDirection by remember { mutableIntStateOf(1) }

    val activity = remember(month, sessions, revisions, plannerItems) {
        CalendarLogic.monthActivity(month, sessions, revisions, plannerItems)
    }
    val detail = remember(selectedDate, topics, sessions, revisions, plannerItems, mcqActivity) {
        CalendarLogic.dayDetail(selectedDate, topics, sessions, revisions, plannerItems, mcqActivity)
    }
    val topicById = topics.associateBy { it.id }
    val subjectById = subjects.associateBy { it.id }
    val numbers = StudyLogic.revisionNumbers(revisions)
    val monthTitle = month.format(DateTimeFormatter.ofPattern("MMMM yyyy"))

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
                        "Calendar",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "What you studied, day by day",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = {
                            slideDirection = -1
                            month = month.minusMonths(1)
                        }) {
                            Icon(
                                painter = painterResource(R.drawable.ic_chevron_left),
                                contentDescription = "Previous month",
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        AnimatedContent(
                            targetState = monthTitle,
                            transitionSpec = {
                                (fadeIn(tween(200)) +
                                    slideInHorizontally(tween(220)) { it / 4 * slideDirection }) togetherWith
                                    (fadeOut(tween(160)) +
                                        slideOutHorizontally(tween(180)) { -it / 4 * slideDirection })
                            },
                            label = "monthTitle",
                            modifier = Modifier.weight(1f)
                        ) { title ->
                            Text(
                                title,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                        }
                        IconButton(onClick = {
                            slideDirection = 1
                            month = month.plusMonths(1)
                        }) {
                            Icon(
                                painter = painterResource(R.drawable.ic_chevron_right),
                                contentDescription = "Next month",
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEach { label ->
                            Text(
                                label,
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Center,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    AnimatedContent(
                        targetState = month,
                        transitionSpec = {
                            (fadeIn(tween(200)) +
                                slideInHorizontally(tween(240)) { it / 3 * slideDirection }) togetherWith
                                (fadeOut(tween(160)) +
                                    slideOutHorizontally(tween(200)) { -it / 3 * slideDirection })
                        },
                        label = "monthGrid"
                    ) { shownMonth ->
                        val cells = CalendarLogic.monthCells(shownMonth)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            cells.chunked(7).forEach { week ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    week.forEach { date ->
                                        Box(modifier = Modifier.weight(1f)) {
                                            if (date != null) {
                                                DayCell(
                                                    date = date,
                                                    activity = activity[date],
                                                    isToday = date == today,
                                                    isSelected = date == selectedDate,
                                                    onClick = { selectedDate = date }
                                                )
                                            } else {
                                                Spacer(Modifier.height(52.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Dot(Color(0xFFFFA726))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "Revision due",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(10.dp))
                        Dot(Color(0xFF66BB6A))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "Revision done",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(10.dp))
                        Dot(Color(0xFF42A5F5))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "Planned",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    Dates.formatDisplay(selectedDate.toString()) +
                        if (selectedDate == today) " · Today" else "",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = { onOpenPlanner(selectedDate) },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_add),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Add to plan", fontSize = 13.sp, maxLines = 1, softWrap = false)
                }
            }
        }

        if (detail.isEmpty) {
            item {
                EmptyState(
                    title = "Nothing recorded this day",
                    message = "Study sessions, topics studied and revisions for this day will appear here."
                )
            }
        } else {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        LabelValueRow("Total study time", StudyLogic.formatDuration(detail.totalMs))
                        LabelValueRow("Sessions", detail.sessions.size.toString())
                        LabelValueRow("Topics studied", detail.topicsStudied.size.toString())
                        LabelValueRow("Revisions completed", detail.revisionsCompleted.size.toString())
                        LabelValueRow("Revisions due", detail.revisionsDue.size.toString())
                        LabelValueRow(
                            "Plan",
                            "${detail.plannerItems.count { it.done }}/${detail.plannerItems.size} done"
                        )
                        LabelValueRow(
                            "MCQs attempted",
                            if (detail.mcqAttemptedNet > 0) {
                                "${detail.mcqCorrectNet}/${detail.mcqAttemptedNet}"
                            } else {
                                detail.mcqAttemptedNet.toString()
                            }
                        )
                    }
                }
            }

            if (detail.plannerItems.isNotEmpty()) {
                item { SectionTitle("Plan") }
                items(detail.plannerItems, key = { "plan-${it.id}" }) { planItem ->
                    val topic = planItem.topicId?.let { topicById[it] }
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem()
                            .clickable(enabled = topic != null) { topic?.let { onOpenTopic(it.id) } },
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = planItem.done,
                                onCheckedChange = { done ->
                                    viewModel.setPlannerItemDone(planItem, done)
                                }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    planItem.title,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = if (planItem.done) {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                                Text(
                                    if (topic != null) {
                                        "${subjectById[topic.subjectId]?.name ?: ""} · ${topic.status}"
                                    } else {
                                        "Custom task"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            topic?.confidence?.let { conf ->
                                ConfidenceDot(conf)
                                Spacer(Modifier.width(6.dp))
                            }
                            DuePill(
                                if (planItem.done) "Done" else "Planned",
                                if (planItem.done) Color(0xFF66BB6A) else Color(0xFF42A5F5)
                            )
                        }
                    }
                }
            }

            if (detail.sessions.isNotEmpty()) {
                item { SectionTitle("Study sessions") }
                items(detail.sessions, key = { "ses-${it.id}" }) { session ->
                    val topic = topicById[session.topicId]
                    val startTime = Instant.ofEpochMilli(session.startEpochMs)
                        .atZone(ZoneId.systemDefault()).toLocalTime()
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem()
                            .clickable { topic?.let { onOpenTopic(it.id) } },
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
                                    topic?.name ?: "Topic",
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${subjectById[topic?.subjectId]?.name ?: ""} · " +
                                        "%02d:%02d".format(startTime.hour, startTime.minute) +
                                        " · ${session.source}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                StudyLogic.formatDuration(session.durationMs),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            if (detail.topicsStudied.isNotEmpty()) {
                item { SectionTitle("Topics studied / read") }
                items(detail.topicsStudied, key = { "top-${it.id}" }) { topic ->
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
                            ColorDot(subjectById[topic.subjectId]?.colorArgb ?: 0xFF42A5F5)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    topic.name,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    buildString {
                                        append(subjectById[topic.subjectId]?.name ?: "")
                                        append(" · ")
                                        append(topic.status)
                                        if (topic.theoryRead) append(" · theory read")
                                        if (topic.parentTopicId != null) append(" · subtopic")
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            if (detail.revisionsCompleted.isNotEmpty()) {
                item { SectionTitle("Revisions completed") }
                items(detail.revisionsCompleted, key = { "rc-${it.id}" }) { revision ->
                    Box(modifier = Modifier.animateItem()) {
                    RevisionDayRow(
                        revisionNumber = numbers[revision.id] ?: 0,
                        topicName = topicById[revision.topicId]?.name ?: "Topic",
                        subjectName = subjectById[topicById[revision.topicId]?.subjectId]?.name ?: "",
                        statusText = "Done",
                        statusColor = Color(0xFF66BB6A),
                        onClick = { onOpenTopic(revision.topicId) }
                    )
                    }
                }
            }

            if (detail.revisionsDue.isNotEmpty()) {
                item { SectionTitle("Revisions due") }
                items(detail.revisionsDue, key = { "rd-${it.id}" }) { revision ->
                    val status = StudyLogic.revisionStatus(revision, today)
                    Box(modifier = Modifier.animateItem()) {
                    RevisionDayRow(
                        revisionNumber = numbers[revision.id] ?: 0,
                        topicName = topicById[revision.topicId]?.name ?: "Topic",
                        subjectName = subjectById[topicById[revision.topicId]?.subjectId]?.name ?: "",
                        statusText = when (status) {
                            RevisionStatus.COMPLETED -> "Done"
                            RevisionStatus.OVERDUE -> "Overdue"
                            else -> "Pending"
                        },
                        statusColor = when (status) {
                            RevisionStatus.COMPLETED -> Color(0xFF66BB6A)
                            RevisionStatus.OVERDUE -> Color(0xFFEF5350)
                            else -> Color(0xFFFFA726)
                        },
                        onClick = { onOpenTopic(revision.topicId) }
                    )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun Dot(color: Color) {
    Box(
        modifier = Modifier
            .size(7.dp)
            .clip(CircleShape)
            .background(color)
    )
}

@Composable
private fun DayCell(
    date: LocalDate,
    activity: CalendarLogic.DayActivity?,
    isToday: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val background = when {
        isSelected -> MaterialTheme.colorScheme.primaryContainer
        isToday -> MaterialTheme.colorScheme.surfaceContainerHighest
        else -> MaterialTheme.colorScheme.surfaceContainer
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(background)
            .clickable { onClick() }
            .padding(top = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            date.dayOfMonth.toString(),
            fontSize = 13.sp,
            fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Normal,
            color = if (isSelected) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurface
            }
        )
        val minutes = activity?.studyMinutes ?: 0L
        if (minutes > 0) {
            Text(
                StudyLogic.formatDuration(activity!!.studyMs),
                fontSize = 9.sp,
                maxLines = 1,
                softWrap = false,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (activity?.hasRevisionDue == true) Dot(Color(0xFFFFA726))
            if (activity?.hasRevisionCompleted == true) Dot(Color(0xFF66BB6A))
            if (activity?.hasPlan == true) Dot(Color(0xFF42A5F5))
            if ((activity?.plannedItems ?: 0) > 1) {
                Text(
                    activity!!.plannedItems.toString(),
                    fontSize = 8.sp,
                    color = Color(0xFF42A5F5)
                )
            }
        }
    }
}

@Composable
private fun RevisionDayRow(
    revisionNumber: Int,
    topicName: String,
    subjectName: String,
    statusText: String,
    statusColor: Color,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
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
                painter = painterResource(R.drawable.ic_calendar),
                contentDescription = null,
                tint = statusColor,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    topicName,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "$subjectName · Revision $revisionNumber",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            DuePill(statusText, statusColor)
        }
    }
}
