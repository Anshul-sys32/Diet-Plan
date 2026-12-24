package com.anshul.dietplan.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import com.anshul.dietplan.data.repository.PanchangLocationMode

private data class SavedPlace(
    val name: String,
    val latitude: Double,
    val longitude: Double
)

private val commonPlaces = listOf(
    SavedPlace("Meerut, Uttar Pradesh", 28.9845, 77.7064),
    SavedPlace("New Delhi", 28.6139, 77.2090),
    SavedPlace("Dehradun", 30.3165, 78.0322),
    SavedPlace("Jaipur", 26.9124, 75.7873),
    SavedPlace("Lucknow", 26.8467, 80.9462),
    SavedPlace("Varanasi", 25.3176, 82.9739),
    SavedPlace("Chandigarh", 30.7333, 76.7794),
    SavedPlace("Mumbai", 19.0760, 72.8777),
    SavedPlace("Pune", 18.5204, 73.8567),
    SavedPlace("Ahmedabad", 23.0225, 72.5714),
    SavedPlace("Kolkata", 22.5726, 88.3639),
    SavedPlace("Bengaluru", 12.9716, 77.5946),
    SavedPlace("Hyderabad", 17.3850, 78.4867),
    SavedPlace("Chennai", 13.0827, 80.2707),
    SavedPlace("Kochi", 9.9312, 76.2673)
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WellnessScreen(
    state: DietUiState,
    onAddWater: (Int) -> Unit,
    onSetWaterGoal: (Int) -> Unit,
    onSaveName: (String) -> Unit,
    onUpdateFoodPreferences: (Set<String>) -> Unit,
    onSetManualLocation: (String, Double, Double) -> Unit,
    onSetDeviceLocation: (Double, Double) -> Unit
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val profile = state.profile
    var goalText by remember(profile.dailyWaterGoalMl) {
        mutableStateOf(profile.dailyWaterGoalMl.toString())
    }
    var displayName by remember(profile.displayName) { mutableStateOf(profile.displayName) }
    var locationStatus by remember { mutableStateOf("") }

    val locationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            locationStatus = "Location permission was not granted. Manual location remains active."
        } else {
            requestApproximateLocation(
                context,
                onFound = { latitude, longitude ->
                    onSetDeviceLocation(latitude, longitude)
                    locationStatus = "Using this device's approximate location."
                },
                onFailure = {
                    locationStatus = "Location unavailable. Enable location or choose a city manually."
                }
            )
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Daily water intake", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${state.waterIntakeMl} ml")
                        Text("Goal: ${profile.dailyWaterGoalMl} ml")
                    }
                    LinearProgressIndicator(
                        progress = {
                            (state.waterIntakeMl.toFloat() /
                                profile.dailyWaterGoalMl.coerceAtLeast(1)).coerceIn(0f, 1f)
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(150, 250, 350, 500).forEach { amount ->
                            Button(onClick = { onAddWater(amount) }) { Text("+${amount} ml") }
                        }
                    }
                    TextButton(
                        onClick = { onAddWater(-250) },
                        enabled = state.waterIntakeMl > 0
                    ) { Text("Undo 250 ml") }
                    OutlinedTextField(
                        value = goalText,
                        onValueChange = { goalText = it.filter(Char::isDigit).take(5) },
                        label = { Text("Daily goal (ml)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onSetWaterGoal((goalText.toIntOrNull() ?: profile.dailyWaterGoalMl)
                                .coerceIn(500, 8000))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Save water goal") }
                    Text(
                        "Water intake is tracked on this device and resets its daily total at midnight.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Text("Food preferences", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                "Choose the seeds and dry fruits you want included in your meal plan. Your selections are saved on this device.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Seeds", fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Chia Seeds", "Flax Seeds", "Pumpkin Seeds", "Sunflower Seeds", "Sesame Seeds")
                            .forEach { food ->
                                FilterChip(
                                    selected = food in profile.selectedFoodAdditions,
                                    onClick = {
                                        val next = if (food in profile.selectedFoodAdditions) {
                                            profile.selectedFoodAdditions - food
                                        } else profile.selectedFoodAdditions + food
                                        onUpdateFoodPreferences(next)
                                    },
                                    label = { Text(food) }
                                )
                            }
                    }
                    Text("Dry fruits & nuts", fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "Almonds", "Walnuts", "Cashews", "Pistachios",
                            "Raisins", "Dates", "Dried Figs", "Dried Apricots"
                        ).forEach { food ->
                            FilterChip(
                                selected = food in profile.selectedFoodAdditions,
                                onClick = {
                                    val next = if (food in profile.selectedFoodAdditions) {
                                        profile.selectedFoodAdditions - food
                                    } else profile.selectedFoodAdditions + food
                                    onUpdateFoodPreferences(next)
                                },
                                label = { Text(food) }
                            )
                        }
                    }
                    TextButton(onClick = { onUpdateFoodPreferences(emptySet()) }) {
                        Text("Clear selections")
                    }
                }
            }
        }

        item {
            Text("Your profile", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it.take(60) },
                        label = { Text("Name (optional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { onSaveName(displayName.trim()) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Save profile name") }
                }
            }
        }

        item {
            Text("Panchang location", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Current: ${profile.locationName} · " +
                            if (profile.locationMode == PanchangLocationMode.DEVICE) "Device location" else "Manual location",
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "Panchang is calculated for local sunrise. You can change the source whenever you like.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(
                                context, Manifest.permission.ACCESS_COARSE_LOCATION
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                requestApproximateLocation(
                                    context,
                                    onFound = { latitude, longitude ->
                                        onSetDeviceLocation(latitude, longitude)
                                        locationStatus = "Using this device's approximate location."
                                    },
                                    onFailure = {
                                        locationStatus = "Location unavailable. Enable location or choose a city manually."
                                    }
                                )
                            } else {
                                locationPermission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Use device location") }
                    if (locationStatus.isNotBlank()) {
                        Text(locationStatus, style = MaterialTheme.typography.bodySmall)
                    }
                    Text("Or select a city manually", fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        commonPlaces.forEach { place ->
                            FilterChip(
                                selected = profile.locationMode == PanchangLocationMode.MANUAL &&
                                    profile.locationName == place.name,
                                onClick = {
                                    onSetManualLocation(place.name, place.latitude, place.longitude)
                                    locationStatus = "Manual location set to ${place.name}."
                                },
                                label = { Text(place.name) }
                            )
                        }
                    }
                }
            }
        }

        item {
            Text(
                "Panchang data is supplied by FreeHoroscopeAPI. Online results are cached locally; the app falls back to its built-in calculation when offline.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(onClick = { uriHandler.openUri("https://freehoroscopeapi.com") }) {
                Text("Powered by FreeHoroscopeAPI")
            }
        }
    }
}


@SuppressLint("MissingPermission")
private fun requestApproximateLocation(
    context: Context,
    onFound: (Double, Double) -> Unit,
    onFailure: () -> Unit
) {
    val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    val provider = listOf(
        LocationManager.NETWORK_PROVIDER,
        LocationManager.GPS_PROVIDER
    ).firstOrNull { runCatching { manager.isProviderEnabled(it) }.getOrDefault(false) }

    if (provider == null) {
        onFailure()
        return
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        manager.getCurrentLocation(provider, null, context.mainExecutor) { location ->
            if (location == null) onFailure()
            else onFound(location.latitude, location.longitude)
        }
    } else {
        val lastKnown = listOf(
            LocationManager.NETWORK_PROVIDER,
            LocationManager.GPS_PROVIDER
        ).mapNotNull { name ->
            runCatching { manager.getLastKnownLocation(name) }.getOrNull()
        }.maxByOrNull(Location::getTime)

        if (lastKnown != null && System.currentTimeMillis() - lastKnown.time < 6L * 60L * 60L * 1000L) {
            onFound(lastKnown.latitude, lastKnown.longitude)
            return
        }

        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                manager.removeUpdates(this)
                onFound(location.latitude, location.longitude)
            }

            override fun onProviderEnabled(provider: String) = Unit
            override fun onProviderDisabled(provider: String) = Unit
            @Deprecated("Deprecated by Android")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
        }
        runCatching { manager.requestSingleUpdate(provider, listener, Looper.getMainLooper()) }
            .onFailure { onFailure() }
    }
}
