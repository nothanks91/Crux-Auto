package com.crux.auto.car

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Handler
import android.os.HandlerThread
import android.view.Surface
import androidx.car.app.AppManager
import androidx.car.app.CarContext
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import com.crux.auto.AppContainer
import com.crux.auto.BuildConfig
import com.crux.auto.data.NavAndRoadState
import com.crux.auto.data.VehicleTelemetryState
import com.crux.core.NavBridge
import com.crux.core.RoadInfoBridge
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

class CruxSurfaceRenderer(
    private val carContext: CarContext,
    private val container: AppContainer
) : SurfaceCallback {

    enum class SurfaceMode {
        MAP,
        OBD_GAUGES,
        ADAS_3D
    }

    @Volatile
    var mode: SurfaceMode = SurfaceMode.MAP
        private set

    @Volatile
    var zoomLevel: Int = 15
        private set

    @Volatile
    private var headingUp: Boolean = true

    private var surface: Surface? = null
    private var width: Int = 0
    private var height: Int = 0
    private var dpi: Int = 160
    private var stableArea = Rect()
    private var visibleArea = Rect()

    private var renderThread: HandlerThread? = null
    private var renderHandler: Handler? = null
    @Volatile
    private var running = false

    private val pFill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val pText = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val rectF = RectF()

    fun attach() {
        try {
            carContext.getCarService(AppManager::class.java).setSurfaceCallback(this)
        } catch (_: Throwable) { }
    }

    fun detach() {
        stopLoop()
        try {
            carContext.getCarService(AppManager::class.java).setSurfaceCallback(null)
        } catch (_: Throwable) { }
        surface = null
    }

    fun setMode(newMode: SurfaceMode) {
        if (!BuildConfig.IS_POWER_BUILD && newMode != SurfaceMode.MAP) {
            mode = SurfaceMode.MAP
            return
        }
        mode = newMode
    }

    fun cycleMode(): SurfaceMode {
        if (!BuildConfig.IS_POWER_BUILD) {
            mode = SurfaceMode.MAP
            return mode
        }
        mode = when (mode) {
            SurfaceMode.MAP -> SurfaceMode.OBD_GAUGES
            SurfaceMode.OBD_GAUGES -> SurfaceMode.ADAS_3D
            SurfaceMode.ADAS_3D -> SurfaceMode.MAP
        }
        return mode
    }

    fun zoomIn() {
        zoomLevel = min(18, zoomLevel + 1)
    }

    fun zoomOut() {
        zoomLevel = max(6, zoomLevel - 1)
    }

    fun recenter() {
        headingUp = true
        zoomLevel = 15
    }

    override fun onSurfaceAvailable(surfaceContainer: SurfaceContainer) {
        surface = surfaceContainer.surface
        width = surfaceContainer.width
        height = surfaceContainer.height
        dpi = max(120, surfaceContainer.dpi)
        if (stableArea.isEmpty) {
            stableArea = Rect(0, 0, width, height)
        }
        startLoop()
    }

    override fun onVisibleAreaChanged(visibleArea: Rect) {
        this.visibleArea = visibleArea
    }

    override fun onStableAreaChanged(stableArea: Rect) {
        this.stableArea = stableArea
    }

    override fun onSurfaceDestroyed(surfaceContainer: SurfaceContainer) {
        stopLoop()
        surface = null
    }

    override fun onScale(focusX: Float, focusY: Float, scaleFactor: Float) {
        if (mode == SurfaceMode.MAP) {
            if (scaleFactor > 1.12f) zoomIn()
            else if (scaleFactor < 0.88f) zoomOut()
        }
    }

    private fun startLoop() {
        if (running) return
        running = true
        val thread = HandlerThread("CruxSurfaceRender").apply { start() }
        renderThread = thread
        val handler = Handler(thread.looper)
        renderHandler = handler
        handler.post(frameRunnable)
    }

    private fun stopLoop() {
        running = false
        renderHandler?.removeCallbacksAndMessages(null)
        renderThread?.quitSafely()
        renderThread = null
        renderHandler = null
    }

    private val frameRunnable = object : Runnable {
        override fun run() {
            if (!running) return
            val t0 = android.os.SystemClock.uptimeMillis()
            renderFrame()
            val elapsed = android.os.SystemClock.uptimeMillis() - t0
            val delay = if (mode == SurfaceMode.MAP) max(33L, 66L - elapsed) else max(16L, 33L - elapsed)
            renderHandler?.postDelayed(this, delay)
        }
    }

    private fun renderFrame() {
        val s = surface ?: return
        if (!s.isValid || width <= 0 || height <= 0) return

        val canvas: Canvas = try {
            s.lockHardwareCanvas()
        } catch (_: Throwable) {
            return
        }

        try {
            val dark = carContext.isDarkMode
            val nav = container.locationNavRepository.state.value
            val tel = container.telemetryRepository.state.value
            val k = max(1f, dpi / 160f)

            when (mode) {
                SurfaceMode.MAP -> drawMapSurface(canvas, nav, tel, dark, k)
                SurfaceMode.OBD_GAUGES -> drawObdCockpitSurface(canvas, nav, tel, dark, k)
                SurfaceMode.ADAS_3D -> {
                    container.adasRepository.updateVehicleState(
                        if (!tel.effectiveSpeedKmh.isNaN()) tel.effectiveSpeedKmh else nav.speedKmh,
                        nav.speedLimitKmh
                    )
                    container.adasRepository.draw3dRoad(canvas, width, height, dark, nav.mph)
                }
            }
        } finally {
            try {
                s.unlockCanvasAndPost(canvas)
            } catch (_: Throwable) { }
        }
    }

    private fun drawMapSurface(
        c: Canvas,
        nav: NavAndRoadState,
        tel: VehicleTelemetryState,
        dark: Boolean,
        k: Float
    ) {
        NavBridge.renderMapCanvas(
            c,
            width,
            height,
            nav.lat,
            nav.lon,
            nav.bearingDeg,
            zoomLevel,
            dark,
            headingUp,
            k
        )

        val safe = if (stableArea.isEmpty) Rect(0, 0, width, height) else stableArea
        val pad = 12f * k

        // Bottom-left: Speed pill + Speed limit circle
        val speedKmh = if (!tel.effectiveSpeedKmh.isNaN()) tel.effectiveSpeedKmh else nav.speedKmh
        val dispSpeed = if (nav.mph) (speedKmh * 0.621371f).roundToInt() else speedKmh.roundToInt()
        val unit = if (nav.mph) "mph" else "km/h"
        val speedStr = max(0, dispSpeed).toString()

        val pillH = 44f * k
        val pillTop = safe.bottom - pad - pillH
        val pillLeft = safe.left + pad
        pBold.textSize = 20f * k
        pText.textSize = 11f * k
        val sw = pBold.measureText(speedStr)
        val uw = pText.measureText(unit)
        val pillW = sw + uw + 26f * k

        rectF.set(pillLeft, pillTop, pillLeft + pillW, pillTop + pillH)
        pFill.color = if (dark) 0xD911141B.toInt() else 0xEBFFFFFF.toInt()
        c.drawRoundRect(rectF, 14f * k, 14f * k, pFill)
        pStroke.strokeWidth = 1.5f * k
        pStroke.color = if (nav.overspeed) 0xFFEF4444.toInt() else if (dark) 0x33FFFFFF else 0x22000000
        c.drawRoundRect(rectF, 14f * k, 14f * k, pStroke)

        pBold.textAlign = Paint.Align.LEFT
        pBold.color = if (nav.overspeed) 0xFFEF4444.toInt() else if (dark) Color.WHITE else 0xFF0F172A.toInt()
        val cy = rectF.centerY() - (pBold.ascent() + pBold.descent()) * 0.5f
        c.drawText(speedStr, pillLeft + 11f * k, cy, pBold)
        pText.textAlign = Paint.Align.LEFT
        pText.color = if (dark) 0xFF94A3B8.toInt() else 0xFF64748B.toInt()
        c.drawText(unit, pillLeft + 15f * k + sw, cy, pText)

        if (nav.speedLimitKmh > 0) {
            val lim = if (nav.mph) (nav.speedLimitKmh * 0.621371f).roundToInt() else nav.speedLimitKmh
            val r = pillH * 0.48f
            val lx = rectF.right + 10f * k + r
            val ly = rectF.centerY()
            pFill.color = Color.WHITE
            c.drawCircle(lx, ly, r, pFill)
            pStroke.strokeWidth = 3.5f * k
            pStroke.color = if (nav.overspeed) 0xFFFF2D20.toInt() else 0xFFE53935.toInt()
            c.drawCircle(lx, ly, r - 1.5f * k, pStroke)
            pBold.textAlign = Paint.Align.CENTER
            pBold.textSize = if (lim >= 100) 12f * k else 14f * k
            pBold.color = 0xFF111827.toInt()
            c.drawText(lim.toString(), lx, ly - (pBold.ascent() + pBold.descent()) * 0.5f, pBold)
        }

        // Top-right HUD chip: Hazard or Next Prayer / Weather
        val faith = container.faithRepository.state.value
        val chipText = when {
            nav.hazardType != RoadInfoBridge.HAZARD_NONE && nav.hazardLabel.isNotBlank() ->
                "${nav.hazardLabel} (${nav.hazardDistM.roundToInt()}m)"
            faith.mode != "off" && faith.snapshot != null && faith.snapshot.nextTitle.isNotBlank() ->
                "${faith.snapshot.nextTitle} · ${faith.snapshot.countdown}"
            nav.currentWeather != null ->
                "${nav.currentWeather.temp.roundToInt()}°${nav.currentWeather.unit} · ${nav.currentWeather.description}"
            else -> ""
        }
        if (chipText.isNotBlank()) {
            pBold.textSize = 12f * k
            pBold.textAlign = Paint.Align.LEFT
            val cw = pBold.measureText(chipText) + 22f * k
            val ch = 30f * k
            val cr = safe.right - pad
            val ct = safe.top + pad
            rectF.set(cr - cw, ct, cr, ct + ch)
            pFill.color = if (nav.hazardType != RoadInfoBridge.HAZARD_NONE) 0xE6B91C1C.toInt()
            else if (dark) 0xD911141B.toInt() else 0xEBFFFFFF.toInt()
            c.drawRoundRect(rectF, ch * 0.5f, ch * 0.5f, pFill)
            pBold.color = if (nav.hazardType != RoadInfoBridge.HAZARD_NONE || dark) Color.WHITE else 0xFF0F172A.toInt()
            c.drawText(chipText, rectF.left + 11f * k, rectF.centerY() - (pBold.ascent() + pBold.descent()) * 0.5f, pBold)
        }
    }

    private fun drawObdCockpitSurface(
        c: Canvas,
        nav: NavAndRoadState,
        tel: VehicleTelemetryState,
        dark: Boolean,
        k: Float
    ) {
        c.drawColor(if (dark) 0xFF090B10.toInt() else 0xFFF1F5F9.toInt())
        val safe = if (stableArea.isEmpty) Rect(0, 0, width, height) else stableArea
        val cx = safe.exactCenterX()
        val cy = safe.exactCenterY() + 8f * k
        val gaugeR = min(safe.width() * 0.21f, safe.height() * 0.36f)

        // Left Gauge: RPM Tachometer
        val rpmVal = if (!tel.rpm.isNaN()) tel.rpm else 0f
        drawArcGauge(
            c,
            cx - gaugeR * 1.45f,
            cy,
            gaugeR,
            rpmVal / 7000f,
            rpmVal.roundToInt().toString(),
            "RPM",
            if (rpmVal > 5200f) 0xFFEF4444.toInt() else 0xFFFE3211.toInt(),
            dark,
            k
        )

        // Center Hero Readout: Speed + Coolant + Voltage
        val speedKmh = if (!tel.effectiveSpeedKmh.isNaN()) tel.effectiveSpeedKmh else nav.speedKmh
        val dispSpeed = if (nav.mph) (speedKmh * 0.621371f).roundToInt() else speedKmh.roundToInt()
        pBold.textAlign = Paint.Align.CENTER
        pBold.textSize = 46f * k
        pBold.color = if (dark) Color.WHITE else 0xFF0F172A.toInt()
        c.drawText(max(0, dispSpeed).toString(), cx, cy - 6f * k, pBold)
        pText.textAlign = Paint.Align.CENTER
        pText.textSize = 13f * k
        pText.color = if (dark) 0xFF94A3B8.toInt() else 0xFF475569.toInt()
        c.drawText(if (nav.mph) "MPH" else "KM/H", cx, cy + 16f * k, pText)

        val voltStr = if (!tel.voltageV.isNaN()) String.format("%.1fV", tel.voltageV) else "— V"
        val coolStr = if (!tel.coolantC.isNaN()) "${tel.coolantC.roundToInt()}°C" else "— °C"
        pBold.textSize = 14f * k
        pBold.color = if (!tel.coolantC.isNaN() && tel.coolantC >= 102f) 0xFFEF4444.toInt() else 0xFF38BDF8.toInt()
        c.drawText("$coolStr  ·  $voltStr", cx, cy + 44f * k, pBold)

        // Right Gauge: Engine Load %
        val loadVal = if (!tel.loadPct.isNaN()) tel.loadPct else 0f
        drawArcGauge(
            c,
            cx + gaugeR * 1.45f,
            cy,
            gaugeR,
            loadVal / 100f,
            "${loadVal.roundToInt()}%",
            "LOAD",
            0xFF22C55E.toInt(),
            dark,
            k
        )

        // Top Status / Alert Bar
        pBold.textAlign = Paint.Align.CENTER
        pBold.textSize = 13f * k
        val topBanner = when {
            tel.milOn -> "MIL ON · ${tel.storedDtcs.size} DTC(s) · ${tel.preDriveHealthNote}"
            else -> "OBD-II: ${tel.obdStatusText} · ${tel.preDriveHealthNote}"
        }
        pBold.color = if (tel.milOn) 0xFFF97316.toInt() else if (dark) 0xFFCBD5E1.toInt() else 0xFF334155.toInt()
        c.drawText(topBanner, cx, safe.top + 24f * k, pBold)
    }

    private fun drawArcGauge(
        c: Canvas,
        cx: Float,
        cy: Float,
        r: Float,
        fraction: Float,
        valueStr: String,
        label: String,
        accentColor: Int,
        dark: Boolean,
        k: Float
    ) {
        val clamped = max(0f, min(1f, fraction))
        rectF.set(cx - r, cy - r, cx + r, cy + r)
        pStroke.strokeWidth = 11f * k
        pStroke.strokeCap = Paint.Cap.ROUND
        pStroke.color = if (dark) 0x26FFFFFF else 0x22000000
        c.drawArc(rectF, 135f, 270f, false, pStroke)

        pStroke.color = accentColor
        c.drawArc(rectF, 135f, 270f * clamped, false, pStroke)

        pBold.textAlign = Paint.Align.CENTER
        pBold.textSize = 22f * k
        pBold.color = if (dark) Color.WHITE else 0xFF0F172A.toInt()
        c.drawText(valueStr, cx, cy + 4f * k, pBold)

        pText.textAlign = Paint.Align.CENTER
        pText.textSize = 11f * k
        pText.color = if (dark) 0xFF94A3B8.toInt() else 0xFF64748B.toInt()
        c.drawText(label, cx, cy + 24f * k, pText)
    }
}
