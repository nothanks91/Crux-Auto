package com.crux.auto.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import com.crux.core.CruxCore
import com.crux.core.NavBridge
import com.crux.core.RoadInfoBridge
import com.crux.core.WeatherBridge
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

data class NavAndRoadState(
    val hasLocation: Boolean = false,
    val lat: Double = 37.7749,
    val lon: Double = -122.4194,
    val speedKmh: Float = 0f,
    val bearingDeg: Float = 0f,
    val navActive: Boolean = false,
    val destName: String = "",
    val instruction: String = "",
    val currentStreet: String = "",
    val nextStreet: String = "",
    val maneuverIcon: Int = 0,
    val distToTurnM: Double = 0.0,
    val remDistM: Double = 0.0,
    val remDurS: Double = 0.0,
    val trafficDelayS: Int = 0,
    val offlineRoute: Boolean = false,
    val speedLimitKmh: Int = 0,
    val overspeed: Boolean = false,
    val hazardType: Int = RoadInfoBridge.HAZARD_NONE,
    val hazardLabel: String = "",
    val hazardDistM: Double = 0.0,
    val currentWeather: WeatherBridge.WeatherSnapshot? = null,
    val routeWeather: List<WeatherBridge.RouteWeatherPoint> = emptyList(),
    val mph: Boolean = false,
    val avoidTolls: Boolean = false,
    val avoidHighways: Boolean = false,
    val alongRouteWeatherEnabled: Boolean = true,
    val speedCameraAlertsEnabled: Boolean = true
)

class LocationNavRepository(
    private val appContext: Context,
    private val tripRepo: TripAndParkingRepository
) {
    private val prefs = CruxCore.prefs(appContext)
    private val lm = appContext.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    private val _state = MutableStateFlow(
        NavAndRoadState(
            mph = prefs.getBoolean("mph", false),
            avoidTolls = prefs.getBoolean("nav_avoid_tolls", false),
            avoidHighways = prefs.getBoolean("nav_avoid_motorways", false),
            alongRouteWeatherEnabled = prefs.getBoolean("along_route_weather", true),
            speedCameraAlertsEnabled = prefs.getBoolean("road_alerts", true)
        )
    )
    val state: StateFlow<NavAndRoadState> = _state.asStateFlow()

    private val _alerts = MutableSharedFlow<CarAlertEvent>(extraBufferCapacity = 8)
    val alerts: SharedFlow<CarAlertEvent> = _alerts.asSharedFlow()

    private var tracking = false
    private var lastLocation: Location? = null
    private var lastWeatherFetchMs = 0L
    private var lastHazardType = RoadInfoBridge.HAZARD_NONE
    private var lastHazardAt = 0L

    private val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            handleLocation(location)
        }

        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}
    }

    fun startLocationUpdates() {
        if (tracking) return
        val fine = ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        if (!fine && !coarse) return

        tracking = true
        try {
            val last = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                ?: lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            if (last != null) handleLocation(last)
            if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 2f, listener, Looper.getMainLooper())
            }
            if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 5000L, 15f, listener, Looper.getMainLooper())
            }
        } catch (_: SecurityException) {
            tracking = false
        } catch (_: Throwable) { }
    }

    fun stopLocationUpdates() {
        if (!tracking) return
        tracking = false
        try {
            lm.removeUpdates(listener)
        } catch (_: Throwable) { }
    }

    fun getLastLocation(): Location? = lastLocation

    fun setMph(mph: Boolean) {
        prefs.edit().putBoolean("mph", mph).apply()
        _state.value = _state.value.copy(mph = mph)
    }

    fun setRoutingOptions(avoidTolls: Boolean, avoidHighways: Boolean) {
        prefs.edit()
            .putBoolean("nav_avoid_tolls", avoidTolls)
            .putBoolean("nav_avoid_motorways", avoidHighways)
            .apply()
        _state.value = _state.value.copy(avoidTolls = avoidTolls, avoidHighways = avoidHighways)
    }

    fun setFeatureToggles(speedCameras: Boolean, routeWeather: Boolean) {
        prefs.edit()
            .putBoolean("road_alerts", speedCameras)
            .putBoolean("along_route_weather", routeWeather)
            .apply()
        _state.value = _state.value.copy(
            speedCameraAlertsEnabled = speedCameras,
            alongRouteWeatherEnabled = routeWeather
        )
    }

    fun searchPlaces(query: String, onResult: (List<NavBridge.PlaceResult>, String?) -> Unit) {
        val cur = _state.value
        NavBridge.searchPlaces(appContext, query, cur.lat, cur.lon, cur.mph) { places, err ->
            onResult(places, err)
        }
    }

    fun searchCategory(category: String, onResult: (List<NavBridge.PlaceResult>, String?) -> Unit) {
        val cur = _state.value
        NavBridge.searchCategory(appContext, category, cur.lat, cur.lon, cur.mph) { places, err ->
            onResult(places, err)
        }
    }

    fun computeRoute(
        dest: NavBridge.PlaceResult,
        onResult: (NavBridge.RouteSummary?, String?) -> Unit
    ) {
        val cur = _state.value
        NavBridge.computeRoute(
            appContext,
            cur.lat,
            cur.lon,
            dest.lat,
            dest.lon,
            dest.name,
            cur.avoidTolls,
            cur.avoidHighways
        ) { route, err ->
            if (route != null) NavBridge.saveRecent(appContext, dest)
            onResult(route, err)
        }
    }

    fun startNavigation(route: NavBridge.RouteSummary) {
        NavBridge.startNavigation(appContext, route)
        refreshNavSnapshot()
        if (_state.value.alongRouteWeatherEnabled) {
            fetchAlongRouteWeather()
        }
    }

    fun stopNavigation() {
        NavBridge.stopNavigation(appContext)
        _state.value = _state.value.copy(routeWeather = emptyList())
        refreshNavSnapshot()
    }

    fun refreshWeatherNow() {
        val cur = _state.value
        WeatherBridge.fetchCurrent(appContext, cur.lat, cur.lon) { snap, _ ->
            if (snap != null) {
                _state.value = _state.value.copy(currentWeather = snap)
            }
        }
        if (cur.navActive && cur.alongRouteWeatherEnabled) {
            fetchAlongRouteWeather()
        }
    }

    fun fetchAlongRouteWeather() {
        val pts = NavBridge.sampleRoutePoints(3)
        if (pts.isEmpty()) return
        WeatherBridge.fetchRouteWeather(appContext, pts) { list ->
            _state.value = _state.value.copy(routeWeather = list)
            val severe = list.firstOrNull { it.severe }
            if (severe != null) {
                _alerts.tryEmit(
                    CarAlertEvent(
                        id = 3001,
                        title = "${severe.description} ahead near ${severe.label}",
                        subtitle = "${severe.temp.toInt()}°${severe.unit} along route",
                        critical = false
                    )
                )
            }
        }
    }

    private fun handleLocation(location: Location) {
        lastLocation = location
        val mph = _state.value.mph
        NavBridge.updateLocation(appContext, location, mph) {
            refreshNavSnapshot()
        }
        val road = RoadInfoBridge.update(appContext, location)
        val nav = NavBridge.snapshot()
        val speedKmh = if (location.hasSpeed()) location.speed * 3.6f else 0f
        val bearing = if (location.hasBearing() && speedKmh >= 4f) location.bearing else _state.value.bearingDeg
        val street = nav.currentStreet.ifBlank { road.roadName }

        tripRepo.onLocationSample(location, street)

        val hazardLabel = RoadInfoBridge.hazardLabel(road.hazardType, road.hazardLimitKmh)
        _state.value = _state.value.copy(
            hasLocation = true,
            lat = location.latitude,
            lon = location.longitude,
            speedKmh = speedKmh,
            bearingDeg = bearing,
            navActive = nav.active,
            destName = nav.destName,
            instruction = nav.instruction,
            currentStreet = street,
            nextStreet = nav.nextStreet,
            maneuverIcon = nav.maneuverIcon,
            distToTurnM = nav.distToTurnM,
            remDistM = nav.remDistM,
            remDurS = nav.remDurS,
            trafficDelayS = nav.trafficDelayS,
            offlineRoute = nav.offline,
            speedLimitKmh = road.speedLimitKmh,
            overspeed = road.overspeed,
            hazardType = road.hazardType,
            hazardLabel = hazardLabel,
            hazardDistM = road.hazardDistanceM
        )

        if (_state.value.speedCameraAlertsEnabled && road.hazardType != RoadInfoBridge.HAZARD_NONE) {
            val now = System.currentTimeMillis()
            if (road.hazardType != lastHazardType || now - lastHazardAt > 25_000L) {
                lastHazardType = road.hazardType
                lastHazardAt = now
                _alerts.tryEmit(
                    CarAlertEvent(
                        id = 3002,
                        title = hazardLabel,
                        subtitle = if (road.hazardDistanceM > 0) "${road.hazardDistanceM.toInt()} m ahead" else "",
                        critical = road.overspeed
                    )
                )
            }
        }

        val now = System.currentTimeMillis()
        if (now - lastWeatherFetchMs > 15 * 60_000L) {
            lastWeatherFetchMs = now
            refreshWeatherNow()
        }
    }

    private fun refreshNavSnapshot() {
        val nav = NavBridge.snapshot()
        _state.value = _state.value.copy(
            navActive = nav.active,
            destName = nav.destName,
            instruction = nav.instruction,
            currentStreet = nav.currentStreet.ifBlank { _state.value.currentStreet },
            nextStreet = nav.nextStreet,
            maneuverIcon = nav.maneuverIcon,
            distToTurnM = nav.distToTurnM,
            remDistM = nav.remDistM,
            remDurS = nav.remDurS,
            trafficDelayS = nav.trafficDelayS,
            offlineRoute = nav.offline
        )
    }
}
