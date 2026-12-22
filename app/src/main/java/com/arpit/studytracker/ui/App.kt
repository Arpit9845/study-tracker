package com.arpit.studytracker.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.arpit.studytracker.R
import com.arpit.studytracker.util.Dates
import com.arpit.studytracker.util.PlannerLogic
import com.arpit.studytracker.util.PomodoroLogic
import com.arpit.studytracker.util.StudyLogic
import com.arpit.studytracker.util.TargetLogic
import kotlinx.coroutines.delay
import java.time.LocalDate

sealed interface Destination {
    data class Tab(val index: Int) : Destination
    data class SubjectDetail(val subjectId: Long) : Destination
    data class TopicDetail(val topicId: Long) : Destination
    data object Settings : Destination
    data object Search : Destination
    data object Calendar : Destination
    data class Planner(val initialDateIso: String) : Destination
    data object WeakTopics : Destination
    data object Assistant : Destination
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun StudyTrackerApp(
    startTab: Int = 0,
    viewModel: StudyViewModel = viewModel()
) {
    val subjects by viewModel.subjects.collectAsStateWithLifecycle()
    val seedChoiceMade by viewModel.seedChoiceMade.collectAsStateWithLifecycle()

    var destination by remember { mutableStateOf<Destination>(Destination.Tab(startTab)) }
    var selectedTab by remember { mutableIntStateOf(startTab) }

    fun goTab(index: Int) {
        selectedTab = index
        destination = Destination.Tab(index)
    }

    // Notification taps (revision / timer) can request a tab while the
    // app is already open; startTab changes arrive via onNewIntent.
    LaunchedEffect(startTab) {
        goTab(startTab)
    }

    val tabLabels = listOf("Dashboard", "Subjects", "Timer", "Revisions", "Analytics")
    val tabIcons = listOf(
        R.drawable.ic_dashboard,
        R.drawable.ic_book,
        R.drawable.ic_timer,
        R.drawable.ic_refresh,
        R.drawable.ic_chart
    )

    Scaffold(
        bottomBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                HorizontalFloatingToolbar(
                    expanded = true,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        tabLabels.forEachIndexed { index, label ->
                            val selected = destination is Destination.Tab && selectedTab == index
                            val tabBackground by animateColorAsState(
                                targetValue = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    Color.Transparent
                                },
                                animationSpec = tween(250),
                                label = "tabBackground"
                            )
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(50))
                                    .background(tabBackground)
                                    .clickable { goTab(index) }
                                    .padding(vertical = 6.dp, horizontal = 2.dp)
                            ) {
                                Icon(
                                    painter = painterResource(tabIcons[index]),
                                    contentDescription = label,
                                    tint = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = label,
                                    fontSize = 10.sp,
                                    lineHeight = 12.sp,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            AnimatedContent(
                targetState = destination,
                transitionSpec = {
                    (fadeIn(tween(220)) + slideInHorizontally(tween(220)) { it / 6 }) togetherWith
                        (fadeOut(tween(180)) + slideOutHorizontally(tween(180)) { -it / 6 })
                },
                label = "destination"
            ) { dest ->
                when (dest) {
                    is Destination.Tab -> when (dest.index) {
                        0 -> DashboardScreen(
                            viewModel = viewModel,
                            onOpenSubject = { destination = Destination.SubjectDetail(it) },
                            onOpenTopic = { destination = Destination.TopicDetail(it) },
                            onOpenTimer = { goTab(2) },
                            onOpenSubjects = { goTab(1) },
                            onOpenSettings = { destination = Destination.Settings },
                            onOpenSearch = { destination = Destination.Search },
                            onOpenCalendar = { destination = Destination.Calendar },
                            onOpenPlanner = { date ->
                                destination = Destination.Planner(date.toString())
                            },
                            onOpenWeakTopics = { destination = Destination.WeakTopics },
                            onOpenAssistant = { destination = Destination.Assistant }
                        )
                        1 -> SubjectsScreen(
                            viewModel = viewModel,
                            onOpenSubject = { destination = Destination.SubjectDetail(it) },
                            onOpenSearch = { destination = Destination.Search },
                            onOpenWeakTopics = { destination = Destination.WeakTopics }
                        )
                        2 -> TimerScreen(viewModel = viewModel)
                        3 -> RevisionsScreen(
                            viewModel = viewModel,
                            onOpenTopic = { destination = Destination.TopicDetail(it) }
                        )
                        else -> AnalyticsScreen(viewModel = viewModel)
                    }
                    is Destination.SubjectDetail -> SubjectDetailScreen(
                        viewModel = viewModel,
                        subjectId = dest.subjectId,
                        onBack = { goTab(1) },
                        onOpenTopic = { destination = Destination.TopicDetail(it) }
                    )
                    is Destination.TopicDetail -> TopicDetailScreen(
                        viewModel = viewModel,
                        topicId = dest.topicId,
                        onBack = { destination = Destination.Tab(selectedTab) },
                        onOpenTimer = { goTab(2) },
                        onOpenTopic = { destination = Destination.TopicDetail(it) },
                        onDeleted = { destination = Destination.Tab(selectedTab) }
                    )
                    Destination.Settings -> SettingsScreen(
                        viewModel = viewModel,
                        onBack = { destination = Destination.Tab(selectedTab) }
                    )
                    Destination.Search -> SearchScreen(
                        viewModel = viewModel,
                        onBack = { destination = Destination.Tab(selectedTab) },
                        onOpenSubject = { destination = Destination.SubjectDetail(it) },
                        onOpenTopic = { destination = Destination.TopicDetail(it) }
                    )
                    Destination.Calendar -> CalendarScreen(
                        viewModel = viewModel,
                        onBack = { destination = Destination.Tab(selectedTab) },
                        onOpenTopic = { destination = Destination.TopicDetail(it) },
                        onOpenPlanner = { date ->
                            destination = Destination.Planner(date.toString())
                        }
                    )
                    is Destination.Planner -> PlannerScreen(
                        viewModel = viewModel,
                        initialDate = Dates.parse(dest.initialDateIso) ?: LocalDate.now(),
                        onBack = { destination = Destination.Tab(selectedTab) },
                        onOpenTopic = { destination = Destination.TopicDetail(it) },
                        onOpenTimer = { goTab(2) }
                    )
                    Destination.WeakTopics -> WeakTopicsScreen(
                        viewModel = viewModel,
                        onBack = { destination = Destination.Tab(selectedTab) },
                        onOpenTopic = { destination = Destination.TopicDetail(it) }
                    )
                    Destination.Assistant -> AssistantScreen(
                        viewModel = viewModel,
                        onBack = { destination = Destination.Tab(selectedTab) },
                        onOpenTimer = { goTab(2) }
                    )
                }
            }
        }
    }

    if (!seedChoiceMade && subjects.isEmpty()) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text("Welcome to Study Tracker") },
            text = {
                Text(
                    "Start with the 19 MBBS subjects (Anatomy to Anaesthesia, no topics added), " +
                        "or start empty and add your own subjects."
                )
            },
            confirmButton = {
                Button(onClick = { viewModel.loadMbbsSubjects() }) {
                    Text("Load 19 MBBS subjects", maxLines = 1, softWrap = false)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.markSeedChoiceMade() }) {
                    Text("Start empty", maxLines = 1, softWrap = false)
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    viewModel: StudyViewModel,
    onOpenSubject: (Long) -> Unit,
    onOpenTopic: (Long) -> Unit,
    onOpenTimer: () -> Unit,
    onOpenSubjects: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenPlanner: (LocalDate) -> Unit,
    onOpenWeakTopics: () -> Unit,
    onOpenAssistant: () -> Unit
) {
    val subjects by viewModel.subjects.collectAsStateWithLifecycle()
    val topics by viewModel.topics.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val revisions by viewModel.revisions.collectAsStateWithLifecycle()
    val timerState by viewModel.timerState.collectAsStateWithLifecycle()
    val pomodoroState by viewModel.pomodoroState.collectAsStateWithLifecycle()
    val plannerItems by viewModel.plannerItems.collectAsStateWithLifecycle()
    val mcqActivity by viewModel.mcqActivity.collectAsStateWithLifecycle()
    val targets by viewModel.targets.collectAsStateWithLifecycle()
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(pomodoroState.isActive, pomodoroState.isRunning) {
        nowMs = System.currentTimeMillis()
        while (pomodoroState.isActive && pomodoroState.isRunning) {
            delay(1000)
            nowMs = System.currentTimeMillis()
            viewModel.onPomodoroTick()
        }
    }
    val today = remember { LocalDate.now() }
    val stats = StudyLogic.dashboardStats(subjects.size, topics, sessions, revisions, today)
    val accuracy = StudyLogic.accuracyPercent(stats.mcqsAttempted, stats.mcqsCorrect)
    val topicById = topics.associateBy { it.id }
    val subjectById = subjects.associateBy { it.id }
    val todaysRevisions = revisions.filter {
        StudyLogic.isDueToday(it, today) || StudyLogic.isOverdue(it, today)
    }.sortedBy { it.dueDate }
    val numbers = StudyLogic.revisionNumbers(revisions)
    val todayPlan = PlannerLogic.itemsForDate(plannerItems, today)
    val overduePlan = PlannerLogic.overdueItems(plannerItems, today)
    val todayProgress = TargetLogic.todayProgress(sessions, mcqActivity, topics, targets, today)
    val weekProgress = TargetLogic.weekProgress(sessions, mcqActivity, topics, targets, today)
    val weakTopics = topics.filter { it.confidence == "Weak" }
        .sortedBy { it.name.lowercase() }

    var showAddSubject by remember { mutableStateOf(false) }
    var showAddTopic by remember { mutableStateOf(false) }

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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Study Tracker",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        Dates.formatDisplay(today.toString()),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onOpenSearch) {
                    Icon(
                        painter = painterResource(R.drawable.ic_search),
                        contentDescription = "Search subjects and topics",
                        modifier = Modifier.size(26.dp)
                    )
                }
                IconButton(onClick = onOpenCalendar) {
                    Icon(
                        painter = painterResource(R.drawable.ic_calendar),
                        contentDescription = "Open calendar",
                        modifier = Modifier.size(26.dp)
                    )
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        painter = painterResource(R.drawable.ic_settings),
                        contentDescription = "Settings and backup",
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }

        if (timerState?.isActive == true) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenTimer() },
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_timer),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                if (timerState?.isRunning == true) "Timer running" else "Timer paused",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                topicById[timerState?.topicId]?.name ?: "Study session",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        if (pomodoroState.isActive) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenTimer() },
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_timer),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                "Pomodoro · ${pomodoroState.phase}" +
                                    if (pomodoroState.isRunning) {
                                        " · ${StudyLogic.formatClock(PomodoroLogic.phaseRemainingMs(pomodoroState, nowMs))} left"
                                    } else {
                                        " · paused"
                                    },
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                topicById[pomodoroState.topicId]?.name ?: "Study session",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard(
                        iconRes = R.drawable.ic_timer,
                        value = StudyLogic.formatDuration(stats.todayMs),
                        label = "Today's study",
                        accent = Color(0xFF42A5F5),
                        modifier = Modifier.weight(1f),
                        onClick = onOpenTimer
                    )
                    StatCard(
                        iconRes = R.drawable.ic_book,
                        value = "${stats.completedTopics}/${stats.topicCount}",
                        label = "Topics completed",
                        accent = Color(0xFF66BB6A),
                        modifier = Modifier.weight(1f),
                        onClick = onOpenSubjects
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard(
                        iconRes = R.drawable.ic_refresh,
                        value = (stats.revisionsDueToday + stats.revisionsOverdue).toString(),
                        label = "Revisions due",
                        accent = Color(0xFFFFA726),
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        iconRes = R.drawable.ic_quiz,
                        value = stats.mcqsAttempted.toString(),
                        label = if (accuracy != null) "MCQs · $accuracy% accurate" else "MCQs attempted",
                        accent = Color(0xFFAB47BC),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            // FlowRow: buttons keep their full labels and wrap to the
            // next line instead of truncating on narrow screens.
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
                    Text("Start timer", maxLines = 1, softWrap = false, fontSize = 13.sp)
                }
                OutlinedButton(
                    onClick = { showAddTopic = true },
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text("Add topic", maxLines = 1, softWrap = false, fontSize = 13.sp)
                }
                OutlinedButton(
                    onClick = { showAddSubject = true },
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text("Add subject", maxLines = 1, softWrap = false, fontSize = 13.sp)
                }
                OutlinedButton(
                    onClick = onOpenCalendar,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_calendar),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Calendar", maxLines = 1, softWrap = false, fontSize = 13.sp)
                }
                OutlinedButton(
                    onClick = { onOpenPlanner(today) },
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_list),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Planner", maxLines = 1, softWrap = false, fontSize = 13.sp)
                }
                Button(
                    onClick = onOpenAssistant,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_assistant),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Assistant", maxLines = 1, softWrap = false, fontSize = 13.sp)
                }
            }
        }

        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenPlanner(today) },
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Today's plan",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            if (todayPlan.isEmpty()) {
                                "Nothing planned"
                            } else {
                                "${PlannerLogic.doneCount(todayPlan)}/${todayPlan.size} done"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (overduePlan.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "${StudyLogic.countLabel(overduePlan.size, "overdue item")} from earlier days",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFEF5350)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    if (todayPlan.isEmpty()) {
                        Text(
                            "Plan today's topics in one tap — pending items can move to tomorrow.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        todayPlan.take(4).forEach { item ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = item.done,
                                    onCheckedChange = { done ->
                                        viewModel.setPlannerItemDone(item, done)
                                    }
                                )
                                Text(
                                    item.title,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = if (item.done) {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                                item.topicId?.let { topicById[it] }?.confidence?.let { conf ->
                                    ConfidenceDot(conf)
                                }
                            }
                        }
                        if (todayPlan.size > 4) {
                            Text(
                                "+${todayPlan.size - 4} more in the planner",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onOpenPlanner(today) },
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Text("Open planner", maxLines = 1, softWrap = false, fontSize = 13.sp)
                        }
                        OutlinedButton(
                            onClick = { onOpenPlanner(today.plusDays(1)) },
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Text("Plan tomorrow", maxLines = 1, softWrap = false, fontSize = 13.sp)
                        }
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Targets",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "Today ${todayProgress.overallPercent}% · Week ${weekProgress.overallPercent}%",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Today",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    TargetProgressRow(
                        label = "Study",
                        achievedText = StudyLogic.formatDuration(todayProgress.study.achieved * 60000L),
                        targetText = StudyLogic.formatDuration(todayProgress.study.target * 60000L),
                        percent = todayProgress.study.percent,
                        color = Color(0xFF42A5F5)
                    )
                    Spacer(Modifier.height(8.dp))
                    TargetProgressRow(
                        label = "MCQs",
                        achievedText = todayProgress.mcqs.achieved.toString(),
                        targetText = todayProgress.mcqs.target.toString(),
                        percent = todayProgress.mcqs.percent,
                        color = Color(0xFFAB47BC)
                    )
                    Spacer(Modifier.height(8.dp))
                    TargetProgressRow(
                        label = "Topics",
                        achievedText = todayProgress.topics.achieved.toString(),
                        targetText = todayProgress.topics.target.toString(),
                        percent = todayProgress.topics.percent,
                        color = Color(0xFF66BB6A)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "This week (Mon–Sun)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    TargetProgressRow(
                        label = "Study",
                        achievedText = StudyLogic.formatDuration(weekProgress.study.achieved * 60000L),
                        targetText = StudyLogic.formatDuration(weekProgress.study.target * 60000L),
                        percent = weekProgress.study.percent,
                        color = Color(0xFF42A5F5)
                    )
                    Spacer(Modifier.height(8.dp))
                    TargetProgressRow(
                        label = "MCQs",
                        achievedText = weekProgress.mcqs.achieved.toString(),
                        targetText = weekProgress.mcqs.target.toString(),
                        percent = weekProgress.mcqs.percent,
                        color = Color(0xFFAB47BC)
                    )
                    Spacer(Modifier.height(8.dp))
                    TargetProgressRow(
                        label = "Topics",
                        achievedText = weekProgress.topics.achieved.toString(),
                        targetText = weekProgress.topics.target.toString(),
                        percent = weekProgress.topics.percent,
                        color = Color(0xFF66BB6A)
                    )
                }
            }
        }

        if (weakTopics.isNotEmpty()) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenWeakTopics() },
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFFEF5350).copy(alpha = 0.12f)
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ConfidenceDot("Weak")
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Weak topics (${weakTopics.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "View all",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        weakTopics.take(3).forEach { topic ->
                            Text(
                                "• ${topic.name} · ${subjectById[topic.subjectId]?.name ?: ""}",
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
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
                    LabelValueRow("Total study time", StudyLogic.formatDuration(stats.totalMs))
                    LabelValueRow("Subjects / topics", "${stats.subjectCount} / ${stats.topicCount}")
                    LabelValueRow("Completed / pending", "${stats.completedTopics} / ${stats.pendingTopics}")
                    LabelValueRow("Videos watched", stats.videosWatched.toString())
                    LabelValueRow("Tests completed", stats.testsCompleted.toString())
                    LabelValueRow(
                        "Revisions",
                        "${stats.revisionsDueToday} today · ${stats.revisionsOverdue} overdue · ${stats.revisionsUpcoming7} in next 7 days"
                    )
                }
            }
        }

        item { SectionTitle("My subjects") }
        if (subjects.isEmpty()) {
            item {
                EmptyState(
                    title = "No subjects yet",
                    message = "Add a subject to start tracking topics, timers and revisions."
                )
            }
        } else {
            items(subjects, key = { it.id }) { subject ->
                val subjectTopics = topics.filter { it.subjectId == subject.id }
                val percent = StudyLogic.completionPercent(subjectTopics)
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
                            SubjectIconTile(subject.iconKey, subject.colorArgb, size = 40)
                            Spacer(Modifier.width(12.dp))
                            Text(
                                subject.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "$percent%",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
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

        item { SectionTitle("Today's revisions") }
        if (todaysRevisions.isEmpty()) {
            item {
                EmptyState(
                    title = "Nothing due today",
                    message = "Revisions due today or overdue will appear here."
                )
            }
        } else {
            items(todaysRevisions, key = { it.id }) { revision ->
                val topic = topicById[revision.topicId]
                val overdue = StudyLogic.isOverdue(revision, today)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                        .clickable { topic?.let { onOpenTopic(it.id) } },
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_calendar),
                            contentDescription = null,
                            tint = Color(0xFFFF7043),
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                topic?.name ?: "Topic",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${subjectById[topic?.subjectId]?.name ?: ""} · Revision ${numbers[revision.id] ?: ""}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        DuePill(
                            text = if (overdue) "Overdue" else "Due today",
                            color = if (overdue) Color(0xFFEF5350) else Color(0xFFFF7043)
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showAddSubject) {
        SubjectEditorDialog(
            initial = null,
            onDismiss = { showAddSubject = false },
            onSave = { subject ->
                viewModel.saveSubject(subject)
                showAddSubject = false
            }
        )
    }
    if (showAddTopic) {
        TopicEditorDialog(
            viewModel = viewModel,
            initial = null,
            presetSubjectId = subjects.firstOrNull()?.id,
            onDismiss = { showAddTopic = false },
            onSave = { topic ->
                viewModel.saveTopic(topic)
                showAddTopic = false
            }
        )
    }
}
