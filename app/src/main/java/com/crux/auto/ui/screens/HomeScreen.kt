package com.crux.auto.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.car.app.connection.CarConnection
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.LocalParking
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.crux.auto.AppContainer
import com.crux.auto.BuildConfig
import com.crux.auto.ui.PhoneTab
import com.crux.core.AdasBridge
import com.crux.core.MapDownloadBridge
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    container: AppContainer,
    permissionRevision: Int,
    missingPermissions: () -> List<String>,
    onRequestPermissions: () -> Unit,
    onNavigateTab: (PhoneTab) -> Unit
) {
    val context = LocalContext.current
    val nav by container.locationNavRepository.state.collectAsStateWithLifecycle()
    val tel by container.telemetryRepository.state.collectAsStateWithLifecycle()
    val adas by container.adasRepository.state.collectAsStateWithLifecycle()
    val faith by container.faithRepository.state.collectAsStateWithLifecycle()
    val parked by container.tripAndParkingRepository.parkedCar.collectAsStateWithLifecycle()
    val activeTrip by container.tripAndParkingRepository.activeTrip.collectAsStateWithLifecycle()

    var carConnType by remember { mutableIntStateOf(CarConnection.CONNECTION_TYPE_NOT_CONNECTED) }
    DisposableEffect(context) {
        val liveData = CarConnection(context).type
        val observer = Observer<Int> { t -> carConnType = t ?: CarConnection.CONNECTION_TYPE_NOT_CONNECTED }
        liveData.observeForever(observer)
        onDispose { liveData.removeObserver(observer) }
    }

    val missing = remember(permissionRevision) { missingPermissions() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (missing.isNotEmpty()) {
            item {
                ElevatedCard(
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Security, null, tint = MaterialTheme.colorScheme.onErrorContainer)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Permissions Needed (${missing.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Grant Location, Bluetooth, Camera & Notifications for full offline navigation, OBD-II, and ADAS alerts.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Spacer(Modifier.height(10.dp))
                        Button(onClick = onRequestPermissions) {
                            Text("Grant Permissions")
                        }
                    }
                }
            }
        }

        // Hero Android Auto Status Card
        item {
            val connectedLabel = when (carConnType) {
                CarConnection.CONNECTION_TYPE_PROJECTION -> "Connected to Android Auto"
                CarConnection.CONNECTION_TYPE_NATIVE -> "Running on Android Automotive"
                else -> "Standby — Ready for Android Auto"
            }
            ElevatedCard(
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.DirectionsCar, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(connectedLabel, style = MaterialTheme.typography.titleMedium)
                            Text(
                                if (BuildConfig.IS_POWER_BUILD)
                                    "Power User Build · AA Canvas OBD Gauges & 3D ADAS unlocked"
                                else
                                    "Play Store Build · Template-compliant AA companion",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("OBD-II Demo Mode", style = MaterialTheme.typography.bodyMedium)
                            Text(tel.obdStatusText, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = tel.isLive && tel.obdAddress == "demo",
                            onCheckedChange = { on ->
                                if (on) container.telemetryRepository.startDemo()
                                else container.telemetryRepository.stopObd()
                            }
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("ADAS Simulation", style = MaterialTheme.typography.bodyMedium)
                            Text(adas.statusText, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = adas.running,
                            onCheckedChange = { on ->
                                if (on) container.adasRepository.start(AdasBridge.SOURCE_DEMO)
                                else container.adasRepository.stop()
                            }
                        )
                    }
                }
            }
        }

        // Active Trip / Quick Telemetry Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ElevatedCard(
                    onClick = { onNavigateTab(PhoneTab.VEHICLE) },
                    modifier = Modifier.weight(1f)
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Icon(Icons.Rounded.Speed, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            if (tel.rpm.isNaN()) "OBD-II" else "${tel.rpm.roundToInt()} RPM",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            tel.preDriveHealthNote,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                ElevatedCard(
                    onClick = { onNavigateTab(PhoneTab.MAPS) },
                    modifier = Modifier.weight(1f)
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Icon(Icons.Rounded.Map, null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.height(6.dp))
                        val mapName = MapDownloadBridge.getActiveMapName().ifBlank { "Online + Grid" }
                        Text(
                            if (activeTrip.active) "${String.format(Locale.US, "%.1f", activeTrip.distanceKm)} km" else "Maps",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            mapName,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Parked Car Card
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.LocalParking, null, tint = MaterialTheme.colorScheme.tertiary)
                        Spacer(Modifier.width(8.dp))
                        Text("Parked Car Assistant", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(6.dp))
                    val p = parked
                    if (p == null) {
                        Text(
                            "Auto-saves GPS pin when Android Auto disconnects, or tap below to save now.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        FilledTonalButton(onClick = {
                            container.tripAndParkingRepository.saveParkedCar(nav.lat, nav.lon, nav.currentStreet)
                        }) {
                            Text("Save Current Spot")
                        }
                    } else {
                        val tf = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(p.savedAtMs))
                        Text(
                            "${p.streetName.ifBlank { "Saved Location" }} · $tf",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        if (p.meterExpiresAtMs > System.currentTimeMillis()) {
                            val remMin = ((p.meterExpiresAtMs - System.currentTimeMillis()) / 60_000L).coerceAtLeast(1L)
                            Text(
                                "Parking meter expires in $remMin min",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(onClick = {
                                val uri = Uri.parse("geo:${p.lat},${p.lon}?q=${p.lat},${p.lon}(Parked+Car)")
                                context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                            }) {
                                Text("Walk to Car")
                            }
                            OutlinedButton(onClick = { container.tripAndParkingRepository.setParkingMeterMinutes(60) }) {
                                Text("+60m Meter")
                            }
                            OutlinedButton(onClick = { container.tripAndParkingRepository.clearParkedCar() }) {
                                Text("Clear")
                            }
                        }
                    }
                }
            }
        }

        // Weather + Faith Preview
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ElevatedCard(
                    onClick = { container.locationNavRepository.refreshWeatherNow() },
                    modifier = Modifier.weight(1f)
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Icon(Icons.Rounded.WbSunny, null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.height(6.dp))
                        val w = nav.currentWeather
                        Text(
                            if (w != null) "${w.temp.roundToInt()}°${w.unit}" else "Weather",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            w?.let { "${it.city.ifBlank { "Local" }} · ${it.description}" } ?: "Tap to fetch Open-Meteo",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                ElevatedCard(
                    onClick = { onNavigateTab(PhoneTab.FAITH) },
                    modifier = Modifier.weight(1f)
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Icon(Icons.Rounded.Mosque, null, tint = MaterialTheme.colorScheme.tertiary)
                        Spacer(Modifier.height(6.dp))
                        val snap = faith.snapshot
                        Text(
                            if (faith.mode == "off") "Faith Off" else snap?.nextTitle?.ifBlank { faith.modeName } ?: faith.modeName,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            if (faith.mode == "off") "Tap to configure" else snap?.countdown ?: "",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // ADAS quick card
        item {
            ElevatedCard(
                onClick = { onNavigateTab(PhoneTab.ADAS) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Visibility, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("ADAS Vision & Setup", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Configure FCW/LDW alerts, 16 languages, and Android Auto Developer settings.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
