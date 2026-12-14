package com.crux.auto.ui.screens

import android.content.ComponentName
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.crux.auto.AppContainer
import com.crux.auto.media.CruxMediaService
import com.crux.core.FaithBridge
import com.google.common.util.concurrent.ListenableFuture
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FaithScreen(container: AppContainer) {
    val context = LocalContext.current
    val nav by container.locationNavRepository.state.collectAsStateWithLifecycle()
    val faith by container.faithRepository.state.collectAsStateWithLifecycle()

    val modeKeys = remember { FaithBridge.getModeKeys() }
    val modeNames = remember { FaithBridge.getModeNames() }

    var controller by remember { mutableStateOf<MediaController?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var nowPlayingTitle by remember { mutableStateOf("") }

    DisposableEffect(context) {
        val token = SessionToken(context, ComponentName(context, CruxMediaService::class.java))
        val future: ListenableFuture<MediaController> = MediaController.Builder(context, token).buildAsync()
        val playerListener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onMediaMetadataChanged(mediaMetadata: androidx.media3.common.MediaMetadata) {
                nowPlayingTitle = mediaMetadata.title?.toString() ?: ""
            }
        }
        future.addListener({
            try {
                val ctrl = future.get()
                controller = ctrl
                isPlaying = ctrl.isPlaying
                nowPlayingTitle = ctrl.mediaMetadata.title?.toString() ?: ""
                ctrl.addListener(playerListener)
            } catch (_: Throwable) { }
        }, ContextCompat.getMainExecutor(context))

        onDispose {
            controller?.removeListener(playerListener)
            MediaController.releaseFuture(future)
            controller = null
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Faith Tradition Selector
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Multi-Faith Companion", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Offline astronomical schedules, compasses, travel prayers & AA split-screen radio.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        modeKeys.forEachIndexed { idx, key ->
                            FilterChip(
                                selected = faith.mode == key,
                                onClick = {
                                    container.faithRepository.setMode(
                                        key,
                                        nav.lat,
                                        nav.lon,
                                        if (nav.navActive) nav.remDurS else 0.0
                                    )
                                },
                                label = { Text(modeNames[idx]) }
                            )
                        }
                    }
                }
            }
        }

        // Active Faith Schedule & Travel Prayer
        val snap = faith.snapshot
        if (faith.mode != "off" && snap != null) {
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            if (snap.nextTitle.isNotBlank()) "${snap.nextTitle} · ${snap.countdown}" else snap.badge,
                            style = MaterialTheme.typography.headlineMedium
                        )
                        if (snap.calendarLine.isNotBlank()) {
                            Text(snap.calendarLine, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (snap.hasCompass) {
                            Spacer(Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Explore, null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    "${snap.compassTitle}: ${snap.compassDeg.roundToInt()}° (${snap.compassTargetName} · ${snap.compassDistKm.roundToInt()} km)",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        snap.rows.forEach { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        row.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (row.active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                    if (row.note.isNotBlank()) {
                                        Text(row.note, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Text(row.time, style = MaterialTheme.typography.titleMedium)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        FilledTonalButton(onClick = { container.faithRepository.speakTravelPrayer() }) {
                            Icon(Icons.Rounded.RecordVoiceOver, null)
                            Spacer(Modifier.width(6.dp))
                            Text("Speak Travel Prayer")
                        }
                    }
                }
            }
        }

        // Devotional Radio (Media3)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(faith.radioTitle, style = MaterialTheme.typography.titleMedium)
                    if (nowPlayingTitle.isNotBlank()) {
                        Text(
                            if (isPlaying) "Playing: $nowPlayingTitle" else "Paused: $nowPlayingTitle",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                if (isPlaying) {
                    OutlinedButton(onClick = { controller?.pause() }) {
                        Icon(Icons.Rounded.Stop, null)
                        Spacer(Modifier.width(4.dp))
                        Text("Pause")
                    }
                }
            }
        }

        itemsIndexed(faith.stations) { idx, st ->
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(st.name, style = MaterialTheme.typography.bodyMedium)
                        Text(st.subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Button(onClick = {
                        val effectiveMode = if (faith.mode == "off") "islam" else faith.mode
                        val item = CruxMediaService.stationMediaItem(effectiveMode, idx, st)
                        controller?.apply {
                            setMediaItem(item)
                            prepare()
                            play()
                        }
                    }) {
                        Icon(Icons.Rounded.PlayArrow, null)
                    }
                }
            }
        }
    }
}
