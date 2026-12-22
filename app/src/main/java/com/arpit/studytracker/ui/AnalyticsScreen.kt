package com.arpit.studytracker.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arpit.studytracker.R
import com.arpit.studytracker.data.TopicStatus
import com.arpit.studytracker.util.Dates
import com.arpit.studytracker.util.StudyLogic
import com.arpit.studytracker.util.TargetLogic
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnalyticsScreen(viewModel: StudyViewModel) {
    val subjects by viewModel.subjects.collectAsStateWithLifecycle()
    val topics by viewModel.topics.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val revisions by viewModel.revisions.collectAsStateWithLifecycle()
    val mcqActivity by viewModel.mcqActivity.collectAsStateWithLifecycle()
    val targets by viewModel.targets.collectAsStateWithLifecycle()
    val today = remember { LocalDate.now() }
    var range by remember { mutableStateOf("Daily") }
    var selectedYear by remember { mutableIntStateOf(today.year) }

    val buckets = when (range) {
        "Weekly" -> StudyLogic.weeklyBuckets(sessions, today, 8)
        "Monthly" -> StudyLogic.monthlyBuckets(sessions, today, 6)
        "Yearly" -> TargetLogic.yearlyBuckets(sessions, selectedYear)
        else -> StudyLogic.dailyBuckets(sessions, today, 14)
    }
    val yearStats = TargetLogic.yearStats(sessions, topics, mcqActivity, selectedYear, today)
    val last7 = TargetLogic.lastDays(sessions, mcqActivity, topics, targets, today, 7)
    val weekProgress = TargetLogic.weekProgress(sessions, mcqActivity, topics, targets, today)
    val confidenceCounts = StudyLogic.confidenceCounts(topics)
    val rangeTotal = buckets.sumOf { it.durationMs }

    val subjectTimes = subjects.map { subject ->
        val ids = topics.filter { it.subjectId == subject.id }.map { it.id }.toSet()
        subject to StudyLogic.subjectDurationMs(ids, sessions)
    }.filter { it.second > 0 }.sortedByDescending { it.second }
    val totalMs = sessions.sumOf { it.durationMs }

    val completed = topics.count { it.status == TopicStatus.COMPLETED }
    val inProgress = topics.count { it.status == TopicStatus.IN_PROGRESS }
    val notStarted = topics.count { it.status == TopicStatus.NOT_STARTED }

    // Only topics with the "MCQs attempted" toggle ON count.
    val (totalMcq, totalCorrect) = StudyLogic.mcqTotals(topics)
    val overallAccuracy = StudyLogic.accuracyPercent(totalMcq, totalCorrect)

    val revDone = revisions.count { it.completed }
    val revOverdue = revisions.count { StudyLogic.isOverdue(it, today) }
    val revPending = revisions.size - revDone - revOverdue
    val revRate = StudyLogic.revisionCompletionRate(revisions)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                "Analytics",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                "Total study time ${StudyLogic.formatDuration(totalMs)} across ${StudyLogic.countLabel(sessions.size, "session")}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("Daily", "Weekly", "Monthly", "Yearly").forEach { option ->
                            FilterChip(
                                selected = range == option,
                                onClick = { range = option },
                                label = { Text(option, fontSize = 12.sp, maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    if (range == "Yearly") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { selectedYear -= 1 }) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_chevron_left),
                                    contentDescription = "Previous year",
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Text(
                                selectedYear.toString(),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                            IconButton(
                                onClick = { selectedYear += 1 },
                                enabled = selectedYear < today.year
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_chevron_right),
                                    contentDescription = "Next year",
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }
                    Text(
                        when (range) {
                            "Weekly" -> "Last 8 weeks · ${StudyLogic.formatDuration(rangeTotal)}"
                            "Monthly" -> "Last 6 months · ${StudyLogic.formatDuration(rangeTotal)}"
                            "Yearly" -> "$selectedYear · ${StudyLogic.formatDuration(rangeTotal)}"
                            else -> "Last 14 days · ${StudyLogic.formatDuration(rangeTotal)}"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    BarChart(
                        buckets = buckets,
                        barColor = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        if (range == "Yearly") {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            "$selectedYear in numbers",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(8.dp))
                        LabelValueRow("Total study time", StudyLogic.formatDuration(yearStats.totalMs))
                        LabelValueRow("Sessions", StudyLogic.countLabel(yearStats.sessionCount, "session"))
                        LabelValueRow("Topics completed", yearStats.topicsCompleted.toString())
                        LabelValueRow(
                            "MCQs attempted",
                            if (yearStats.mcqAttempted > 0) {
                                "${yearStats.mcqCorrect}/${yearStats.mcqAttempted}" +
                                    (yearStats.accuracyPercent?.let { " · $it% accurate" } ?: "")
                            } else {
                                yearStats.mcqAttempted.toString()
                            }
                        )
                        LabelValueRow(
                            "Best month",
                            yearStats.bestMonthLabel?.let {
                                "$it · ${StudyLogic.formatDuration(yearStats.bestMonthMs)}"
                            } ?: "—"
                        )
                        LabelValueRow(
                            "Monthly average",
                            StudyLogic.formatDuration(yearStats.monthlyAverageMs)
                        )
                    }
                }
            }
        }

        item { SectionTitle("Targets") }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    LabelValueRow("This week overall", "${weekProgress.overallPercent}%")
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Study minutes vs daily target · last 7 days",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    last7.forEach { day ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${day.date.dayOfMonth}/${day.date.monthValue}",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.width(44.dp)
                            )
                            androidx.compose.material3.LinearProgressIndicator(
                                progress = {
                                    if (day.studyTargetMinutes > 0) {
                                        (day.studyMinutes.toFloat() / day.studyTargetMinutes)
                                            .coerceIn(0f, 1f)
                                    } else {
                                        1f
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(8.dp),
                                color = if (day.studyHit) Color(0xFF66BB6A) else Color(0xFF42A5F5),
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "${StudyLogic.formatDuration(day.studyMinutes * 60000L)}" +
                                    if (day.studyHit) " ✓" else "",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    LabelValueRow(
                        "Days study target hit",
                        "${last7.count { it.studyHit }}/7"
                    )
                    LabelValueRow(
                        "Days MCQ target hit",
                        "${last7.count { it.mcqHit }}/7"
                    )
                    LabelValueRow(
                        "Days topics target hit",
                        "${last7.count { it.topicHit }}/7"
                    )
                }
            }
        }

        item { SectionTitle("Confidence") }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    listOf("Weak", "Average", "Strong", "Not rated").forEach { level ->
                        Row(
                            modifier = Modifier.padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ConfidenceDot(level)
                            Spacer(Modifier.width(10.dp))
                            Text(level, modifier = Modifier.weight(1f))
                            Text(
                                StudyLogic.countLabel(confidenceCounts[level] ?: 0, "topic"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    val total = topics.size.coerceAtLeast(1)
                    Row(modifier = Modifier.fillMaxWidth()) {
                        listOf("Weak", "Average", "Strong", "Not rated").forEach { level ->
                            val count = confidenceCounts[level] ?: 0
                            SegmentBar(
                                fraction = count.toFloat() / total,
                                color = confidenceColor(level),
                                modifier = Modifier.weight(count.toFloat().coerceAtLeast(0.01f))
                            )
                        }
                    }
                }
            }
        }

        item { SectionTitle("Study time by subject") }
        if (subjectTimes.isEmpty()) {
            item {
                EmptyState(
                    title = "No study time yet",
                    message = "Record study sessions with the timer to see the subject split."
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
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        DonutChart(
                            slices = subjectTimes.map { Color(it.first.colorArgb) to it.second },
                            centerText = StudyLogic.formatDuration(totalMs),
                            centerLabel = "total"
                        )
                        Spacer(Modifier.height(14.dp))
                        subjectTimes.forEach { (subject, ms) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ColorDot(subject.colorArgb)
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    subject.name,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${StudyLogic.formatDuration(ms)} · ${if (totalMs > 0) (ms * 100 / totalMs) else 0}%",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        item { SectionTitle("Topic completion") }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    LabelValueRow("Completed", completed.toString())
                    LabelValueRow("In progress", inProgress.toString())
                    LabelValueRow("Not started", notStarted.toString())
                    Spacer(Modifier.height(8.dp))
                    val total = topics.size.coerceAtLeast(1)
                    Row(modifier = Modifier.fillMaxWidth()) {
                        SegmentBar(
                            fraction = completed.toFloat() / total,
                            color = Color(0xFF66BB6A),
                            modifier = Modifier.weight(completed.toFloat().coerceAtLeast(0.01f))
                        )
                        SegmentBar(
                            fraction = inProgress.toFloat() / total,
                            color = Color(0xFF42A5F5),
                            modifier = Modifier.weight(inProgress.toFloat().coerceAtLeast(0.01f))
                        )
                        SegmentBar(
                            fraction = notStarted.toFloat() / total,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.weight(notStarted.toFloat().coerceAtLeast(0.01f))
                        )
                    }
                }
            }
        }

        item { SectionTitle("MCQ accuracy") }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    LabelValueRow(
                        "Overall",
                        if (overallAccuracy != null) {
                            "$overallAccuracy% ($totalCorrect/$totalMcq)"
                        } else {
                            "No MCQs yet"
                        }
                    )
                }
            }
        }
        items(subjects, key = { it.id }) { subject ->
            val subjectTopics = topics.filter { it.subjectId == subject.id }
            val (mcq, correct) = StudyLogic.mcqTotals(subjectTopics)
            val acc = StudyLogic.accuracyPercent(mcq, correct)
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
                    ColorDot(subject.colorArgb)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        subject.name,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        if (acc != null) "$acc% · $correct/$mcq" else "—",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item { SectionTitle("Revisions") }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    LabelValueRow("Completed", revDone.toString())
                    LabelValueRow("Pending", revPending.toString())
                    LabelValueRow("Overdue", revOverdue.toString())
                    LabelValueRow("Completion rate", "$revRate%")
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun SegmentBar(fraction: Float, color: Color, modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier
            .height(12.dp)
            .padding(horizontal = 1.dp)
    ) {
        drawRoundRect(
            color = color,
            size = Size(size.width, size.height),
            cornerRadius = CornerRadius(6f, 6f)
        )
    }
}

@Composable
private fun BarChart(buckets: List<StudyLogic.Bucket>, barColor: Color) {
    val maxMs = buckets.maxOfOrNull { it.durationMs } ?: 0L
    // Bars grow in when the range changes.
    var shown by remember(buckets) { mutableStateOf(false) }
    LaunchedEffect(buckets) { shown = true }
    val growth by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(700),
        label = "barGrowth"
    )
    Column {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
        ) {
            if (buckets.isEmpty()) return@Canvas
            val gap = 6f
            val barWidth = (size.width - gap * (buckets.size + 1)) / buckets.size
            val baseline = size.height - 4f
            buckets.forEachIndexed { index, bucket ->
                val fraction = if (maxMs > 0) {
                    bucket.durationMs.toFloat() / maxMs * growth
                } else {
                    0f
                }
                val barHeight = (baseline * fraction).coerceAtLeast(if (bucket.durationMs > 0) 6f else 0f)
                val x = gap + index * (barWidth + gap)
                if (barHeight > 0f) {
                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(x, baseline - barHeight),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                } else {
                    drawRoundRect(
                        color = barColor.copy(alpha = 0.18f),
                        topLeft = Offset(x, baseline - 4f),
                        size = Size(barWidth, 4f),
                        cornerRadius = CornerRadius(2f, 2f)
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            buckets.forEach { bucket ->
                Text(
                    bucket.label,
                    fontSize = 9.sp,
                    maxLines = 1,
                    softWrap = false,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "Tallest bar: ${StudyLogic.formatDuration(maxMs)}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun DonutChart(
    slices: List<Pair<Color, Long>>,
    centerText: String,
    centerLabel: String
) {
    val total = slices.sumOf { it.second }.coerceAtLeast(1L)
    androidx.compose.foundation.layout.Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(180.dp)
    ) {
        Canvas(modifier = Modifier.size(180.dp)) {
            val stroke = 34f
            var startAngle = -90f
            slices.forEach { (color, value) ->
                val sweep = value.toFloat() / total * 360f
                drawArc(
                    color = color,
                    startAngle = startAngle + 1f,
                    sweepAngle = (sweep - 2f).coerceAtLeast(0f),
                    useCenter = false,
                    style = Stroke(width = stroke)
                )
                startAngle += sweep
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(centerText, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(centerLabel, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
