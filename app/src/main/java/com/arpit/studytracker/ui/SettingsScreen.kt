package com.arpit.studytracker.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arpit.studytracker.R
import com.arpit.studytracker.data.StudyTargets
import com.arpit.studytracker.data.ThemeMode
import com.arpit.studytracker.notify.RevisionNotifications
import com.arpit.studytracker.util.BackupJson
import com.arpit.studytracker.util.StudyLogic
import com.arpit.studytracker.util.XlsxStudy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(viewModel: StudyViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val intervals by viewModel.spacedIntervals.collectAsStateWithLifecycle()
    val notificationsEnabled by viewModel.notificationsEnabled.collectAsStateWithLifecycle()
    val subjects by viewModel.subjects.collectAsStateWithLifecycle()
    val topics by viewModel.topics.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val revisions by viewModel.revisions.collectAsStateWithLifecycle()
    val plannerItems by viewModel.plannerItems.collectAsStateWithLifecycle()
    val targets by viewModel.targets.collectAsStateWithLifecycle()

    var intervalsText by remember(intervals) { mutableStateOf(intervals) }
    var dailyStudyHours by remember(targets) { mutableStateOf((targets.dailyStudyMinutes / 60).toString()) }
    var dailyStudyMinutesPart by remember(targets) { mutableStateOf((targets.dailyStudyMinutes % 60).toString()) }
    var dailyMcqsText by remember(targets) { mutableStateOf(targets.dailyMcqs.toString()) }
    var dailyTopicsText by remember(targets) { mutableStateOf(targets.dailyTopics.toString()) }
    var weeklyStudyHours by remember(targets) { mutableStateOf((targets.weeklyStudyMinutes / 60).toString()) }
    var weeklyStudyMinutesPart by remember(targets) { mutableStateOf((targets.weeklyStudyMinutes % 60).toString()) }
    var weeklyMcqsText by remember(targets) { mutableStateOf(targets.weeklyMcqs.toString()) }
    var weeklyTopicsText by remember(targets) { mutableStateOf(targets.weeklyTopics.toString()) }
    var targetsError by remember { mutableStateOf<String?>(null) }
    var intervalsMessage by remember { mutableStateOf<String?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var pendingRestore by remember { mutableStateOf<BackupJson.BackupData?>(null) }
    var permissionGranted by remember {
        mutableStateOf(RevisionNotifications.hasPermission(context))
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionGranted = granted
        statusMessage = if (granted) {
            "Notifications allowed."
        } else {
            "Notifications are off. The app still works fully; revision reminders will not appear."
        }
    }

    val backupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val json = viewModel.buildBackupJson()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: throw IllegalStateException("Could not open file")
                }
                statusMessage = "Backup saved."
            } catch (e: Exception) {
                statusMessage = "Backup failed: ${e.message ?: "unknown error"}"
            }
        }
    }

    val excelLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(XlsxStudy.MIME_TYPE)
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val bytes = withContext(Dispatchers.Default) {
                    XlsxStudy.buildWorkbook(subjects, topics, sessions, revisions, LocalDate.now())
                }
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(bytes)
                    } ?: throw IllegalStateException("Could not open file")
                }
                statusMessage = "Excel file saved."
            } catch (e: Exception) {
                statusMessage = "Excel export failed: ${e.message ?: "unknown error"}"
            }
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val text = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText()
                        ?: throw IllegalStateException("Could not read file")
                }
                val result = BackupJson.parse(text)
                if (result.isValid) {
                    pendingRestore = result.data
                } else {
                    statusMessage = result.error ?: "That file could not be restored."
                }
            } catch (e: Exception) {
                statusMessage = "Restore failed: ${e.message ?: "unknown error"}. Your current data is unchanged."
            }
        }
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
                Text(
                    "Settings & backup",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (statusMessage != null) {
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
                            statusMessage!!,
                            modifier = Modifier.weight(1f),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        IconButton(onClick = { statusMessage = null }) {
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
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Appearance", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ThemeMode.ALL.forEach { mode ->
                            FilterChip(
                                selected = themeMode == mode,
                                onClick = { viewModel.setThemeMode(mode) },
                                label = { Text(mode, fontSize = 13.sp, maxLines = 1, softWrap = false) }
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
                    Text("Spaced revisions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Days after completing a topic when revisions are scheduled. " +
                            "Use comma-separated days, for example 1,3,7,15,30.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = intervalsText,
                        onValueChange = { intervalsText = it },
                        label = { Text("Revision intervals (days)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (intervalsMessage != null) {
                        Spacer(Modifier.height(6.dp))
                        Text(intervalsMessage!!, color = MaterialTheme.colorScheme.error)
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(onClick = {
                        val parsed = StudyLogic.parseIntervals(intervalsText)
                        if (parsed.isEmpty()) {
                            intervalsMessage = "Enter at least one positive number of days."
                        } else {
                            val normalized = parsed.joinToString(",")
                            viewModel.setSpacedIntervals(normalized)
                            intervalsText = normalized
                            intervalsMessage = null
                            statusMessage = "Revision intervals saved: $normalized days."
                        }
                    }) {
                        Text("Save intervals", maxLines = 1, softWrap = false)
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
                    Text("Study targets", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Daily and weekly goals for study time, MCQs and completed topics. " +
                            "Progress shows on the Dashboard and in Analytics.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("Daily targets", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = dailyStudyHours,
                            onValueChange = { dailyStudyHours = it.filter { c -> c.isDigit() } },
                            label = { Text("Study hours") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = dailyStudyMinutesPart,
                            onValueChange = { dailyStudyMinutesPart = it.filter { c -> c.isDigit() } },
                            label = { Text("Minutes") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = dailyMcqsText,
                            onValueChange = { dailyMcqsText = it.filter { c -> c.isDigit() } },
                            label = { Text("MCQs per day") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = dailyTopicsText,
                            onValueChange = { dailyTopicsText = it.filter { c -> c.isDigit() } },
                            label = { Text("Topics per day") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Text("Weekly targets", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = weeklyStudyHours,
                            onValueChange = { weeklyStudyHours = it.filter { c -> c.isDigit() } },
                            label = { Text("Study hours") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = weeklyStudyMinutesPart,
                            onValueChange = { weeklyStudyMinutesPart = it.filter { c -> c.isDigit() } },
                            label = { Text("Minutes") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = weeklyMcqsText,
                            onValueChange = { weeklyMcqsText = it.filter { c -> c.isDigit() } },
                            label = { Text("MCQs per week") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = weeklyTopicsText,
                            onValueChange = { weeklyTopicsText = it.filter { c -> c.isDigit() } },
                            label = { Text("Topics per week") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (targetsError != null) {
                        Spacer(Modifier.height(6.dp))
                        Text(targetsError!!, color = MaterialTheme.colorScheme.error)
                    }
                    Spacer(Modifier.height(12.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(onClick = {
                            val dailyStudy = (dailyStudyHours.toIntOrNull() ?: -1) * 60 +
                                (dailyStudyMinutesPart.toIntOrNull() ?: -1)
                            val weeklyStudy = (weeklyStudyHours.toIntOrNull() ?: -1) * 60 +
                                (weeklyStudyMinutesPart.toIntOrNull() ?: -1)
                            val dailyMcqs = dailyMcqsText.toIntOrNull() ?: -1
                            val dailyTopics = dailyTopicsText.toIntOrNull() ?: -1
                            val weeklyMcqs = weeklyMcqsText.toIntOrNull() ?: -1
                            val weeklyTopics = weeklyTopicsText.toIntOrNull() ?: -1
                            if (dailyStudy < 0 || weeklyStudy < 0 || dailyMcqs < 0 ||
                                dailyTopics < 0 || weeklyMcqs < 0 || weeklyTopics < 0
                            ) {
                                targetsError = "Enter numbers (0 or more) in every target field."
                            } else {
                                targetsError = null
                                viewModel.setTargets(
                                    StudyTargets(
                                        dailyStudyMinutes = dailyStudy,
                                        dailyMcqs = dailyMcqs,
                                        dailyTopics = dailyTopics,
                                        weeklyStudyMinutes = weeklyStudy,
                                        weeklyMcqs = weeklyMcqs,
                                        weeklyTopics = weeklyTopics
                                    )
                                )
                                statusMessage = "Study targets saved."
                            }
                        }) {
                            Text("Save targets", maxLines = 1, softWrap = false)
                        }
                        OutlinedButton(onClick = {
                            val defaults = StudyTargets()
                            viewModel.setTargets(defaults)
                            targetsError = null
                            statusMessage = "Targets reset to defaults (2h study, 50 MCQs, 2 topics daily)."
                        }) {
                            Text("Reset defaults", maxLines = 1, softWrap = false)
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
                    Text("Revision reminders", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "A daily check at about 8 AM notifies you when revisions are due or overdue. " +
                            "Tapping the notification opens the Revisions tab.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Daily reminders", modifier = Modifier.weight(1f))
                        Switch(
                            checked = notificationsEnabled,
                            onCheckedChange = { viewModel.setNotificationsEnabled(it) }
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (permissionGranted) {
                            "Notification permission: allowed"
                        } else {
                            "Notification permission: not allowed yet"
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (!permissionGranted) {
                            Button(
                                onClick = {
                                    if (Build.VERSION.SDK_INT >= 33) {
                                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        permissionGranted = true
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                            ) {
                                Text("Allow notifications", maxLines = 1, softWrap = false, fontSize = 13.sp)
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                val sent = RevisionNotifications.postTestNotification(context)
                                statusMessage = if (sent) {
                                    "Test notification sent. Check your notification shade."
                                } else {
                                    "Could not send: allow notifications first."
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_bell),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Send test", maxLines = 1, softWrap = false, fontSize = 13.sp)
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
                    Text("Backup & restore", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Backup saves all subjects, topics, sessions, revisions, planner items, " +
                            "MCQ history, targets and settings to one JSON file you choose. " +
                            "Restore replaces everything in the app with the backup after you confirm.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Current data: ${StudyLogic.countLabel(subjects.size, "subject")} · " +
                            "${StudyLogic.countLabel(topics.size, "topic")} · " +
                            "${StudyLogic.countLabel(sessions.size, "session")} · " +
                            "${StudyLogic.countLabel(revisions.size, "revision")} · " +
                            "${StudyLogic.countLabel(plannerItems.size, "plan item")}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(12.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                backupLauncher.launch("StudyTracker-backup-${LocalDate.now()}.json")
                            },
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_download),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Back up", maxLines = 1, softWrap = false, fontSize = 13.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                restoreLauncher.launch(
                                    arrayOf("application/json", "text/plain", "*/*")
                                )
                            },
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_upload),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Restore", maxLines = 1, softWrap = false, fontSize = 13.sp)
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
                    Text("Excel export", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Creates an .xlsx workbook: Summary (with target progress), one sheet per " +
                            "subject (with confidence), Study Sessions, Revisions and Planner. " +
                            "Opens in Excel, LibreOffice and Google Sheets.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { excelLauncher.launch(XlsxStudy.fileName(LocalDate.now())) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_download),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Export Excel (.xlsx)", maxLines = 1, softWrap = false)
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
                    Text("About", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    val versionName = remember {
                        try {
                            context.packageManager
                                .getPackageInfo(context.packageName, 0).versionName ?: "1.4"
                        } catch (e: Exception) {
                            "1.4"
                        }
                    }
                    LabelValueRow("App", "Study Tracker")
                    LabelValueRow("Version", versionName)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Assistant: an offline smart assistant that works only on your own study data " +
                            "in this app — no internet, no AI service, nothing leaves your phone.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    LabelValueRow("Developer", "Arpit Kumar Chaudhary")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val intent = Intent(
                                    Intent.ACTION_SENDTO,
                                    Uri.parse("mailto:arpitkumar98459@gmail.com")
                                )
                                try {
                                    context.startActivity(intent)
                                } catch (e: ActivityNotFoundException) {
                                    Toast.makeText(
                                        context,
                                        "No mail app found on this phone",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Contact",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(150.dp)
                        )
                        Text(
                            "arpitkumar98459@gmail.com",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Fully offline. Your data stays on this phone. " +
                            "Back up regularly before changing phones.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    if (pendingRestore != null) {
        val data = pendingRestore!!
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = { Text("Restore this backup?") },
            text = {
                Text(
                    "This backup contains ${StudyLogic.countLabel(data.subjects.size, "subject")}, " +
                        "${StudyLogic.countLabel(data.topics.size, "topic")}, " +
                        "${StudyLogic.countLabel(data.sessions.size, "session")}, " +
                        "${StudyLogic.countLabel(data.revisions.size, "revision")} and " +
                        "${StudyLogic.countLabel(data.plannerItems.size, "plan item")}.\n\n" +
                        "Restoring replaces ALL current data in the app. This cannot be undone."
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.restoreBackup(data) {
                        statusMessage = "Backup restored."
                    }
                    pendingRestore = null
                }) { Text("Restore", maxLines = 1, softWrap = false) }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestore = null }) { Text("Cancel") }
            }
        )
    }
}
