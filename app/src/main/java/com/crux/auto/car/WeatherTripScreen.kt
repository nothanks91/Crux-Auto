package com.crux.auto.car

import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.Header
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.lifecycle.lifecycleScope
import com.crux.auto.AppContainer
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

class WeatherTripScreen(
    carContext: CarContext,
    private val container: AppContainer
) : Screen(carContext) {

    init {
        container.locationNavRepository.refreshWeatherNow()
        lifecycleScope.launch {
            container.locationNavRepository.state.collect { invalidate() }
        }
        lifecycleScope.launch {
            container.tripAndParkingRepository.activeTrip.collect { invalidate() }
        }
    }

    override fun onGetTemplate(): Template {
        val nav = container.locationNavRepository.state.value
        val trip = container.tripAndParkingRepository.activeTrip.value
        val parked = container.tripAndParkingRepository.parkedCar.value

        val listBuilder = ItemList.Builder()

        // 1. Current weather
        val w = nav.currentWeather
        if (w != null) {
            val city = w.city.ifBlank { "Current Location" }
            val extra = buildString {
                append(w.description)
                if (!w.wind.isNaN()) append(" · Wind ${w.wind.roundToInt()} ${w.windUnit}")
                if (w.humidity >= 0) append(" · ${w.humidity}%")
            }
            listBuilder.addItem(
                Row.Builder()
                    .setTitle("$city: ${w.temp.roundToInt()}°${w.unit}")
                    .addText(extra)
                    .build()
            )
        } else {
            listBuilder.addItem(
                Row.Builder()
                    .setTitle("Weather: Fetching forecast...")
                    .addText("Open-Meteo live conditions")
                    .build()
            )
        }

        // 2. Along-route weather (up to 2 advisories)
        nav.routeWeather.take(2).forEach { pt ->
            val flag = if (pt.severe) "⚠ " else ""
            listBuilder.addItem(
                Row.Builder()
                    .setTitle("${flag}Route ${pt.progressPct}% (${pt.label}): ${pt.temp.roundToInt()}°${pt.unit}")
                    .addText(pt.description)
                    .build()
            )
        }

        // 3. Active Trip Telemetry
        val mins = (trip.durationSec / 60L).coerceAtLeast(0L)
        listBuilder.addItem(
            Row.Builder()
                .setTitle("Current Trip: ${String.format(Locale.US, "%.1f", trip.distanceKm)} km · $mins min")
                .addText("Eco Score ${trip.ecoScore}/100 · Max ${trip.maxSpeedKmh.roundToInt()} km/h · Harsh ${trip.harshEvents}")
                .build()
        )

        // 4. Parked Car Location
        if (parked != null) {
            val tf = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(parked.savedAtMs))
            listBuilder.addItem(
                Row.Builder()
                    .setTitle("Last Parked: ${parked.streetName.ifBlank { "Saved GPS Pin" }}")
                    .addText("Saved at $tf")
                    .build()
            )
        }

        val strip = ActionStrip.Builder()
            .addAction(
                Action.Builder()
                    .setTitle("Save Park")
                    .setOnClickListener {
                        container.tripAndParkingRepository.saveParkedCar(nav.lat, nav.lon, nav.currentStreet)
                        CarToast.makeText(carContext, "Parked location saved", CarToast.LENGTH_SHORT).show()
                        invalidate()
                    }
                    .build()
            )
            .build()

        return ListTemplate.Builder()
            .setHeader(
                Header.Builder()
                    .setTitle("Weather & Trip")
                    .setStartHeaderAction(Action.BACK)
                    .build()
            )
            .setActionStrip(strip)
            .setSingleList(listBuilder.build())
            .build()
    }
}
