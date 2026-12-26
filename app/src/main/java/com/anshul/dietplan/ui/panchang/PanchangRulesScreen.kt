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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.anshul.dietplan.ui.RuleSwitch
import com.anshul.dietplan.domain.usecase.BaseDietType
import com.anshul.dietplan.ui.DietUiState
import com.anshul.dietplan.ui.Hint
import com.anshul.dietplan.ui.MainViewModel
import com.anshul.dietplan.ui.ScreenList
import com.anshul.dietplan.ui.SectionCard
import androidx.compose.foundation.layout.*
import androidx.compose.material3.FilterChip
import androidx.compose.ui.unit.dp
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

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
        Text("On restricted and fasting days only. Uses local time and may arrive later if Android delays background work.",
            style = MaterialTheme.typography.bodySmall)
        if (blocked) {
            TextButton(onClick = {
                context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
            }) { Text("Allow notifications in Settings") }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RulesScreen(state: DietUiState, viewModel: MainViewModel) {
    val profile = state.profile
    val diet = profile.baseDietType
    val flexible = diet == BaseDietType.PANCHANG_FLEX || diet == BaseDietType.EGGETARIAN
    ScreenList {
        item {
            SectionCard(title = "Diet type") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BaseDietType.entries.forEach { type ->
                        FilterChip(
                            selected = diet == type,
                            onClick = { viewModel.updateRules { it.copy(baseDietType = type) } },
                            label = {
                                Text(
                                    when (type) {
                                        BaseDietType.PURE_VEG -> "Pure veg"
                                        BaseDietType.EGGETARIAN -> "Eggetarian"
                                        BaseDietType.NON_VEG -> "Always non-veg"
                                        BaseDietType.PANCHANG_FLEX -> "Non-veg with Panchang rules"\n                                        BaseDietType.CUSTOM -> "Custom plan"
                                    }
                                )
                            }
                        )
                    }
                }
                if (diet == BaseDietType.NON_VEG) Hint("Panchang restrictions are off for this diet type.")\n                if (diet == BaseDietType.CUSTOM) Hint("Your custom meals replace the generated menu. Panchang rules will not modify your food choices.")
            }
        }
        if (flexible) {
            item {
                SectionCard(title = "Weekly pure-veg days") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DayOfWeek.entries.forEach { day ->
                            FilterChip(
                                selected = day in profile.restrictedWeekdays,
                                onClick = {
                                    viewModel.updateRules {
                                        val days = it.restrictedWeekdays
                                        it.copy(restrictedWeekdays = if (day in days) days - day else days + day)
                                    }
                                },
                                label = { Text(day.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)) }
                            )
                        }
                    }
                }
            }
        }
        if (diet != BaseDietType.NON_VEG && diet != BaseDietType.CUSTOM) {
            item {
                SectionCard(title = "Observances") {
                    if (flexible) {
                        RuleSwitch("Pure veg on Ekadashi", profile.vegOnEkadashi) { on ->
                            viewModel.updateRules { it.copy(vegOnEkadashi = on) }
                        }
                    }
                    RuleSwitch("Falahari vrat menu on Ekadashi", profile.falahariOnEkadashi) { on ->
                        viewModel.updateRules { it.copy(falahariOnEkadashi = on) }
                    }
                    if (flexible) {
                        RuleSwitch("Pure veg on Pradosh", profile.vegOnPradosh) { on ->
                            viewModel.updateRules { it.copy(vegOnPradosh = on) }
                        }
                        RuleSwitch("Pure veg on Purnima", profile.vegOnPurnima) { on ->
                            viewModel.updateRules { it.copy(vegOnPurnima = on) }
                        }
                        RuleSwitch("Pure veg on Amavasya", profile.vegOnAmavasya) { on ->
                            viewModel.updateRules { it.copy(vegOnAmavasya = on) }
                        }
                        RuleSwitch("Pure veg on Hindu festivals", profile.vegOnFestivals) { on ->
                            viewModel.updateRules { it.copy(vegOnFestivals = on) }
                        }
                    }
                }
            }
            item {
                SectionCard(title = "Reminders") {
                    MorningAlertSwitch(profile.alertsEnabled, viewModel::setAlerts)
                }
            }
        }
        item {
            LocationSection(profile, viewModel::setManualLocation, viewModel::setDeviceLocation)
        }
    }
}
