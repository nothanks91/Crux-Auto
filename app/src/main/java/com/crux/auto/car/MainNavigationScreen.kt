package com.crux.auto.car

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.car.app.AppManager
import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.Alert
import androidx.car.app.model.CarText
import androidx.car.app.model.DateTimeWithZone
import androidx.car.app.model.Template
import androidx.car.app.navigation.NavigationManager
import androidx.car.app.navigation.NavigationManagerCallback
import androidx.car.app.navigation.model.Destination
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.car.app.navigation.model.RoutingInfo
import androidx.car.app.navigation.model.Step
import androidx.car.app.navigation.model.TravelEstimate
import androidx.car.app.navigation.model.Trip
import androidx.car.app.versioning.CarAppApiLevels
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.crux.auto.AppContainer
import com.crux.auto.BuildConfig
import com.crux.auto.R
import com.crux.auto.data.CarAlertEvent
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import java.util.TimeZone
import kotlin.math.roundToLong

class MainNavigationScreen(
    carContext: CarContext,
    private val container: AppContainer,
    private val renderer: CruxSurfaceRenderer
) : Screen(carContext) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val navManager = carContext.getCarService(NavigationManager::class.java)
    private var lastInvalidateMs = 0L
    private var navReportedActive = false
    private var lastPrayerWarningShown = ""

    init {
        navManager.setNavigationManagerCallback(object : NavigationManagerCallback {
            override fun onStopNavigation() {
                container.locationNavRepository.stopNavigation()
                navReportedActive = false
                scheduleInvalidate()
            }
        })

        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onResume(owner: LifecycleOwner) {
                renderer.setMode(CruxSurfaceRenderer.SurfaceMode.MAP)
                scheduleInvalidate()
            }
        })

        lifecycleScope.launch {
            container.locationNavRepository.state.collect { nav ->
                val speed = if (!container.telemetryRepository.state.value.effectiveSpeedKmh.isNaN()) {
                    container.telemetryRepository.state.value.effectiveSpeedKmh
                } else {
                    nav.speedKmh
                }
                container.adasRepository.updateVehicleState(speed, nav.speedLimitKmh)
                container.faithRepository.refresh(nav.lat, nav.lon, if (nav.navActive) nav.remDurS else 0.0)
                syncNavigationManager()
                checkRoutePrayerBanner()
                scheduleInvalidate()
            }
        }

        lifecycleScope.launch {
            container.telemetryRepository.state.collect {
                scheduleInvalidate()
            }
        }

        lifecycleScope.launch {
            merge(
                container.telemetryRepository.alerts,
                container.locationNavRepository.alerts,
                container.adasRepository.alerts
            ).collect { event ->
                showCarAlert(event)
            }
        }
    }

    override fun onGetTemplate(): Template {
        val nav = container.locationNavRepository.state.value
        val builder = NavigationTemplate.Builder()

        val actionStrip = ActionStrip.Builder()
            .addAction(
                Action.Builder()
                    .setIcon(carIcon(carContext, R.drawable.ic_search))
                    .setOnClickListener {
                        screenManager.push(DestinationSearchScreen(carContext, container))
                    }
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setIcon(carIcon(carContext, R.drawable.ic_obd))
                    .setOnClickListener {
                        screenManager.push(ObdScreen(carContext, container, renderer))
                    }
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setIcon(carIcon(carContext, R.drawable.ic_faith))
                    .setOnClickListener {
                        screenManager.push(FaithScreen(carContext, container))
                    }
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setIcon(carIcon(carContext, R.drawable.ic_weather))
                    .setOnClickListener {
                        screenManager.push(WeatherTripScreen(carContext, container))
                    }
                    .build()
            )
            .build()
        builder.setActionStrip(actionStrip)

        val mapActions = ActionStrip.Builder()
            .addAction(
                Action.Builder()
                    .setIcon(carIcon(carContext, R.drawable.ic_zoom_in))
                    .setOnClickListener { renderer.zoomIn() }
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setIcon(carIcon(carContext, R.drawable.ic_zoom_out))
                    .setOnClickListener { renderer.zoomOut() }
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setIcon(carIcon(carContext, R.drawable.ic_recenter))
                    .setOnClickListener { renderer.recenter() }
                    .build()
            )
        if (BuildConfig.IS_POWER_BUILD) {
            mapActions.addAction(
                Action.Builder()
                    .setIcon(carIcon(carContext, R.drawable.ic_adas))
                    .setOnClickListener {
                        screenManager.push(AdasScreen(carContext, container, renderer))
                    }
                    .build()
            )
        }
        builder.setMapActionStrip(mapActions.build())

        if (nav.navActive) {
            val step = Step.Builder(nav.instruction.ifBlank { "Continue on route" })
                .setManeuver(toCarManeuver(carContext, nav.maneuverIcon))
                .apply {
                    if (nav.nextStreet.isNotBlank()) setRoad(nav.nextStreet)
                }
                .build()

            val routingInfo = RoutingInfo.Builder()
                .setCurrentStep(step, toCarDistance(nav.distToTurnM, nav.mph))
                .build()
            builder.setNavigationInfo(routingInfo)

            val arrivalMs = System.currentTimeMillis() + (nav.remDurS.roundToLong().coerceAtLeast(60L) * 1000L)
            val tz = TimeZone.getDefault()
            val eta = DateTimeWithZone.create(arrivalMs, (tz.getOffset(arrivalMs) / 1000), tz.id)
            val estimate = TravelEstimate.Builder(toCarDistance(nav.remDistM, nav.mph), eta)
                .setRemainingTimeSeconds(nav.remDurS.roundToLong().coerceAtLeast(1L))
                .build()
            builder.setDestinationTravelEstimate(estimate)
        }

        return builder.build()
    }

    private fun syncNavigationManager() {
        val nav = container.locationNavRepository.state.value
        if (nav.navActive && !navReportedActive) {
            navReportedActive = true
            try {
                navManager.navigationStarted()
            } catch (_: Throwable) { }
        } else if (!nav.navActive && navReportedActive) {
            navReportedActive = false
            try {
                navManager.navigationEnded()
            } catch (_: Throwable) { }
        }

        if (nav.navActive) {
            try {
                val dest = Destination.Builder()
                    .setName(nav.destName.ifBlank { "Destination" })
                    .build()
                val step = Step.Builder(nav.instruction.ifBlank { "Continue" })
                    .setManeuver(toCarManeuver(carContext, nav.maneuverIcon))
                    .apply { if (nav.nextStreet.isNotBlank()) setRoad(nav.nextStreet) }
                    .build()
                val arrivalMs = System.currentTimeMillis() + (nav.remDurS.roundToLong().coerceAtLeast(60L) * 1000L)
                val tz = TimeZone.getDefault()
                val eta = DateTimeWithZone.create(arrivalMs, tz.getOffset(arrivalMs) / 1000, tz.id)
                val destEstimate = TravelEstimate.Builder(toCarDistance(nav.remDistM, nav.mph), eta)
                    .setRemainingTimeSeconds(nav.remDurS.roundToLong().coerceAtLeast(1L))
                    .build()
                val stepEstimate = TravelEstimate.Builder(toCarDistance(nav.distToTurnM, nav.mph), eta)
                    .setRemainingTimeSeconds((nav.remDurS / 4.0).roundToLong().coerceAtLeast(1L))
                    .build()
                val trip = Trip.Builder()
                    .addDestination(dest, destEstimate)
                    .addStep(step, stepEstimate)
                    .setCurrentRoad(nav.currentStreet.ifBlank { "Road" })
                    .build()
                navManager.updateTrip(trip)
            } catch (_: Throwable) { }
        }
    }

    private fun checkRoutePrayerBanner() {
        val warn = container.faithRepository.state.value.routePrayerWarning ?: return
        if (warn != lastPrayerWarningShown) {
            lastPrayerWarningShown = warn
            showCarAlert(CarAlertEvent(5001, "Prayer window before ETA", warn, critical = false))
        }
    }

    private fun showCarAlert(event: CarAlertEvent) {
        mainHandler.post {
            if (carContext.carAppApiLevel >= CarAppApiLevels.LEVEL_5) {
                try {
                    val alert = Alert.Builder(event.id, CarText.create(event.title), if (event.critical) 8000L else 6000L)
                        .setIcon(carIcon(carContext, R.drawable.ic_warning))
                        .apply {
                            if (event.subtitle.isNotBlank()) {
                                setSubtitle(CarText.create(event.subtitle.take(80)))
                            }
                        }
                        .build()
                    carContext.getCarService(AppManager::class.java).showAlert(alert)
                    return@post
                } catch (_: Throwable) { }
            }
            CarToast.makeText(carContext, event.title, CarToast.LENGTH_LONG).show()
        }
    }

    private fun scheduleInvalidate() {
        val now = SystemClock.uptimeMillis()
        val elapsed = now - lastInvalidateMs
        if (elapsed >= 1000L) {
            lastInvalidateMs = now
            invalidate()
        } else {
            mainHandler.removeCallbacks(delayedInvalidate)
            mainHandler.postDelayed(delayedInvalidate, 1000L - elapsed)
        }
    }

    private val delayedInvalidate = Runnable {
        lastInvalidateMs = SystemClock.uptimeMillis()
        invalidate()
    }
}
