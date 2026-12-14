package com.crux.auto.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.crux.auto.AppContainer
import com.crux.core.ObdBridge
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun VehicleScreen(container: AppContainer) {
    val context = LocalContext.current
    val tel by container.telemetryRepository.state.collectAsStateWithLifecycle()
    val trips by container.tripAndParkingRepository.tripHistory.collectAsStateWithLifecycle()
    val activeTrip by container.tripAndParkingRepository.activeTrip.collectAsStateWithLifecycle()

    var wifiAddr by remember { mutableStateOf("tcp:192.168.0.10:35000") }
    var pairedBt by remember { mutableStateOf(container.telemetryRepository.listPairedBluetooth()) }
    var aiNote by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // OBD Connection Card
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("OBD-II Scanner (ELM327)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${tel.obdStatusText} · ${tel.preDriveHealthNote}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (tel.adapterInfo.isNotBlank()) {
                        Text(tel.adapterInfo, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { container.telemetryRepository.startDemo() }) {
                            Text("Demo Car")
                        }
                        if (tel.obdStatus != ObdBridge.STATUS_OFF) {
                            OutlinedButton(onClick = { container.telemetryRepository.stopObd() }) {
                                Text("Disconnect")
                            }
                        }
                        FilledTonalButton(onClick = {
                            pairedBt = container.telemetryRepository.listPairedBluetooth()
                        }) {
                            Icon(Icons.Rounded.Bluetooth, null)
                            Spacer(Modifier.width(4.dp))
                            Text("Scan BT")
                        }
                    }

                    if (pairedBt.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        pairedBt.take(4).forEach { dev ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(dev.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                FilledTonalButton(onClick = { container.telemetryRepository.startObd(dev.address) }) {
                                    Text("Connect")
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = wifiAddr,
                            onValueChange = { wifiAddr = it },
                            label = { Text("Wi-Fi / TCP ELM327") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(onClick = { container.telemetryRepository.startObd(wifiAddr.trim()) }) {
                            Text("TCP")
                        }
                    }
                }
            }
        }

        // Live Gauges Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricTile(
                        label = "Coolant",
                        value = if (tel.coolantC.isNaN()) "—" else "${tel.coolantC.roundToInt()} °C",
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "Battery",
                        value = if (tel.voltageV.isNaN()) "—" else String.format(Locale.US, "%.1f V", tel.voltageV),
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "RPM",
                        value = if (tel.rpm.isNaN()) "—" else tel.rpm.roundToInt().toString(),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricTile(
                        label = "Engine Load",
                        value = if (tel.loadPct.isNaN()) "—" else "${tel.loadPct.roundToInt()} %",
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "Throttle",
                        value = if (tel.throttlePct.isNaN()) "—" else "${tel.throttlePct.roundToInt()} %",
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "Fuel Rate",
                        value = if (tel.consumptionL100.isNaN()) "—" else String.format(Locale.US, "%.1f L/100", tel.consumptionL100),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // DTC Trouble Codes Card
        item {
            val allCodes = tel.storedDtcs + tel.pendingDtcs
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Build, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Diagnostic Trouble Codes (${allCodes.size})", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(6.dp))
                    if (allCodes.isEmpty()) {
                        Text(
                            if (tel.isLive) "No stored or pending DTCs detected." else "Connect an OBD-II scanner or start Demo Car.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        allCodes.forEach { code ->
                            val detail = remember(code) { container.telemetryRepository.lookupDtc(code) }
                            Column(Modifier.padding(vertical = 6.dp)) {
                                Text("${detail.code} · ${detail.system}", style = MaterialTheme.typography.titleMedium)
                                Text(detail.title, style = MaterialTheme.typography.bodyMedium)
                                if (detail.advice.isNotBlank()) {
                                    Text(detail.advice, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { container.telemetryRepository.clearDtcs() }) {
                                Text("Clear Codes")
                            }
                            FilledTonalButton(onClick = {
                                val first = allCodes.first()
                                container.telemetryRepository.explainDtcWithAi(first) { txt, err ->
                                    aiNote = txt ?: err
                                }
                            }) {
                                Text("AI Explain")
                            }
                        }
                        aiNote?.let {
                            Spacer(Modifier.height(8.dp))
                            Text(it, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }

        // Trip Logger & CSV Export
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Trip Logger & Eco Score", style = MaterialTheme.typography.titleMedium)
                            Text(
                                if (activeTrip.active)
                                    "Active: ${String.format(Locale.US, "%.2f", activeTrip.distanceKm)} km · Eco ${activeTrip.ecoScore}/100"
                                else "${trips.size} logged trip(s)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalButton(
                            enabled = trips.isNotEmpty(),
                            onClick = {
                                val file = container.tripAndParkingRepository.exportCsvFile()
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/csv"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(intent, "Export Trip Log CSV"))
                            }
                        ) {
                            Icon(Icons.Rounded.Share, null)
                            Spacer(Modifier.width(4.dp))
                            Text("CSV")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!activeTrip.active) {
                            Button(onClick = { container.tripAndParkingRepository.startOrResetManualTrip() }) {
                                Text("Start Trip")
                            }
                        } else {
                            OutlinedButton(onClick = { container.tripAndParkingRepository.finishActiveTrip() }) {
                                Text("Finish & Save")
                            }
                        }
                    }
                }
            }
        }

        items(trips.take(10)) { t ->
            val df = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(t.startedAtMs))
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("$df · ${String.format(Locale.US, "%.2f", t.distanceKm)} km", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "${(t.durationSec / 60).coerceAtLeast(1)} min · Avg ${t.avgSpeedKmh.roundToInt()} km/h · Harsh ${t.harshEvents}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text("Eco ${t.ecoScore}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
private fun MetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    ElevatedCard(modifier = modifier) {
        Column(Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.titleLarge)
        }
    }
}
