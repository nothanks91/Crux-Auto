package com.crux.auto.ui.screens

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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.crux.auto.AppContainer
import com.crux.core.CruxCore
import com.crux.core.MapDownloadBridge
import com.crux.core.NavBridge
import kotlinx.coroutines.delay
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapsScreen(container: AppContainer) {
    val context = LocalContext.current
    val nav by container.locationNavRepository.state.collectAsStateWithLifecycle()

    var selectedStyle by remember { mutableIntStateOf(CruxCore.getMapStyle()) }
    var currentFolder by remember { mutableStateOf("") }
    val folderStack = remember { mutableStateListOf<String>() }
    var entries by remember { mutableStateOf<List<MapDownloadBridge.MapEntry>>(emptyList()) }
    var loadingIndex by remember { mutableStateOf(false) }
    var indexError by remember { mutableStateOf<String?>(null) }
    var downloadedMaps by remember { mutableStateOf(MapDownloadBridge.listDownloadedMaps(context)) }
    var activeMapPath by remember { mutableStateOf(MapDownloadBridge.getActiveMapPath(context)) }
    var progress by remember { mutableStateOf(MapDownloadBridge.getProgress(context)) }

    fun loadFolder(folder: String) {
        loadingIndex = true
        indexError = null
        MapDownloadBridge.listIndex(context, folder) { list, err ->
            loadingIndex = false
            if (list != null) entries = list
            indexError = err
        }
    }

    LaunchedEffect(Unit) {
        loadFolder("")
        while (true) {
            progress = MapDownloadBridge.getProgress(context)
            if (progress.finishedOk) {
                downloadedMaps = MapDownloadBridge.listDownloadedMaps(context)
                activeMapPath = MapDownloadBridge.getActiveMapPath(context)
            }
            delay(1000L)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Map Style & Routing Options
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Map Style & Routing", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    val styles = listOf(
                        CruxCore.MAP_STYLE_CLASSIC to "Classic",
                        CruxCore.MAP_STYLE_CLEAN to "Clean",
                        CruxCore.MAP_STYLE_MIDNIGHT to "Midnight",
                        CruxCore.MAP_STYLE_CONTRAST to "Contrast"
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        styles.forEachIndexed { idx, (code, label) ->
                            SegmentedButton(
                                selected = selectedStyle == code,
                                onClick = {
                                    selectedStyle = code
                                    CruxCore.setMapStyle(context, code)
                                    NavBridge.clearTileCache()
                                },
                                shape = SegmentedButtonDefaults.itemShape(idx, styles.size)
                            ) {
                                Text(label, maxLines = 1)
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    SettingSwitchRow(
                        title = "Speed Camera & Hazard Alerts",
                        subtitle = "Cached OpenStreetMap Overpass tiles",
                        checked = nav.speedCameraAlertsEnabled,
                        onCheckedChange = {
                            container.locationNavRepository.setFeatureToggles(it, nav.alongRouteWeatherEnabled)
                        }
                    )
                    SettingSwitchRow(
                        title = "Along-Route Weather Advisories",
                        subtitle = "Checks rain/storms ahead on active routes",
                        checked = nav.alongRouteWeatherEnabled,
                        onCheckedChange = {
                            container.locationNavRepository.setFeatureToggles(nav.speedCameraAlertsEnabled, it)
                        }
                    )
                    SettingSwitchRow(
                        title = "Avoid Tolls",
                        subtitle = "Applies to OSRM and offline A* routes",
                        checked = nav.avoidTolls,
                        onCheckedChange = {
                            container.locationNavRepository.setRoutingOptions(it, nav.avoidHighways)
                        }
                    )
                    SettingSwitchRow(
                        title = "Use Miles (mph)",
                        subtitle = "Switch between km/h and mph",
                        checked = nav.mph,
                        onCheckedChange = { container.locationNavRepository.setMph(it) }
                    )
                }
            }
        }

        // Active Download Progress
        if (progress.running || progress.paused) {
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            if (progress.running) "Downloading ${progress.name}" else "Paused: ${progress.name}",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { (progress.percent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "${progress.percent}% · ${progress.doneBytes / (1024 * 1024)} / ${progress.totalBytes / (1024 * 1024)} MB",
                            style = MaterialTheme.typography.labelMedium
                        )
                        progress.error?.let {
                            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (progress.running) {
                                OutlinedButton(onClick = { MapDownloadBridge.stopDownload(false) }) { Text("Pause") }
                            } else {
                                Button(onClick = { MapDownloadBridge.resumeDownload(context) }) { Text("Resume") }
                            }
                            OutlinedButton(onClick = { MapDownloadBridge.stopDownload(true) }) { Text("Cancel") }
                        }
                    }
                }
            }
        }

        // Downloaded Offline .map Files
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Downloaded Offline Maps (${downloadedMaps.size})", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    if (downloadedMaps.isEmpty()) {
                        Text(
                            "No .map files yet. Download a region below for 100% offline maps & A* routing.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        downloadedMaps.forEach { f: File ->
                            val selected = f.absolutePath == activeMapPath
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(f.name, style = MaterialTheme.typography.bodyMedium)
                                    Text("${f.length() / (1024 * 1024)} MB", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (selected) {
                                    Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
                                } else {
                                    FilledTonalButton(onClick = {
                                        if (MapDownloadBridge.selectMapFile(context, f)) {
                                            activeMapPath = f.absolutePath
                                            NavBridge.clearTileCache()
                                        }
                                    }) {
                                        Text("Use")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Mapsforge Online Catalog Browser
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (folderStack.isNotEmpty()) {
                    IconButton(onClick = {
                        val prev = folderStack.removeAt(folderStack.lastIndex)
                        currentFolder = prev
                        loadFolder(prev)
                    }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back")
                    }
                }
                Text(
                    if (currentFolder.isBlank()) "Mapsforge Catalog (Free OSM)" else "Catalog: $currentFolder",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(onClick = { loadFolder(currentFolder) }) {
                    Text("Refresh")
                }
            }
        }

        if (loadingIndex) {
            item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        } else if (indexError != null) {
            item {
                Text(
                    "Unable to load catalog: $indexError",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        } else {
            items(entries) { entry ->
                ElevatedCard(
                    onClick = {
                        if (entry.isDir) {
                            folderStack.add(currentFolder)
                            currentFolder = entry.path
                            loadFolder(entry.path)
                        } else {
                            MapDownloadBridge.startDownload(context, entry.path, entry.name)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            if (entry.isDir) Icons.Rounded.Folder else Icons.Rounded.Download,
                            null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(entry.name, style = MaterialTheme.typography.bodyMedium)
                            val meta = if (entry.isDir) entry.date else "${entry.sizeBytes / (1024 * 1024)} MB · ${entry.date}"
                            Text(meta, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
