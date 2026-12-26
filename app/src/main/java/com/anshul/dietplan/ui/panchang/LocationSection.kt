package com.anshul.dietplan.ui.panchang

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.anshul.dietplan.data.repository.PanchangLocationMode
import com.anshul.dietplan.data.repository.UserProfileState
import com.anshul.dietplan.ui.Hint
import com.anshul.dietplan.ui.SectionCard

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
fun LocationSection(
    profile: UserProfileState,
    onSetManualLocation: (String, Double, Double) -> Unit,
    onSetDeviceLocation: (Double, Double) -> Unit
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    var status by remember { mutableStateOf("") }
    fun locate() = requestApproximateLocation(
        context,
        onFound = { latitude, longitude ->
            onSetDeviceLocation(latitude, longitude)
            status = "Using this device's approximate location."
        },
        onFailure = { status = "Location unavailable. Enable location or choose a city." }
    )
    val permission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) locate()
        else status = "Location permission was not granted. Your chosen city stays active."
    }

    SectionCard(
        title = "Location",
        subtitle = "Current: ${profile.locationName}. Used for the online Panchang."
    ) {
        OutlinedButton(
            onClick = {
                val granted = ContextCompat.checkSelfPermission(
                    context, Manifest.permission.ACCESS_COARSE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) locate() else permission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Use device location") }
        if (status.isNotBlank()) Hint(status)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            commonPlaces.forEach { place ->
                FilterChip(
                    selected = profile.locationMode == PanchangLocationMode.MANUAL &&
                        profile.locationName == place.name,
                    onClick = {
                        onSetManualLocation(place.name, place.latitude, place.longitude)
                        status = ""
                    },
                    label = { Text(place.name) }
                )
            }
        }
        TextButton(onClick = { uriHandler.openUri("https://freehoroscopeapi.com") }) {
            Text("Panchang data: FreeHoroscopeAPI")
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
        // Android 11 rejects the GPS provider when only approximate location is granted.
        runCatching {
            manager.getCurrentLocation(provider, null, context.mainExecutor) { location ->
                if (location == null) onFailure()
                else onFound(location.latitude, location.longitude)
            }
        }.onFailure { onFailure() }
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
