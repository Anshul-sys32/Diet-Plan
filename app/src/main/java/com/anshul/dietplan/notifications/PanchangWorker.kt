package com.anshul.dietplan.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.anshul.dietplan.DietApplication
import com.anshul.dietplan.MainActivity
import com.anshul.dietplan.R
import com.anshul.dietplan.data.panchang.AstronomicalTithiCalculator
import com.anshul.dietplan.data.panchang.toPanchangDayInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.Duration
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

object PanchangAlerts {
    private const val WORK = "panchang-morning"
    private const val CHANNEL = "diet-restrictions"

    fun schedule(context: Context, policy: ExistingWorkPolicy): androidx.work.Operation {
        val now = ZonedDateTime.now()
        val delay = Duration.between(now, AlertPolicy.nextCheck(now)).toMillis()
        val request = OneTimeWorkRequestBuilder<PanchangWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS).build()
        return WorkManager.getInstance(context).enqueueUniqueWork(WORK, policy, request)
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK)
        (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(601)
    }

    fun show(context: Context, message: String): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!manager.areNotificationsEnabled()) return false
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Panchang reminders", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_panchang)
            .setContentTitle("Today’s diet plan")
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .build()
        return try {
            manager.notify(601, notification)
            true
        } catch (_: SecurityException) {
            false // Permission was revoked between the check and delivery.
        }
    }
}

class PanchangWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val repo = (applicationContext as DietApplication).preferencesRepository
        try {
            val profile = repo.userStateFlow.first()
            if (!profile.alertsEnabled) return@withContext Result.success()
            val now = ZonedDateTime.now()
            val date = now.toLocalDate()
            if (now.hour >= 6 && !repo.alreadyNotified(date.toString())) {
                // Prefer the same Panchang record the app is showing.
                val dao = (applicationContext as DietApplication).database.dietDao()
                val day = dao.getPanchang(date.toString(), profile.panchangLocationKey)?.toPanchangDayInfo()
                    ?: AstronomicalTithiCalculator.getPanchangForDate(date)
                val message = AlertPolicy.message(day, profile.toPanchangRules())
                if (message != null && PanchangAlerts.show(applicationContext, message)) {
                    repo.markNotified(date.toString())
                }
            }
            // Compute the next local morning afresh after delays and daylight saving changes.
            PanchangAlerts.schedule(applicationContext, ExistingWorkPolicy.APPEND_OR_REPLACE).result.get()
            Result.success()
        } catch (_: IOException) {
            Result.retry()
        } catch (_: java.util.concurrent.ExecutionException) {
            Result.retry()
        }
    }
}

class ClockChangeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_TIME_CHANGED && intent.action != Intent.ACTION_TIMEZONE_CHANGED) return
        val app = context.applicationContext as DietApplication
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (app.preferencesRepository.userStateFlow.first().alertsEnabled) {
                    PanchangAlerts.schedule(app, ExistingWorkPolicy.REPLACE).result.get()
                }
            } catch (_: IOException) {
                // Existing work still evaluates the current local day when it runs.
            } catch (_: java.util.concurrent.ExecutionException) {
                // The next app launch also ensures the schedule exists.
            } finally {
                pending.finish()
            }
        }
    }
}
