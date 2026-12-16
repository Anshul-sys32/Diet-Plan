package com.anshul.dietplan.ui.panchang

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.anshul.dietplan.ui.RuleSwitch

@Composable
fun MorningAlertSwitch(enabled: Boolean, onChange: (Boolean) -> Unit) {
    val context = LocalContext.current
    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    var blocked by remember { mutableStateOf(false) }
    LifecycleResumeEffect(enabled) {
        blocked = !manager.areNotificationsEnabled() && (enabled || blocked)
        onPauseOrDispose { }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        blocked = !granted
        onChange(granted)
    }
    Column {
        RuleSwitch("6 AM Panchang reminders", enabled) { requested ->
            when {
                !requested -> onChange(false)
                Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED -> permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                !manager.areNotificationsEnabled() -> blocked = true
                else -> onChange(true)
            }
        }
        Text("On restricted days only. Uses local time and may arrive later if Android delays background work.",
            style = MaterialTheme.typography.bodySmall)
        if (blocked) {
            TextButton(onClick = {
                context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
            }) { Text("Allow notifications in Settings") }
        }
    }
}
