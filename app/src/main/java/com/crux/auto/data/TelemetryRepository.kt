package com.crux.auto.data

import android.content.Context
import com.crux.core.ObdBridge
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

data class CarAlertEvent(
    val id: Int,
    val title: String,
    val subtitle: String = "",
    val critical: Boolean = false
)

data class VehicleTelemetryState(
    val obdStatus: Int = ObdBridge.STATUS_OFF,
    val obdStatusText: String = "Off",
    val obdAddress: String = "",
    val adapterInfo: String = "",
    val vin: String = "",
    val coolantC: Float = Float.NaN,
    val voltageV: Float = Float.NaN,
    val rpm: Float = Float.NaN,
    val obdSpeedKmh: Float = Float.NaN,
    val loadPct: Float = Float.NaN,
    val throttlePct: Float = Float.NaN,
    val intakeC: Float = Float.NaN,
    val stftPct: Float = Float.NaN,
    val ltftPct: Float = Float.NaN,
    val consumptionL100: Float = Float.NaN,
    val fuelLevelPct: Float = Float.NaN,
    val milOn: Boolean = false,
    val storedDtcs: List<String> = emptyList(),
    val pendingDtcs: List<String> = emptyList(),
    val alerts: List<ObdBridge.AlertItem> = emptyList(),
    val oemSpeedKmh: Float = Float.NaN,
    val oemEnergyLevelPct: Float = Float.NaN,
    val oemRangeKm: Float = Float.NaN,
    val oemOdometerKm: Float = Float.NaN,
    val preDriveHealthNote: String = "Ready"
) {
    val isLive: Boolean get() = obdStatus == ObdBridge.STATUS_LIVE
    val effectiveSpeedKmh: Float
        get() = when {
            !obdSpeedKmh.isNaN() -> obdSpeedKmh
            !oemSpeedKmh.isNaN() -> oemSpeedKmh
            else -> Float.NaN
        }
    val effectiveFuelPct: Float
        get() = when {
            !fuelLevelPct.isNaN() -> fuelLevelPct
            !oemEnergyLevelPct.isNaN() -> oemEnergyLevelPct
            else -> Float.NaN
        }
}

class TelemetryRepository(private val appContext: Context) {

    private val _state = MutableStateFlow(VehicleTelemetryState())
    val state: StateFlow<VehicleTelemetryState> = _state.asStateFlow()

    private val _alerts = MutableSharedFlow<CarAlertEvent>(extraBufferCapacity = 8)
    val alerts: SharedFlow<CarAlertEvent> = _alerts.asSharedFlow()

    private var lastAlertKey = ""
    private var lastAlertAt = 0L

    private val obdListener = ObdBridge.Listener { snap ->
        val cur = _state.value
        val health = computePreDriveHealth(snap)
        _state.value = cur.copy(
            obdStatus = snap.status,
            obdStatusText = snap.statusText,
            obdAddress = snap.address,
            adapterInfo = snap.adapterInfo,
            vin = snap.vin,
            coolantC = snap.coolantC,
            voltageV = snap.voltageV,
            rpm = snap.rpm,
            obdSpeedKmh = snap.speedKmh,
            loadPct = snap.loadPct,
            throttlePct = snap.throttlePct,
            intakeC = snap.intakeC,
            stftPct = snap.stftPct,
            ltftPct = snap.ltftPct,
            consumptionL100 = snap.consumptionL100,
            fuelLevelPct = snap.fuelLevelPct,
            milOn = snap.milOn,
            storedDtcs = snap.storedDtcs,
            pendingDtcs = snap.pendingDtcs,
            alerts = snap.alerts,
            preDriveHealthNote = health
        )

        val topCrit = snap.alerts.firstOrNull { it.level >= ObdBridge.LEVEL_WARN }
        if (topCrit != null) {
            val now = System.currentTimeMillis()
            if (topCrit.key != lastAlertKey || now - lastAlertAt > 30_000L) {
                lastAlertKey = topCrit.key
                lastAlertAt = now
                _alerts.tryEmit(
                    CarAlertEvent(
                        id = 2001,
                        title = topCrit.title,
                        subtitle = topCrit.advice,
                        critical = topCrit.level == ObdBridge.LEVEL_CRIT
                    )
                )
            }
        }
    }

    init {
        ObdBridge.addListener(obdListener)
    }

    fun startObd(address: String) {
        ObdBridge.start(appContext, address)
    }

    fun startDemo() {
        ObdBridge.setDemoMode(appContext)
    }

    fun stopObd() {
        ObdBridge.stop()
    }

    fun clearDtcs() {
        ObdBridge.clearDtcs()
    }

    fun listPairedBluetooth(): List<ObdBridge.PairedDevice> = ObdBridge.listPairedBluetooth()

    fun lookupDtc(code: String): ObdBridge.DtcDetail = ObdBridge.lookupDtc(appContext, code)

    fun explainDtcWithAi(code: String, onDone: (String?, String?) -> Unit) {
        ObdBridge.explainDtcWithAi(appContext, code) { text, err -> onDone(text, err) }
    }

    fun updateCarHardwareSpeed(speedMps: Float) {
        if (speedMps.isNaN() || speedMps < 0f) return
        _state.value = _state.value.copy(oemSpeedKmh = speedMps * 3.6f)
    }

    fun updateCarHardwareEnergy(fuelOrBatteryPct: Float, rangeMeters: Float) {
        val cur = _state.value
        _state.value = cur.copy(
            oemEnergyLevelPct = if (!fuelOrBatteryPct.isNaN()) fuelOrBatteryPct else cur.oemEnergyLevelPct,
            oemRangeKm = if (!rangeMeters.isNaN() && rangeMeters >= 0f) rangeMeters / 1000f else cur.oemRangeKm
        )
    }

    fun updateCarHardwareOdometer(odometerMeters: Float) {
        if (odometerMeters.isNaN() || odometerMeters < 0f) return
        _state.value = _state.value.copy(oemOdometerKm = odometerMeters / 1000f)
    }

    private fun computePreDriveHealth(snap: ObdBridge.Snapshot): String {
        if (snap.status != ObdBridge.STATUS_LIVE) return snap.statusText
        if (!snap.voltageV.isNaN() && snap.voltageV < 11.8f && (snap.rpm.isNaN() || snap.rpm < 300f)) {
            return "Low 12V battery (${String.format("%.1f", snap.voltageV)} V)"
        }
        if (snap.milOn || snap.storedDtcs.isNotEmpty()) {
            val count = snap.storedDtcs.size
            return "Check Engine: $count stored code${if (count == 1) "" else "s"}"
        }
        if (!snap.coolantC.isNaN() && snap.coolantC >= 105f) {
            return "High coolant temp (${snap.coolantC.toInt()} °C)"
        }
        return "All systems nominal"
    }
}
