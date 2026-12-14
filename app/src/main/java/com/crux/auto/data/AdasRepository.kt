package com.crux.auto.data

import android.content.Context
import android.graphics.Canvas
import com.crux.core.AdasBridge
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

data class AdasUiState(
    val running: Boolean = false,
    val source: String = AdasBridge.SOURCE_DEMO,
    val fps: Float = 0f,
    val fcwLevel: Int = AdasBridge.FCW_NONE,
    val ldwSide: Int = AdasBridge.LDW_NONE,
    val lvdaDeparted: Boolean = false,
    val pedestrianAlert: Boolean = false,
    val leadDistanceM: Float = Float.NaN,
    val leadTtcSec: Float = Float.NaN,
    val statusText: String = "Stopped",
    val objectCount: Int = 0,
    val fcwEnabled: Boolean = true,
    val ldwEnabled: Boolean = true,
    val pedEnabled: Boolean = true,
    val lvdaEnabled: Boolean = true,
    val voiceEnabled: Boolean = true,
    val muted: Boolean = false,
    val horizonY: Float = 0.44f,
    val hoodY: Float = 0.86f,
    val fovDeg: Int = 120
)

class AdasRepository(private val appContext: Context) {

    private val prefs = appContext.getSharedPreferences("launcher", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(loadInitialState())
    val state: StateFlow<AdasUiState> = _state.asStateFlow()

    private val _alerts = MutableSharedFlow<CarAlertEvent>(extraBufferCapacity = 8)
    val alerts: SharedFlow<CarAlertEvent> = _alerts.asSharedFlow()

    private var lastAlertAt = 0L

    init {
        AdasBridge.setListener(object : AdasBridge.Listener {
            override fun onState(snapshot: AdasBridge.AdasSnapshot) {
                _state.value = _state.value.copy(
                    running = snapshot.running,
                    source = snapshot.source.ifBlank { _state.value.source },
                    fps = snapshot.fps,
                    fcwLevel = snapshot.fcwLevel,
                    ldwSide = snapshot.ldwSide,
                    lvdaDeparted = snapshot.lvdaDeparted,
                    pedestrianAlert = snapshot.pedestrianAlert,
                    leadDistanceM = snapshot.leadDistanceM,
                    leadTtcSec = snapshot.leadTtcSec,
                    statusText = snapshot.statusText,
                    objectCount = snapshot.objectCount
                )
                val now = System.currentTimeMillis()
                if (now - lastAlertAt > 4000L) {
                    when {
                        snapshot.fcwLevel == AdasBridge.FCW_CRITICAL -> {
                            lastAlertAt = now
                            _alerts.tryEmit(CarAlertEvent(4001, "BRAKE! Vehicle ahead", snapshot.statusText, critical = true))
                        }
                        snapshot.pedestrianAlert -> {
                            lastAlertAt = now
                            _alerts.tryEmit(CarAlertEvent(4002, "Pedestrian ahead", snapshot.statusText, critical = true))
                        }
                        snapshot.lvdaDeparted -> {
                            lastAlertAt = now
                            _alerts.tryEmit(CarAlertEvent(4003, "Lead vehicle moving", "Traffic ahead started moving", critical = false))
                        }
                    }
                }
            }

            override fun onStatus(status: String, error: Boolean) {
                _state.value = _state.value.copy(statusText = status)
            }
        })
    }

    fun start(source: String = _state.value.source) {
        AdasBridge.start(appContext, source)
        _state.value = _state.value.copy(running = true, source = source, statusText = "Starting $source...")
    }

    fun stop() {
        AdasBridge.stop()
        _state.value = _state.value.copy(running = false, fps = 0f, statusText = "Stopped")
    }

    fun toggleMute() {
        val s = _state.value
        updateConfig(
            fcw = s.fcwEnabled,
            ldw = s.ldwEnabled,
            ped = s.pedEnabled,
            lvda = s.lvdaEnabled,
            voice = s.voiceEnabled,
            muted = !s.muted,
            horizonY = s.horizonY,
            hoodY = s.hoodY,
            fovDeg = s.fovDeg
        )
    }

    fun updateVehicleState(speedKmh: Float, speedLimitKmh: Int) {
        AdasBridge.updateVehicleState(speedKmh, speedLimitKmh)
    }

    fun updateConfig(
        fcw: Boolean,
        ldw: Boolean,
        ped: Boolean,
        lvda: Boolean,
        voice: Boolean,
        muted: Boolean,
        horizonY: Float,
        hoodY: Float,
        fovDeg: Int
    ) {
        AdasBridge.saveConfig(appContext, fcw, ldw, ped, lvda, voice, muted, horizonY, hoodY, fovDeg)
        _state.value = _state.value.copy(
            fcwEnabled = fcw,
            ldwEnabled = ldw,
            pedEnabled = ped,
            lvdaEnabled = lvda,
            voiceEnabled = voice,
            muted = muted,
            horizonY = horizonY,
            hoodY = hoodY,
            fovDeg = fovDeg
        )
    }

    fun draw3dRoad(canvas: Canvas, width: Int, height: Int, darkMode: Boolean, mph: Boolean) {
        AdasBridge.draw3dRoad(appContext, canvas, width, height, darkMode, mph)
    }

    private fun loadInitialState(): AdasUiState = AdasUiState(
        fcwEnabled = prefs.getBoolean("adas_fcw", true),
        ldwEnabled = prefs.getBoolean("adas_ldw", true),
        pedEnabled = prefs.getBoolean("adas_ped", true),
        lvdaEnabled = prefs.getBoolean("adas_lvda", true),
        voiceEnabled = prefs.getBoolean("adas_voice", true),
        muted = prefs.getBoolean("adas_mute", false),
        horizonY = prefs.getFloat("adas_horizon_y", 0.44f),
        hoodY = prefs.getFloat("adas_hood_y", 0.86f),
        fovDeg = prefs.getInt("adas_fov_deg", 120)
    )
}
