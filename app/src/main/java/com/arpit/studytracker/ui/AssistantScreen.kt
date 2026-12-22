package com.arpit.studytracker.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arpit.studytracker.R
import com.arpit.studytracker.data.SettingsStore
import com.arpit.studytracker.data.Topic
import com.arpit.studytracker.util.AssistantLogic
import java.time.LocalDate

private data class ChatMessage(
    val fromUser: Boolean,
    val text: String,
    val planSuggestionTopicIds: List<Long> = emptyList(),
    val planAdded: Boolean = false
)

/**
 * Offline smart assistant chat (v1.4). All replies come from
 * [AssistantLogic] over the live app data — no network, no model.
 * Chat history lives in memory for this screen only.
 */
@Composable
fun AssistantScreen(
    viewModel: StudyViewModel,
    onBack: () -> Unit,
    onOpenTimer: () -> Unit
) {
    val subjects by viewModel.subjects.collectAsStateWithLifecycle()
    val topics by viewModel.topics.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val revisions by viewModel.revisions.collectAsStateWithLifecycle()
    val plannerItems by viewModel.plannerItems.collectAsStateWithLifecycle()
    val mcqActivity by viewModel.mcqActivity.collectAsStateWithLifecycle()
    val targets by viewModel.targets.collectAsStateWithLifecycle()
    val timerState by viewModel.timerState.collectAsStateWithLifecycle()
    val pomodoroState by viewModel.pomodoroState.collectAsStateWithLifecycle()

    val messages = remember {
        mutableStateListOf(ChatMessage(fromUser = false, text = AssistantLogic.WELCOME))
    }
    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }

    fun executeActions(actions: List<AssistantLogic.Action>) {
        actions.forEach { action ->
            when (action) {
                is AssistantLogic.Action.AddTopic ->
                    viewModel.saveTopic(Topic(subjectId = action.subjectId, name = action.topicName))
                is AssistantLogic.Action.SetTopicStatus ->
                    topics.firstOrNull { it.id == action.topicId }?.let { topic ->
                        viewModel.setTopicStatus(topic, action.status)
                    }
                is AssistantLogic.Action.AddToPlan ->
                    viewModel.addPlannerItem(action.date, action.topicId, action.topicName)
                is AssistantLogic.Action.StartTimer -> {
                    val topic = topics.firstOrNull { it.id == action.topicId }
                    if (topic != null) {
                        if (action.pomodoro) {
                            viewModel.setTimerMode(SettingsStore.TIMER_MODE_POMODORO)
                            viewModel.startPomodoro(topic.id, topic.subjectId, action.focusMinutes, 5)
                        } else {
                            viewModel.setTimerMode(SettingsStore.TIMER_MODE_NORMAL)
                            viewModel.startTimer(topic.id, topic.subjectId)
                        }
                    }
                }
            }
        }
    }

    fun send(text: String) {
        val trimmed = text.trim()
        if (trimmed.isBlank()) return
        messages += ChatMessage(fromUser = true, text = trimmed)
        val busyTopicName = when {
            timerState?.isActive == true ->
                topics.firstOrNull { it.id == timerState?.topicId }?.name ?: "Study session"
            pomodoroState.isActive ->
                topics.firstOrNull { it.id == pomodoroState.topicId }?.name ?: "Study session"
            else -> null
        }
        val reply = AssistantLogic.answer(
            trimmed,
            AssistantLogic.Data(
                subjects = subjects,
                topics = topics,
                sessions = sessions,
                revisions = revisions,
                plannerItems = plannerItems,
                mcqActivity = mcqActivity,
                targets = targets,
                today = LocalDate.now(),
                timerBusyTopicName = busyTopicName
            )
        )
        executeActions(reply.actions)
        messages += ChatMessage(
            fromUser = false,
            text = reply.text,
            planSuggestionTopicIds = reply.planSuggestionTopicIds
        )
        input = ""
        if (reply.openTimer) onOpenTimer()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    painter = painterResource(R.drawable.ic_back),
                    contentDescription = "Back",
                    modifier = Modifier.size(24.dp)
                )
            }
            Icon(
                painter = painterResource(R.drawable.ic_assistant),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(26.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Assistant",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Offline · works on your own study data",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            itemsIndexed(messages) { index, message ->
                AnimatedVisibility(
                    visible = true,
                    enter = fadeIn(spring()) + slideInVertically(spring()) { it / 3 }
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = if (message.fromUser) Alignment.End else Alignment.Start
                    ) {
                        Box(
                            modifier = Modifier
                                .widthIn(max = 320.dp)
                                .clip(
                                    RoundedCornerShape(
                                        topStart = 20.dp,
                                        topEnd = 20.dp,
                                        bottomStart = if (message.fromUser) 20.dp else 6.dp,
                                        bottomEnd = if (message.fromUser) 6.dp else 20.dp
                                    )
                                )
                                .background(
                                    if (message.fromUser) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    }
                                )
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(
                                message.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (message.fromUser) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                        if (!message.fromUser && message.planSuggestionTopicIds.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    val today = LocalDate.now()
                                    message.planSuggestionTopicIds.forEach { topicId ->
                                        topics.firstOrNull { it.id == topicId }?.let { topic ->
                                            viewModel.addPlannerItem(today, topic.id, topic.name)
                                        }
                                    }
                                    messages[index] = message.copy(planAdded = true)
                                    messages += ChatMessage(
                                        fromUser = false,
                                        text = "Ho gaya — ${message.planSuggestionTopicIds.size} topics aaj ke plan mein add kar diye. " +
                                            "Planner mein dekh sakte ho."
                                    )
                                },
                                enabled = !message.planAdded,
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    if (message.planAdded) "Added to today's plan" else "Add these to today's plan",
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }

        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(AssistantLogic.SUGGESTION_CHIPS) { chip ->
                FilterChip(
                    selected = false,
                    onClick = { send(chip) },
                    label = { Text(chip, maxLines = 1, softWrap = false) }
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Poochho ya command do…") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { send(input) }),
                shape = RoundedCornerShape(24.dp)
            )
            Spacer(Modifier.width(8.dp))
            IconButton(
                onClick = { send(input) },
                enabled = input.isNotBlank()
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_send),
                    contentDescription = "Send",
                    tint = if (input.isNotBlank()) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}
