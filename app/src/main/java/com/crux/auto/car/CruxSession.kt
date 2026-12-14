package com.crux.auto.car

import android.content.Intent
import android.content.res.Configuration
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.hardware.CarHardwareManager
import androidx.car.app.hardware.common.CarValue
import androidx.car.app.hardware.info.EnergyLevel
import androidx.car.app.hardware.info.Mileage
import androidx.car.app.hardware.info.Speed
import androidx.car.app.versioning.CarAppApiLevels
import androidx.core.content.ContextCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.crux.auto.CruxAutoApp
import com.crux.core.CruxCore

class CruxSession : Session() {

    private lateinit var renderer: CruxSurfaceRenderer

    override fun onCreateScreen(intent: Intent): Screen {
        val container = (carContext.applicationContext as CruxAutoApp).container
        CruxCore.setDarkMode(carContext.isDarkMode)

        renderer = CruxSurfaceRenderer(carContext, container)
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                container.locationNavRepository.startLocationUpdates()
                container.tripAndParkingRepository.onCarSessionStarted()
                subscribeCarHardware(container)
                renderer.attach()
            }

            override fun onStop(owner: LifecycleOwner) {
                renderer.detach()
            }

            override fun onDestroy(owner: LifecycleOwner) {
                renderer.detach()
                val navState = container.locationNavRepository.state.value
                container.tripAndParkingRepository.onCarSessionEnded(
                    container.locationNavRepository.getLastLocation(),
                    navState.currentStreet
                )
            }
        })

        return MainNavigationScreen(carContext, container, renderer)
    }

    override fun onCarConfigurationChanged(newConfiguration: Configuration) {
        super.onCarConfigurationChanged(newConfiguration)
        CruxCore.setDarkMode(carContext.isDarkMode)
    }

    private fun subscribeCarHardware(container: com.crux.auto.AppContainer) {
        if (carContext.carAppApiLevel < CarAppApiLevels.LEVEL_3) return
        try {
            val exec = ContextCompat.getMainExecutor(carContext)
            val hw = carContext.getCarService(CarHardwareManager::class.java)
            val info = hw.carInfo

            info.addSpeedListener(exec) { speed: Speed ->
                val raw = speed.displaySpeedMetersPerSecond
                if (raw.status == CarValue.STATUS_SUCCESS) {
                    raw.value?.let { container.telemetryRepository.updateCarHardwareSpeed(it) }
                }
            }

            info.addEnergyLevelListener(exec) { energy: EnergyLevel ->
                val fuel = if (energy.fuelPercent.status == CarValue.STATUS_SUCCESS) {
                    energy.fuelPercent.value ?: Float.NaN
                } else Float.NaN
                val batt = if (energy.batteryPercent.status == CarValue.STATUS_SUCCESS) {
                    energy.batteryPercent.value ?: Float.NaN
                } else Float.NaN
                val pct = if (!fuel.isNaN()) fuel else batt
                val range = if (energy.rangeRemainingMeters.status == CarValue.STATUS_SUCCESS) {
                    energy.rangeRemainingMeters.value ?: Float.NaN
                } else Float.NaN
                if (!pct.isNaN() || !range.isNaN()) {
                    container.telemetryRepository.updateCarHardwareEnergy(pct, range)
                }
            }

            info.addMileageListener(exec) { mileage: Mileage ->
                if (mileage.odometerMeters.status == CarValue.STATUS_SUCCESS) {
                    mileage.odometerMeters.value?.let {
                        container.telemetryRepository.updateCarHardwareOdometer(it)
                    }
                }
            }
        } catch (_: Throwable) {
            // Hardware telemetry permissions optional; falls back to OBD-II + GPS cleanly.
        }
    }
}
