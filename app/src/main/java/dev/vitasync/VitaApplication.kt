package dev.vitasync

import android.Manifest
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.hilt.android.HiltAndroidApp
import dev.vitasync.data.Repository
import dev.vitasync.domain.DaySummary
import dev.vitasync.widgets.refreshWidgets
import java.time.LocalDate
import java.time.LocalTime
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

@HiltAndroidApp
class VitaApplication : Application() {
    @Inject lateinit var repository: Repository

    override fun onCreate() {
        super.onCreate()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "widget-rollover", ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<WidgetWorker>(15, TimeUnit.MINUTES).build(),
        )
    }
}

fun Context.repository() = (applicationContext as VitaApplication).repository

class WidgetWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result = try {
        refreshWidgets(applicationContext)
        Result.success()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        Result.retry()
    }
}

fun scheduleReminders(context: Context, hours: Int) {
    val manager = WorkManager.getInstance(context)
    if (hours == 0) {
        manager.cancelUniqueWork("hydration-reminder")
        context.getSystemService(NotificationManager::class.java).cancel(17)
    } else manager.enqueueUniquePeriodicWork(
        "hydration-reminder", ExistingPeriodicWorkPolicy.UPDATE,
        PeriodicWorkRequestBuilder<HydrationWorker>(hours.toLong(), TimeUnit.HOURS)
            .setInitialDelay(hours.toLong(), TimeUnit.HOURS).build(),
    )
}

class HydrationWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val context = applicationContext
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return Result.success()
        if (LocalTime.now().hour !in 8..21) return Result.success()
        return try {
            val repository = context.repository()
            val settings = repository.settings.first()
            val day = DaySummary(repository.snapshot().filter { it.date == LocalDate.now() })
            if (settings.reminderHours > 0 && day.water < settings.water) {
                val manager = context.getSystemService(NotificationManager::class.java)
                manager.createNotificationChannel(NotificationChannel("hydration", "Hydration reminders", NotificationManager.IMPORTANCE_DEFAULT))
                val tap = PendingIntent.getActivity(context, 17, Intent(context, MainActivity::class.java)
                    .putExtra("destination", "Hydration"), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                manager.notify(17, NotificationCompat.Builder(context, "hydration")
                    .setSmallIcon(R.drawable.ic_vita).setContentTitle("Time for a water break")
                    .setContentText("Take a moment to check in with your hydration.")
                    .setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setAutoCancel(true).setContentIntent(tap).build())
            }
            Result.success()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            Result.retry()
        }
    }
}
