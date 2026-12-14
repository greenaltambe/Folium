package com.greenaltambe.folium.data

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.greenaltambe.folium.FoliumApplication
import com.greenaltambe.folium.MainActivity
import com.greenaltambe.folium.R
import com.greenaltambe.folium.data.dictionary.due
import kotlinx.coroutines.flow.first
import java.util.Calendar
import java.util.concurrent.TimeUnit

private const val NAME = "review-reminder"
private const val CHANNEL = "review"

/** The first [hour] o'clock after [now], where the phone is. */
internal fun nextAt(hour: Int, now: Long): Long = Calendar.getInstance().run {
    timeInMillis = now
    set(Calendar.HOUR_OF_DAY, hour)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
    if (timeInMillis <= now) add(Calendar.DAY_OF_YEAR, 1)
    timeInMillis
}

/**
 * Once a day, says how many words are waiting, if any are. Each run arranges the next, so that
 * the hour does not drift. The phone may hold it back a while to save its battery.
 */
object ReviewReminder {
    fun schedule(context: Context, hour: Int, policy: ExistingWorkPolicy) {
        val now = System.currentTimeMillis()
        WorkManager.getInstance(context).enqueueUniqueWork(
            NAME, policy,
            OneTimeWorkRequestBuilder<ReviewReminderWorker>()
                .setInitialDelay(nextAt(hour, now) - now, TimeUnit.MILLISECONDS)
                .build(),
        )
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(NAME)
    }

    internal fun tell(context: Context, waiting: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) return
        val manager = NotificationManagerCompat.from(context)
        manager.createNotificationChannel(
            NotificationChannelCompat.Builder(CHANNEL, NotificationManagerCompat.IMPORTANCE_DEFAULT)
                .setName("Word review")
                .build()
        )
        // tapping it opens the words
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java)
                .putExtra(MainActivity.OPEN_WORDS, true)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        manager.notify(
            1,
            NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(
                    if (waiting == 1) "1 word is waiting" else "$waiting words are waiting"
                )
                .setContentText("A short review keeps them.")
                .setContentIntent(open)
                .setAutoCancel(true)
                .build(),
        )
    }
}

class ReviewReminderWorker(context: Context, parameters: WorkerParameters) :
    CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as FoliumApplication).container
        val preferences = container.readerPreferencesRepository
        if (!preferences.remindFlow.first()) return Result.success()
        val waiting = due(container.wordDao.getAll(), System.currentTimeMillis()).size
        if (waiting > 0) ReviewReminder.tell(applicationContext, waiting)
        // after this one, which is still running
        ReviewReminder.schedule(
            applicationContext, preferences.remindHourFlow.first(),
            ExistingWorkPolicy.APPEND_OR_REPLACE,
        )
        return Result.success()
    }
}
