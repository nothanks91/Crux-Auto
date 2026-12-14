package com.crux.auto.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.crux.auto.AppContainer
import com.crux.core.AdasBridge
import com.crux.core.CruxCore
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AdasScreen(container: AppContainer) {
    val context = LocalContext.current
    val adas by container.adasRepository.state.collectAsStateWithLifecycle()

    val langCodes = remember { CruxCore.getLanguageCodes() }
    val langNames = remember { CruxCore.getLanguageNames() }
    var selectedLang by remember { mutableStateOf(CruxCore.getLanguage(context)) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // ADAS Engine Controls
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Pure-Java ADAS Vision", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${adas.statusText} · ${adas.fps.roundToInt()} FPS · ${adas.objectCount} object(s)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!adas.leadDistanceM.isNaN()) {
                        Text(
                            "Lead: ${String.format("%.1f", adas.leadDistanceM)} m · TTC ${if (adas.leadTtcSec.isNaN()) "—" else String.format("%.1f s", adas.leadTtcSec)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.height(10.dp))

                    val sources = listOf(
                        AdasBridge.SOURCE_DEMO to "Demo 12 FPS",
                        AdasBridge.SOURCE_CAM2 to "Rear Camera2"
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        sources.forEachIndexed { idx, (id, lbl) ->
                            SegmentedButton(
                                selected = adas.source == id,
                                onClick = { container.adasRepository.start(id) },
                                shape = SegmentedButtonDefaults.itemShape(idx, sources.size)
                            ) {
                                Text(lbl)
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            if (adas.running) container.adasRepository.stop()
                            else container.adasRepository.start(adas.source)
                        }) {
                            Text(if (adas.running) "Stop ADAS" else "Start ADAS")
                        }
                        OutlinedButton(onClick = { container.adasRepository.toggleMute() }) {
                            Text(if (adas.muted) "Unmute Alerts" else "Mute Alerts")
                        }
                    }
                }
            }
        }

        // Alert Toggles & Calibration
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Safety Alerts & Calibration", style = MaterialTheme.typography.titleMedium)
                    SettingSwitchRow(
                        title = "Forward Collision Warning (FCW)",
                        subtitle = "Audio chime + voice + AA banner",
                        checked = adas.fcwEnabled,
                        onCheckedChange = {
                            container.adasRepository.updateConfig(
                                it, adas.ldwEnabled, adas.pedEnabled, adas.lvdaEnabled,
                                adas.voiceEnabled, adas.muted, adas.horizonY, adas.hoodY, adas.fovDeg
                            )
                        }
                    )
                    SettingSwitchRow(
                        title = "Lane Departure Warning (LDW >= 45 km/h)",
                        subtitle = "Speed-gated lane drift beep",
                        checked = adas.ldwEnabled,
                        onCheckedChange = {
                            container.adasRepository.updateConfig(
                                adas.fcwEnabled, it, adas.pedEnabled, adas.lvdaEnabled,
                                adas.voiceEnabled, adas.muted, adas.horizonY, adas.hoodY, adas.fovDeg
                            )
                        }
                    )
                    SettingSwitchRow(
                        title = "Pedestrian & Cyclist Corridor",
                        subtitle = "Warns when vulnerable road users enter path",
                        checked = adas.pedEnabled,
                        onCheckedChange = {
                            container.adasRepository.updateConfig(
                                adas.fcwEnabled, adas.ldwEnabled, it, adas.lvdaEnabled,
                                adas.voiceEnabled, adas.muted, adas.horizonY, adas.hoodY, adas.fovDeg
                            )
                        }
                    )
                    SettingSwitchRow(
                        title = "Lead-Vehicle Departure (Stoplight)",
                        subtitle = "Chimes when stopped traffic moves ahead",
                        checked = adas.lvdaEnabled,
                        onCheckedChange = {
                            container.adasRepository.updateConfig(
                                adas.fcwEnabled, adas.ldwEnabled, adas.pedEnabled, it,
                                adas.voiceEnabled, adas.muted, adas.horizonY, adas.hoodY, adas.fovDeg
                            )
                        }
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("Horizon Y: ${(adas.horizonY * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = adas.horizonY,
                        onValueChange = {
                            container.adasRepository.updateConfig(
                                adas.fcwEnabled, adas.ldwEnabled, adas.pedEnabled, adas.lvdaEnabled,
                                adas.voiceEnabled, adas.muted, it, adas.hoodY, adas.fovDeg
                            )
                        },
                        valueRange = 0.25f..0.65f
                    )
                    Text("Hood Y: ${(adas.hoodY * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = adas.hoodY,
                        onValueChange = {
                            container.adasRepository.updateConfig(
                                adas.fcwEnabled, adas.ldwEnabled, adas.pedEnabled, adas.lvdaEnabled,
                                adas.voiceEnabled, adas.muted, adas.horizonY, it, adas.fovDeg
                            )
                        },
                        valueRange = 0.70f..0.96f
                    )
                }
            }
        }

        // Language Picker (16 languages from Crux)
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("App Language (16 Crux Locales)", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        langCodes.forEachIndexed { idx, code ->
                            FilterChip(
                                selected = selectedLang == code,
                                onClick = {
                                    selectedLang = code
                                    CruxCore.setLanguage(context, code)
                                },
                                label = { Text(langNames[idx]) }
                            )
                        }
                    }
                }
            }
        }

        // Android Auto Power-User Setup Guide
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Android Auto Sideload & DHU Setup", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "1. Open Phone Settings → Apps → Android Auto → Additional settings.\n" +
                            "2. Tap Version 10 times to enable Developer Mode.\n" +
                            "3. Open the 3-dot menu → Developer settings → Enable 'Unknown sources'.\n" +
                            "4. Plug into your car (or start Head Unit Server for DHU testing).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
