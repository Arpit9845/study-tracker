package com.arpit.studytracker.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arpit.studytracker.R
import com.arpit.studytracker.data.SettingsStore
import com.arpit.studytracker.data.Subject
import com.arpit.studytracker.data.Topic
import com.arpit.studytracker.util.Dates
import com.arpit.studytracker.util.PomodoroLogic
import com.arpit.studytracker.util.PomodoroPhase
import com.arpit.studytracker.util.StudyLogic
import com.arpit.studytracker.util.TimerLogic
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimerScreen(viewModel: StudyViewModel) {
    val subjects by viewModel.subjects.collectAsStateWithLifecycle()
    val topics by viewModel.topics.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val timerState by viewModel.timerState.collectAsStateWithLifecycle()
    val pomodoroState by viewModel.pomodoroState.collectAsStateWithLifecycle()
    val timerMode by viewModel.timerMode.collectAsStateWithLifecycle()
    val pomodoroMessage by viewModel.pomodoroMessage.collectAsStateWithLifecycle()

    var selectedSubjectId by remember { mutableStateOf<Long?>(null) }
    var selectedTopicId by remember { mutableStateOf<Long?>(null) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showStopCurrent by remember { mutableStateOf(false) }
    var pendingTopicId by remember { mutableStateOf<Long?>(null) }
    var savedMessage by remember { mutableStateOf<String?>(null) }
    var showManual by remember { mutableStateOf(false) }
    var showStopNormalForPomodoro by remember { mutableStateOf(false) }
    var showStopPomodoroForNormal by remember { mutableStateOf(false) }

    val active = timerState?.takeIf { it.isActive }
    val activeTopic = topics.firstOrNull { it.id == active?.topicId }
    val activeSubject = subjects.firstOrNull { it.id == active?.subjectId }
    val pomodoroActive = pomodoroState.takeIf { it.isActive }
    val pomodoroTopic = topics.firstOrNull { it.id == pomodoroActive?.topicId }
    val pomodoroSubject = subjects.firstOrNull { it.id == pomodoroActive?.subjectId }
    val pomodoroMode = timerMode == SettingsStore.TIMER_MODE_POMODORO

    LaunchedEffect(active?.isRunning, pomodoroActive?.isRunning) {
        nowMs = System.currentTimeMillis()
        while (active?.isRunning == true || pomodoroActive?.isRunning == true) {
            delay(500)
            nowMs = System.currentTimeMillis()
            if (pomodoroActive?.isRunning == true) viewModel.onPomodoroTick()
        }
    }

    val effectiveSubjectId = selectedSubjectId ?: subjects.firstOrNull()?.id
    val subjectTopics = topics.filter { it.subjectId == effectiveSubjectId }
    val effectiveTopicId = selectedTopicId?.takeIf { id -> subjectTopics.any { it.id == id } }
        ?: subjectTopics.firstOrNull()?.id
    val selectedTopic = topics.firstOrNull { it.id == effectiveTopicId }
    val sessionsTopicId = pomodoroActive?.topicId ?: active?.topicId ?: effectiveTopicId
    val sessionsTopic = topics.firstOrNull { it.id == sessionsTopicId }
    val selectedSessions = sessions.filter { it.topicId == sessionsTopicId }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                "Study Timer",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                "One timer at a time. It keeps running even if you close the app.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                FilterChip(
                    selected = !pomodoroMode,
                    onClick = { viewModel.setTimerMode(SettingsStore.TIMER_MODE_NORMAL) },
                    label = { Text("Normal", fontSize = 13.sp, maxLines = 1, softWrap = false) }
                )
                FilterChip(
                    selected = pomodoroMode,
                    onClick = { viewModel.setTimerMode(SettingsStore.TIMER_MODE_POMODORO) },
                    label = { Text("Pomodoro", fontSize = 13.sp, maxLines = 1, softWrap = false) }
                )
            }
        }

        if (subjects.isEmpty() || topics.isEmpty()) {
            item {
                EmptyState(
                    title = "Nothing to time yet",
                    message = "Add a subject and a topic first, then start the timer here."
                )
            }
        } else {
            item {
                AnimatedContent(
                    targetState = pomodoroMode,
                    transitionSpec = {
                        (fadeIn(tween(220)) + slideInHorizontally(tween(220)) { it / 6 }) togetherWith
                            (fadeOut(tween(180)) + slideOutHorizontally(tween(180)) { -it / 6 })
                    },
                    label = "timerMode"
                ) { isPomodoro ->
                    if (isPomodoro) {
                        PomodoroCard(
                            viewModel = viewModel,
                            subjects = subjects,
                            pomodoroActive = pomodoroActive,
                            pomodoroTopic = pomodoroTopic,
                            pomodoroSubject = pomodoroSubject,
                            normalActiveTopicName = activeTopic?.name,
                            nowMs = nowMs,
                            effectiveSubjectId = effectiveSubjectId,
                            subjectTopics = subjectTopics,
                            effectiveTopicId = effectiveTopicId,
                            selectedTopic = selectedTopic,
                            onSelectSubject = { id ->
                                selectedSubjectId = id
                                selectedTopicId = null
                            },
                            onSelectTopic = { selectedTopicId = it },
                            onStartBlockedByNormal = { showStopNormalForPomodoro = true },
                            onStopped = { minutes ->
                                savedMessage = if (minutes >= 1) {
                                    "Pomodoro stopped · ${minutes}m saved for ${pomodoroTopic?.name ?: "topic"}."
                                } else {
                                    "Pomodoro stopped · under a minute of focus, nothing saved."
                                }
                            }
                        )
                    } else {
                        NormalTimerCard(
                            viewModel = viewModel,
                            subjects = subjects,
                            active = active,
                            activeTopic = activeTopic,
                            activeSubject = activeSubject,
                            pomodoroActiveTopicName = pomodoroTopic?.name,
                            nowMs = nowMs,
                            effectiveSubjectId = effectiveSubjectId,
                            subjectTopics = subjectTopics,
                            effectiveTopicId = effectiveTopicId,
                            selectedTopic = selectedTopic,
                            onSelectSubject = { id ->
                                selectedSubjectId = id
                                selectedTopicId = null
                            },
                            onSelectTopic = { selectedTopicId = it },
                            onStartBlockedByPomodoro = { showStopPomodoroForNormal = true },
                            onStopped = { duration ->
                                savedMessage = if (duration >= 1000) {
                                    "Saved ${StudyLogic.formatDuration(duration)} for ${activeTopic?.name ?: "topic"}."
                                } else {
                                    "Session too short to save."
                                }
                            },
                            onStarted = { savedMessage = null }
                        )
                    }
                }
            }

            if (pomodoroMessage != null) {
                item {
                    MessageCard(
                        text = pomodoroMessage!!,
                        onDismiss = { viewModel.clearPomodoroMessage() }
                    )
                }
            }

            if (savedMessage != null) {
                item {
                    MessageCard(
                        text = savedMessage!!,
                        onDismiss = { savedMessage = null }
                    )
                }
            }

            if (!pomodoroMode && active != null && selectedTopic != null && active.topicId != selectedTopic.id) {
                item {
                    OutlinedButton(
                        onClick = {
                            pendingTopicId = selectedTopic.id
                            showStopCurrent = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "Switch to ${selectedTopic.name}",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionTitle(
                        "Sessions${sessionsTopic?.let { " · ${it.name}" } ?: ""}",
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        enabled = sessionsTopic != null,
                        onClick = { showManual = true },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text("Add time", maxLines = 1, softWrap = false, fontSize = 13.sp)
                    }
                }
            }

            if (selectedSessions.isEmpty()) {
                item {
                    EmptyState(
                        title = "No sessions yet",
                        message = "Sessions for the selected topic will appear here."
                    )
                }
            } else {
                items(selectedSessions, key = { it.id }) { session ->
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
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showStopCurrent) {
        AlertDialog(
            onDismissRequest = { showStopCurrent = false },
            title = { Text("Timer already running") },
            text = {
                Text(
                    "Stop the current timer for \"${activeTopic?.name ?: ""}\" and save it before starting another topic?"
                )
            },
            confirmButton = {
                Button(onClick = {
                    val targetId = pendingTopicId
                    viewModel.stopTimer {
                        val topic = topics.firstOrNull { it.id == targetId }
                        if (topic != null) {
                            viewModel.startTimer(topic.id, topic.subjectId)
                        }
                    }
                    showStopCurrent = false
                }) { Text("Stop & switch", maxLines = 1, softWrap = false) }
            },
            dismissButton = {
                TextButton(onClick = { showStopCurrent = false }) { Text("Cancel") }
            }
        )
    }

    if (showStopNormalForPomodoro) {
        AlertDialog(
            onDismissRequest = { showStopNormalForPomodoro = false },
            title = { Text("Normal timer is running") },
            text = {
                Text(
                    "Only one timer can run at a time. Stop the normal timer for " +
                        "\"${activeTopic?.name ?: ""}\" and save it, then start the Pomodoro?"
                )
            },
            confirmButton = {
                Button(onClick = {
                    val topic = selectedTopic
                    viewModel.stopTimer {
                        if (topic != null) {
                            viewModel.startPomodoro(
                                topic.id,
                                topic.subjectId,
                                viewModel.settings.pomodoroFocusMinutes,
                                viewModel.settings.pomodoroBreakMinutes
                            )
                        }
                    }
                    showStopNormalForPomodoro = false
                }) { Text("Stop & start", maxLines = 1, softWrap = false) }
            },
            dismissButton = {
                TextButton(onClick = { showStopNormalForPomodoro = false }) { Text("Cancel") }
            }
        )
    }

    if (showStopPomodoroForNormal) {
        AlertDialog(
            onDismissRequest = { showStopPomodoroForNormal = false },
            title = { Text("Pomodoro is running") },
            text = {
                Text(
                    "Only one timer can run at a time. Stop the Pomodoro for " +
                        "\"${pomodoroTopic?.name ?: ""}\" (focus time so far will be saved) " +
                        "and start the normal timer?"
                )
            },
            confirmButton = {
                Button(onClick = {
                    val topic = selectedTopic
                    viewModel.stopPomodoro {
                        if (topic != null) {
                            viewModel.startTimer(topic.id, topic.subjectId)
                        }
                    }
                    showStopPomodoroForNormal = false
                }) { Text("Stop & start", maxLines = 1, softWrap = false) }
            },
            dismissButton = {
                TextButton(onClick = { showStopPomodoroForNormal = false }) { Text("Cancel") }
            }
        )
    }

    if (showManual && sessionsTopic != null) {
        ManualTimeDialog(
            onDismiss = { showManual = false },
            onSave = { date, durationMs ->
                viewModel.addManualSession(sessionsTopic.id, date, durationMs)
                showManual = false
            }
        )
    }
}

@Composable
private fun MessageCard(text: String, onDismiss: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF66BB6A).copy(alpha = 0.18f)
        )
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_check),
                contentDescription = null,
                tint = Color(0xFF66BB6A),
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(text, modifier = Modifier.weight(1f))
            IconButton(onClick = onDismiss) {
                Icon(
                    painter = painterResource(R.drawable.ic_close),
                    contentDescription = "Dismiss",
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/** Animated circular progress ring with centered content. */
@Composable
private fun TimerRing(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(450),
        label = "timerRing"
    )
    Box(modifier = modifier.size(220.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(220.dp)) {
            val stroke = 14.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(
                color = color.copy(alpha = 0.16f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = animatedProgress * 360f,
                useCenter = false,
                topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            content()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SubjectTopicPicker(
    subjects: List<Subject>,
    subjectTopics: List<Topic>,
    effectiveSubjectId: Long?,
    effectiveTopicId: Long?,
    onSelectSubject: (Long) -> Unit,
    onSelectTopic: (Long) -> Unit
) {
    Text(
        "Subject",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(Modifier.height(6.dp))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        subjects.forEach { subject ->
            FilterChip(
                selected = effectiveSubjectId == subject.id,
                onClick = { onSelectSubject(subject.id) },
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
    Spacer(Modifier.height(12.dp))
    Text(
        "Topic",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(Modifier.height(6.dp))
    if (subjectTopics.isEmpty()) {
        Text(
            "No topics in this subject yet. Add one from the Subjects tab.",
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    } else {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            subjectTopics.sortedBy { it.name.lowercase() }.forEach { topic ->
                FilterChip(
                    selected = effectiveTopicId == topic.id,
                    onClick = { onSelectTopic(topic.id) },
                    label = {
                        Text(
                            topic.name,
                            fontSize = 12.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NormalTimerCard(
    viewModel: StudyViewModel,
    subjects: List<Subject>,
    active: com.arpit.studytracker.data.TimerState?,
    activeTopic: Topic?,
    activeSubject: Subject?,
    pomodoroActiveTopicName: String?,
    nowMs: Long,
    effectiveSubjectId: Long?,
    subjectTopics: List<Topic>,
    effectiveTopicId: Long?,
    selectedTopic: Topic?,
    onSelectSubject: (Long) -> Unit,
    onSelectTopic: (Long) -> Unit,
    onStartBlockedByPomodoro: () -> Unit,
    onStopped: (Long) -> Unit,
    onStarted: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (active != null) {
              Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 400.dp),
                contentAlignment = Alignment.Center
              ) {
               Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "${activeSubject?.name ?: ""} · ${activeTopic?.name ?: ""}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                val elapsed = TimerLogic.elapsedMs(active, nowMs)
                TimerRing(
                    progress = (elapsed % 60000L) / 60000f,
                    color = if (active.isRunning) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                ) {
                    Text(
                        StudyLogic.formatClock(elapsed),
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = if (active.isRunning) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    Text(
                        if (active.isRunning) "Running" else "Paused",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(16.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (active.isRunning) {
                        Button(onClick = { viewModel.pauseTimer() }) {
                            Icon(
                                painter = painterResource(R.drawable.ic_pause),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Pause", maxLines = 1, softWrap = false)
                        }
                    } else {
                        Button(onClick = { viewModel.resumeTimer() }) {
                            Icon(
                                painter = painterResource(R.drawable.ic_play),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Resume", maxLines = 1, softWrap = false)
                        }
                    }
                    OutlinedButton(onClick = {
                        viewModel.stopTimer { duration -> onStopped(duration) }
                    }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_stop),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Stop & save", maxLines = 1, softWrap = false)
                    }
                }
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { viewModel.discardTimer() }) {
                    Text("Discard without saving", maxLines = 1, softWrap = false)
                }
               }
              }
            } else {
                if (pomodoroActiveTopicName != null) {
                    Text(
                        "A Pomodoro is running for \"$pomodoroActiveTopicName\". " +
                            "Starting the normal timer will ask to stop it first.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                }
                Text(
                    "Pick a subject and topic, then start.",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                SubjectTopicPicker(
                    subjects = subjects,
                    subjectTopics = subjectTopics,
                    effectiveSubjectId = effectiveSubjectId,
                    effectiveTopicId = effectiveTopicId,
                    onSelectSubject = onSelectSubject,
                    onSelectTopic = onSelectTopic
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    enabled = selectedTopic != null,
                    onClick = {
                        val topic = selectedTopic ?: return@Button
                        if (pomodoroActiveTopicName != null) {
                            onStartBlockedByPomodoro()
                        } else {
                            viewModel.startTimer(topic.id, topic.subjectId)
                            onStarted()
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_play),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "Start studying ${selectedTopic?.name ?: ""}",
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PomodoroCard(
    viewModel: StudyViewModel,
    subjects: List<Subject>,
    pomodoroActive: com.arpit.studytracker.util.PomodoroState?,
    pomodoroTopic: Topic?,
    pomodoroSubject: Subject?,
    normalActiveTopicName: String?,
    nowMs: Long,
    effectiveSubjectId: Long?,
    subjectTopics: List<Topic>,
    effectiveTopicId: Long?,
    selectedTopic: Topic?,
    onSelectSubject: (Long) -> Unit,
    onSelectTopic: (Long) -> Unit,
    onStartBlockedByNormal: () -> Unit,
    onStopped: (Int) -> Unit
) {
    var preset by remember { mutableStateOf(viewModel.settings.pomodoroPreset) }
    var customFocus by remember {
        mutableStateOf(viewModel.settings.pomodoroFocusMinutes.toString())
    }
    var customBreak by remember {
        mutableStateOf(viewModel.settings.pomodoroBreakMinutes.toString())
    }
    var customError by remember { mutableStateOf<String?>(null) }

    fun chosenMinutes(): Pair<Int, Int>? {
        return when (preset) {
            "25/5" -> 25 to 5
            "45/10" -> 45 to 10
            "50/10" -> 50 to 10
            else -> {
                val focus = customFocus.toIntOrNull()
                val brk = customBreak.toIntOrNull()
                if (focus == null || brk == null || focus !in 1..240 || brk !in 1..120) {
                    null
                } else {
                    focus to brk
                }
            }
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (pomodoroActive != null) {
              Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 400.dp),
                contentAlignment = Alignment.Center
              ) {
               Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val phaseColor = when (pomodoroActive.phase) {
                    PomodoroPhase.BREAK -> Color(0xFF66BB6A)
                    PomodoroPhase.LONG_BREAK -> Color(0xFFAB47BC)
                    else -> MaterialTheme.colorScheme.primary
                }
                Text(
                    "${pomodoroSubject?.name ?: ""} · ${pomodoroTopic?.name ?: ""}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                DuePill(pomodoroActive.phase, phaseColor)
                Spacer(Modifier.height(12.dp))
                TimerRing(
                    progress = PomodoroLogic.phaseProgress(pomodoroActive, nowMs),
                    color = if (pomodoroActive.isRunning) {
                        phaseColor
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                ) {
                    Text(
                        StudyLogic.formatClock(
                            PomodoroLogic.phaseRemainingMs(pomodoroActive, nowMs)
                        ),
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = phaseColor
                    )
                    Text(
                        if (pomodoroActive.isRunning) {
                            PomodoroLogic.cycleLabel(pomodoroActive)
                        } else {
                            "Paused · ${PomodoroLogic.cycleLabel(pomodoroActive)}"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Focus ${pomodoroActive.focusMinutes}m · Break ${pomodoroActive.breakMinutes}m · " +
                        "Long break ${pomodoroActive.longBreakMinutes}m · " +
                        "${pomodoroActive.totalCompletedFocus} focus done",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(16.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (pomodoroActive.isRunning) {
                        Button(onClick = { viewModel.pausePomodoro() }) {
                            Icon(
                                painter = painterResource(R.drawable.ic_pause),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Pause", maxLines = 1, softWrap = false)
                        }
                    } else {
                        Button(onClick = { viewModel.resumePomodoro() }) {
                            Icon(
                                painter = painterResource(R.drawable.ic_play),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Resume", maxLines = 1, softWrap = false)
                        }
                    }
                    OutlinedButton(onClick = { viewModel.skipPomodoroPhase() }) {
                        Text("Skip phase", maxLines = 1, softWrap = false)
                    }
                    OutlinedButton(onClick = {
                        viewModel.stopPomodoro { minutes -> onStopped(minutes) }
                    }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_stop),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Stop", maxLines = 1, softWrap = false)
                    }
                }
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { viewModel.discardPomodoro() }) {
                    Text("Discard without saving", maxLines = 1, softWrap = false)
                }
               }
              }
            } else {
                if (normalActiveTopicName != null) {
                    Text(
                        "The normal timer is running for \"$normalActiveTopicName\". " +
                            "Starting a Pomodoro will ask to stop it first.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                }
                Text(
                    "Focus in cycles, rest in between.",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                SubjectTopicPicker(
                    subjects = subjects,
                    subjectTopics = subjectTopics,
                    effectiveSubjectId = effectiveSubjectId,
                    effectiveTopicId = effectiveTopicId,
                    onSelectSubject = onSelectSubject,
                    onSelectTopic = onSelectTopic
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    "Focus / break (minutes)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    listOf("25/5", "45/10", "50/10", "Custom").forEach { option ->
                        FilterChip(
                            selected = preset == option,
                            onClick = {
                                preset = option
                                viewModel.settings.pomodoroPreset = option
                                customError = null
                            },
                            label = { Text(option, fontSize = 13.sp, maxLines = 1, softWrap = false) }
                        )
                    }
                }
                AnimatedVisibility(
                    visible = preset == "Custom",
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Column {
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = customFocus,
                                onValueChange = {
                                    customFocus = it.filter { c -> c.isDigit() }
                                    customError = null
                                },
                                label = { Text("Focus minutes") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = customBreak,
                                onValueChange = {
                                    customBreak = it.filter { c -> c.isDigit() }
                                    customError = null
                                },
                                label = { Text("Break minutes") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (customError != null) {
                            Spacer(Modifier.height(6.dp))
                            Text(customError!!, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "Long break of 15 minutes after every 4 completed focus cycles. " +
                        "Finished focus time is saved to the topic automatically.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    enabled = selectedTopic != null,
                    onClick = {
                        val topic = selectedTopic ?: return@Button
                        val minutes = chosenMinutes()
                        if (minutes == null) {
                            customError = "Focus must be 1–240 and break 1–120 minutes."
                            return@Button
                        }
                        // Persist the choice so the stop-normal dialog
                        // and the next visit use the same numbers.
                        viewModel.settings.pomodoroFocusMinutes = minutes.first
                        viewModel.settings.pomodoroBreakMinutes = minutes.second
                        if (normalActiveTopicName != null) {
                            onStartBlockedByNormal()
                        } else {
                            viewModel.startPomodoro(
                                topic.id, topic.subjectId, minutes.first, minutes.second
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_play),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "Start Pomodoro",
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
