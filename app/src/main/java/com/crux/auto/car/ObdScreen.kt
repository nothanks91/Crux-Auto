package com.crux.auto.car

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.Header
import androidx.car.app.model.Pane
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.crux.auto.AppContainer
import com.crux.auto.BuildConfig
import com.crux.auto.R
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class ObdScreen(
    carContext: CarContext,
    private val container: AppContainer,
    private val renderer: CruxSurfaceRenderer
) : Screen(carContext) {

    private val handler = Handler(Looper.getMainLooper())
    private var lastInvalidateMs = 0L

    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onResume(owner: LifecycleOwner) {
                if (BuildConfig.IS_POWER_BUILD) {
                    renderer.setMode(CruxSurfaceRenderer.SurfaceMode.OBD_GAUGES)
                }
                scheduleInvalidate()
            }

            override fun onPause(owner: LifecycleOwner) {
                if (BuildConfig.IS_POWER_BUILD) {
                    renderer.setMode(CruxSurfaceRenderer.SurfaceMode.MAP)
                }
            }
        })

        lifecycleScope.launch {
            container.telemetryRepository.state.collect {
                scheduleInvalidate()
            }
        }
    }

    override fun onGetTemplate(): Template {
        val tel = container.telemetryRepository.state.value

        if (BuildConfig.IS_POWER_BUILD) {
            val strip = ActionStrip.Builder()
                .addAction(
                    Action.Builder()
                        .setTitle("Map")
                        .setOnClickListener { screenManager.pop() }
                        .build()
                )
                .addAction(
                    Action.Builder()
                        .setTitle(if (tel.isLive) "Stop OBD" else "Demo OBD")
                        .setOnClickListener {
                            if (tel.isLive) container.telemetryRepository.stopObd()
                            else {
                                container.telemetryRepository.startDemo()
                                CarToast.makeText(carContext, "OBD Demo active", CarToast.LENGTH_SHORT).show()
                            }
                        }
                        .build()
                )
                .addAction(
                    Action.Builder()
                        .setTitle("DTCs (${tel.storedDtcs.size})")
                        .setOnClickListener { screenManager.push(DtcScreen(carContext, container)) }
                        .build()
                )
                .build()

            return NavigationTemplate.Builder()
                .setActionStrip(strip)
                .build()
        }

        // Play flavor: clean template-based vehicle summary
        val pane = Pane.Builder()
            .addRow(
                Row.Builder()
                    .setTitle("Status: ${tel.obdStatusText}")
                    .addText(tel.preDriveHealthNote)
                    .build()
            )
            .addRow(
                Row.Builder()
                    .setTitle(
                        "Coolant ${if (tel.coolantC.isNaN()) "—" else "${tel.coolantC.roundToInt()} °C"} · " +
                            "Battery ${if (tel.voltageV.isNaN()) "—" else String.format("%.1f V", tel.voltageV)}"
                    )
                    .addText(
                        "RPM ${if (tel.rpm.isNaN()) "—" else tel.rpm.roundToInt()} · " +
                            "Codes: ${tel.storedDtcs.size}"
                    )
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setTitle(if (tel.isLive) "Stop" else "Demo")
                    .setOnClickListener {
                        if (tel.isLive) container.telemetryRepository.stopObd()
                        else container.telemetryRepository.startDemo()
                    }
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setTitle("DTCs")
                    .setOnClickListener { screenManager.push(DtcScreen(carContext, container)) }
                    .build()
            )
            .build()

        return PaneTemplate.Builder(pane)
            .setHeader(
                Header.Builder()
                    .setTitle("Vehicle Telemetry")
                    .setStartHeaderAction(Action.BACK)
                    .build()
            )
            .build()
    }

    private fun scheduleInvalidate() {
        val now = SystemClock.uptimeMillis()
        val elapsed = now - lastInvalidateMs
        if (elapsed >= 1000L) {
            lastInvalidateMs = now
            invalidate()
        } else {
            handler.removeCallbacks(delayed)
            handler.postDelayed(delayed, 1000L - elapsed)
        }
    }

    private val delayed = Runnable {
        lastInvalidateMs = SystemClock.uptimeMillis()
        invalidate()
    }
}
