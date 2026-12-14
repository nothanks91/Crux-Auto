package com.crux.auto.car

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.crux.auto.AppContainer
import com.crux.core.AdasBridge
import kotlinx.coroutines.launch

class AdasScreen(
    carContext: CarContext,
    private val container: AppContainer,
    private val renderer: CruxSurfaceRenderer
) : Screen(carContext) {

    private val handler = Handler(Looper.getMainLooper())
    private var lastInvalidateMs = 0L

    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onResume(owner: LifecycleOwner) {
                renderer.setMode(CruxSurfaceRenderer.SurfaceMode.ADAS_3D)
                if (!container.adasRepository.state.value.running) {
                    container.adasRepository.start(AdasBridge.SOURCE_DEMO)
                }
                scheduleInvalidate()
            }

            override fun onPause(owner: LifecycleOwner) {
                renderer.setMode(CruxSurfaceRenderer.SurfaceMode.MAP)
            }
        })

        lifecycleScope.launch {
            container.adasRepository.state.collect { scheduleInvalidate() }
        }
    }

    override fun onGetTemplate(): Template {
        val adas = container.adasRepository.state.value
        val nextSource = if (adas.source == AdasBridge.SOURCE_DEMO) AdasBridge.SOURCE_CAM2 else AdasBridge.SOURCE_DEMO

        val strip = ActionStrip.Builder()
            .addAction(
                Action.Builder()
                    .setTitle("Map")
                    .setOnClickListener { screenManager.pop() }
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setTitle(if (adas.running) "Stop" else "Start")
                    .setOnClickListener {
                        if (adas.running) container.adasRepository.stop()
                        else container.adasRepository.start(adas.source)
                    }
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setTitle(if (nextSource == AdasBridge.SOURCE_CAM2) "Camera" else "Demo")
                    .setOnClickListener {
                        container.adasRepository.start(nextSource)
                        CarToast.makeText(carContext, "Switched ADAS to $nextSource", CarToast.LENGTH_SHORT).show()
                    }
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setTitle(if (adas.muted) "Unmute" else "Mute")
                    .setOnClickListener { container.adasRepository.toggleMute() }
                    .build()
            )
            .build()

        return NavigationTemplate.Builder()
            .setActionStrip(strip)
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
