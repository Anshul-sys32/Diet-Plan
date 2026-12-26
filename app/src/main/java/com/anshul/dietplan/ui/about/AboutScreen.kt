package com.anshul.dietplan.ui.about

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import com.anshul.dietplan.R
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.anshul.dietplan.BuildConfig
import com.anshul.dietplan.data.updates.PROJECT
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(onBack: () -> Unit, model: UpdatesViewModel = viewModel()) {
    val state by model.updates.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val open: (String) -> Unit = { url ->
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "No browser is available to open this link.", Toast.LENGTH_LONG).show()
        }
    }
    BackHandler(onBack = onBack)
    Scaffold(topBar = {
        TopAppBar(
            title = { Text("About & updates") },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            }
        )
    }) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column(
                    Modifier.fillMaxWidth().background(
                        Brush.linearGradient(listOf(Color(0xFF123F36), Color(0xFF225E47))),
                        RoundedCornerShape(24.dp)
                    ).padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Image(painterResource(R.drawable.ic_diet_plan), null, Modifier.size(56.dp))
                    Text("Panchang Diet Planner", color = Color.White,
                        style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("Version ${BuildConfig.VERSION_NAME}  ·  Build ${BuildConfig.VERSION_CODE}  ·  ${BuildConfig.BUILD_TYPE}",
                        color = Color(0xFFD2EBDD), style = MaterialTheme.typography.bodyMedium)
                    Text("By Anshul Chauhan (Fameless)", color = Color.White)
                }
            }
            item { UpdatesCard(state, model::check, open) }
            item {
                Text("How the planner works", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text("Your diet profile and Panchang rules shape each day’s meals. Swap portions to keep protein consistent and check off meals to track what you ate.")
                Spacer(Modifier.height(10.dp))
                Text("Nutrition values are estimates, not medical advice. Tithi comes from the online Panchang when available, otherwise it is approximated at 6 AM local time. Regional observances can differ, and festival dates are listed for 2026 and 2027 only.",
                    style = MaterialTheme.typography.bodySmall)
            }
            item {
                HorizontalDivider()
                Spacer(Modifier.height(16.dp))
                Text("Privacy", style = MaterialTheme.typography.titleMedium)
                Text("Your profile and meal logs are stored on this device. Android backup settings may apply. Update checks contact GitHub only when you tap the button. They don’t send your diet or profile.")
            }
            item {
                Text("Project & support", style = MaterialTheme.typography.titleMedium)
                LinkRow("Release history", "$PROJECT/releases", open)
                LinkRow("Report an issue", "$PROJECT/issues/new", open)
                LinkRow("GitHub repository", PROJECT, open)
                LinkRow("Proprietary licence", "$PROJECT/blob/main/LICENSE", open)
                Text("© 2026 Anshul Chauhan. All rights reserved.", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun UpdatesCard(state: UpdateState, check: () -> Unit, open: (String) -> Unit) {
    val release = state.release
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.SystemUpdate, null)
                Spacer(Modifier.width(8.dp))
                Text("App updates", style = MaterialTheme.typography.titleMedium)
            }
            when {
                state.checking -> {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text("Checking GitHub for updates…")
                }
                state.error != null -> Text(state.error, color = MaterialTheme.colorScheme.error)
                release == null -> Text("Check for the latest stable release on GitHub.")
                else -> {
                    Text(if (release.newer) "Version ${release.version} is available" else "You’re up to date",
                        fontWeight = FontWeight.SemiBold)
                    Text("Checked ${state.checked?.format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT))}",
                        style = MaterialTheme.typography.bodySmall)
                    if (release.notes.isNotBlank()) {
                        Text("What’s new in ${release.version}", fontWeight = FontWeight.SemiBold)
                        Text(release.notes, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (release.newer) {
                        if (release.apk != null) {
                            val size = String.format(Locale.getDefault(), "%.1f", release.size / 1048576.0)
                            Button(onClick = { open(release.apk) }, modifier = Modifier.fillMaxWidth()) {
                                Text("Download APK · $size MB")
                            }
                            Text("Open the downloaded APK to confirm installation in Android.",
                                style = MaterialTheme.typography.bodySmall)
                            release.sha256?.let { digest ->
                                SelectionContainer { Text("SHA-256\n$digest", style = MaterialTheme.typography.bodySmall) }
                            }
                        } else {
                            Text("The signed APK isn’t available yet. Check again later.")
                        }
                    }
                }
            }
            OutlinedButton(onClick = check, enabled = !state.checking, modifier = Modifier.fillMaxWidth()) {
                Text(if (state.error != null) "Try again" else "Check for updates")
            }
        }
    }
}

@Composable
private fun LinkRow(label: String, url: String, open: (String) -> Unit) {
    TextButton(onClick = { open(url) }, modifier = Modifier.fillMaxWidth()) {
        Text(label, modifier = Modifier.weight(1f))
        Icon(Icons.Default.OpenInNew, null, Modifier.size(18.dp))
    }
}
