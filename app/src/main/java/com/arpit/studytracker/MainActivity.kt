package com.arpit.studytracker

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.arpit.studytracker.notify.PomodoroNotifications
import com.arpit.studytracker.notify.RevisionNotifications
import com.arpit.studytracker.ui.StudyTrackerApp
import com.arpit.studytracker.ui.StudyTrackerTheme
import com.arpit.studytracker.ui.StudyViewModel

class MainActivity : ComponentActivity() {

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* handled in Settings */ }

    /** Tab requested by a notification tap; updates on new intents. */
    private var startTab by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestNotificationPermissionIfNeeded()
        startTab = tabForIntent(intent)
        setContent {
            val viewModel: StudyViewModel = viewModel()
            val themeMode by viewModel.themeMode.collectAsState()
            StudyTrackerTheme(themeMode = themeMode) {
                StudyTrackerApp(startTab = startTab, viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        startTab = tabForIntent(intent)
    }

    private fun tabForIntent(intent: Intent?): Int = when (
        intent?.getStringExtra(RevisionNotifications.EXTRA_OPEN_TAB)
    ) {
        RevisionNotifications.TAB_REVISIONS -> 3
        PomodoroNotifications.TAB_TIMER -> 2
        else -> 0
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < 33) return
        val granted = ContextCompat.checkSelfPermission(
            this, Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
