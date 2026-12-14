package com.greenaltambe.folium.ui.library.components

import android.Manifest
import android.os.Build
import android.text.format.DateFormat
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.work.ExistingWorkPolicy
import com.greenaltambe.folium.FoliumApplication
import com.greenaltambe.folium.data.ReviewReminder
import com.greenaltambe.folium.ui.icons.Ph
import com.greenaltambe.folium.ui.reader.components.SlidingTabs
import com.greenaltambe.folium.ui.reader.components.Stepper
import kotlinx.coroutines.launch
import java.util.Calendar

/** The daily nudge to review words: off until asked for, and at an hour of one's choosing. */
@Composable
internal fun ReminderSetting() {
    val context = LocalContext.current
    val preferences = (context.applicationContext as FoliumApplication)
        .container.readerPreferencesRepository
    val on by remember(preferences) { preferences.remindFlow }.collectAsState(false)
    val hour by remember(preferences) { preferences.remindHourFlow }.collectAsState(19)
    val scope = rememberCoroutineScope()

    fun enable() {
        // the system's own switch for the app's notifications may be off
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            Toast.makeText(
                context, "Notifications for Folium are off in the phone's settings",
                Toast.LENGTH_LONG,
            ).show()
            return
        }
        scope.launch {
            preferences.setRemind(true)
            ReviewReminder.schedule(context, hour, ExistingWorkPolicy.REPLACE)
        }
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        enable()
    }
    fun move(by: Int) {
        val next = (hour + by + 24) % 24
        scope.launch {
            preferences.setRemindHour(next)
            ReviewReminder.schedule(context, next, ExistingWorkPolicy.REPLACE)
        }
    }

    Text(
        text = "Daily review reminder",
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 8.dp),
    )
    Column(Modifier.padding(horizontal = 16.dp)) {
        SlidingTabs(
            titles = listOf("On", "Off"),
            selected = if (on) 0 else 1,
            onSelected = {
                if (it == 1) scope.launch {
                    preferences.setRemind(false)
                    ReviewReminder.cancel(context)
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    // answered at once if it was already given
                    ask.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else enable()
            },
        )
        if (on) {
            val time = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, 0)
            }.time
            Stepper(
                Ph.Clock, "Around", DateFormat.getTimeFormat(context).format(time),
                hour.toDouble(),
                onDecrease = { move(-1) },
                onIncrease = { move(1) },
            )
        }
    }
}
