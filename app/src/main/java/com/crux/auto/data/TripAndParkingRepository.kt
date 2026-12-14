package com.crux.auto.data

import android.content.Context
import android.location.Location
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

data class ActiveTripState(
    val active: Boolean = false,
    val startedAtMs: Long = 0L,
    val distanceKm: Double = 0.0,
    val durationSec: Long = 0L,
    val maxSpeedKmh: Float = 0f,
    val harshEvents: Int = 0,
    val ecoScore: Int = 100
) {
    val avgSpeedKmh: Float
        get() = if (durationSec > 0L) ((distanceKm / (durationSec / 3600.0)).toFloat()) else 0f
}

data class TripRecord(
    val id: String,
    val startedAtMs: Long,
    val endedAtMs: Long,
    val distanceKm: Double,
    val durationSec: Long,
    val avgSpeedKmh: Float,
    val maxSpeedKmh: Float,
    val harshEvents: Int,
    val ecoScore: Int
)

data class ParkedCarRecord(
    val lat: Double,
    val lon: Double,
    val savedAtMs: Long,
    val streetName: String = "",
    val meterExpiresAtMs: Long = 0L
)

class TripAndParkingRepository(private val appContext: Context) {

    private val prefs = appContext.getSharedPreferences("crux_auto", Context.MODE_PRIVATE)
    private val tripsFile = File(appContext.filesDir, "trips.json")

    private val _activeTrip = MutableStateFlow(ActiveTripState())
    val activeTrip: StateFlow<ActiveTripState> = _activeTrip.asStateFlow()

    private val _tripHistory = MutableStateFlow<List<TripRecord>>(loadTrips())
    val tripHistory: StateFlow<List<TripRecord>> = _tripHistory.asStateFlow()

    private val _parkedCar = MutableStateFlow(loadParkedCar())
    val parkedCar: StateFlow<ParkedCarRecord?> = _parkedCar.asStateFlow()

    private var lastLat = Double.NaN
    private var lastLon = Double.NaN
    private var lastSpeedKmh = 0f
    private var lastSampleMs = 0L
    private var lastStreet = ""

    fun onCarSessionStarted() {
        val cur = _activeTrip.value
        if (!cur.active) {
            _activeTrip.value = ActiveTripState(
                active = true,
                startedAtMs = System.currentTimeMillis()
            )
            lastLat = Double.NaN
            lastLon = Double.NaN
            lastSampleMs = System.currentTimeMillis()
        }
    }

    fun onCarSessionEnded(lastLocation: Location?, streetName: String) {
        if (lastLocation != null) {
            saveParkedCar(lastLocation.latitude, lastLocation.longitude, streetName)
        }
        finishActiveTrip()
    }

    fun startOrResetManualTrip() {
        _activeTrip.value = ActiveTripState(
            active = true,
            startedAtMs = System.currentTimeMillis()
        )
        lastLat = Double.NaN
        lastLon = Double.NaN
        lastSampleMs = System.currentTimeMillis()
    }

    fun finishActiveTrip() {
        val cur = _activeTrip.value
        if (!cur.active) return
        val now = System.currentTimeMillis()
        val dur = max(1L, (now - cur.startedAtMs) / 1000L)
        if (cur.distanceKm >= 0.05 || dur >= 30L) {
            val rec = TripRecord(
                id = now.toString(),
                startedAtMs = cur.startedAtMs,
                endedAtMs = now,
                distanceKm = cur.distanceKm,
                durationSec = dur,
                avgSpeedKmh = if (dur > 0) (cur.distanceKm / (dur / 3600.0)).toFloat() else 0f,
                maxSpeedKmh = cur.maxSpeedKmh,
                harshEvents = cur.harshEvents,
                ecoScore = cur.ecoScore
            )
            val updated = listOf(rec) + _tripHistory.value.take(99)
            _tripHistory.value = updated
            persistTrips(updated)
        }
        _activeTrip.value = ActiveTripState()
    }

    fun onLocationSample(loc: Location, streetName: String) {
        if (streetName.isNotBlank()) lastStreet = streetName
        val cur = _activeTrip.value
        if (!cur.active) return

        val now = System.currentTimeMillis()
        val speedKmh = if (loc.hasSpeed()) max(0f, loc.speed * 3.6f) else 0f
        var addKm = 0.0
        if (!lastLat.isNaN() && !lastLon.isNaN()) {
            val res = FloatArray(1)
            Location.distanceBetween(lastLat, lastLon, loc.latitude, loc.longitude, res)
            val dM = res[0]
            if (dM in 2.0f..2500.0f) {
                addKm = dM / 1000.0
            }
        }
        var harshDelta = 0
        if (lastSampleMs > 0L) {
            val dtSec = max(0.2f, (now - lastSampleMs) / 1000f)
            val accelKmhPerSec = (speedKmh - lastSpeedKmh) / dtSec
            if (dtSec <= 5f && (accelKmhPerSec <= -11.5f || accelKmhPerSec >= 12.5f)) {
                harshDelta = 1
            }
        }
        lastLat = loc.latitude
        lastLon = loc.longitude
        lastSpeedKmh = speedKmh
        lastSampleMs = now

        val newHarsh = cur.harshEvents + harshDelta
        val newScore = calculateEcoScore(cur.distanceKm + addKm, max(cur.maxSpeedKmh, speedKmh), newHarsh)
        _activeTrip.value = cur.copy(
            distanceKm = cur.distanceKm + addKm,
            durationSec = max(0L, (now - cur.startedAtMs) / 1000L),
            maxSpeedKmh = max(cur.maxSpeedKmh, speedKmh),
            harshEvents = newHarsh,
            ecoScore = newScore
        )
    }

    fun saveParkedCar(lat: Double, lon: Double, streetName: String = lastStreet) {
        val rec = ParkedCarRecord(
            lat = lat,
            lon = lon,
            savedAtMs = System.currentTimeMillis(),
            streetName = streetName,
            meterExpiresAtMs = 0L
        )
        _parkedCar.value = rec
        persistParkedCar(rec)
    }

    fun setParkingMeterMinutes(minutes: Int) {
        val cur = _parkedCar.value ?: return
        val updated = cur.copy(
            meterExpiresAtMs = if (minutes > 0) System.currentTimeMillis() + minutes * 60_000L else 0L
        )
        _parkedCar.value = updated
        persistParkedCar(updated)
    }

    fun clearParkedCar() {
        _parkedCar.value = null
        prefs.edit()
            .remove("park_lat")
            .remove("park_lon")
            .remove("park_at")
            .remove("park_street")
            .remove("park_meter")
            .apply()
    }

    fun buildTripsCsv(records: List<TripRecord> = _tripHistory.value): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        val sb = StringBuilder()
        sb.append("Start,End,Distance_km,Duration_min,Avg_kmh,Max_kmh,Harsh_Events,Eco_Score\n")
        for (t in records) {
            sb.append(fmt.format(Date(t.startedAtMs))).append(',')
                .append(fmt.format(Date(t.endedAtMs))).append(',')
                .append(String.format(Locale.US, "%.2f", t.distanceKm)).append(',')
                .append(String.format(Locale.US, "%.1f", t.durationSec / 60.0)).append(',')
                .append(String.format(Locale.US, "%.1f", t.avgSpeedKmh)).append(',')
                .append(String.format(Locale.US, "%.1f", t.maxSpeedKmh)).append(',')
                .append(t.harshEvents).append(',')
                .append(t.ecoScore).append('\n')
        }
        return sb.toString()
    }

    fun exportCsvFile(): File {
        val dir = File(appContext.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "crux_auto_trips.csv")
        file.writeText(buildTripsCsv())
        return file
    }

    private fun persistTrips(list: List<TripRecord>) {
        try {
            val arr = JSONArray()
            for (t in list) {
                arr.put(JSONObject().apply {
                    put("id", t.id)
                    put("s", t.startedAtMs)
                    put("e", t.endedAtMs)
                    put("d", t.distanceKm)
                    put("dur", t.durationSec)
                    put("avg", t.avgSpeedKmh.toDouble())
                    put("max", t.maxSpeedKmh.toDouble())
                    put("h", t.harshEvents)
                    put("eco", t.ecoScore)
                })
            }
            tripsFile.writeText(arr.toString())
        } catch (_: Throwable) { }
    }

    private fun loadTrips(): List<TripRecord> {
        if (!tripsFile.isFile) return emptyList()
        return try {
            val arr = JSONArray(tripsFile.readText())
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        TripRecord(
                            id = o.optString("id", i.toString()),
                            startedAtMs = o.optLong("s"),
                            endedAtMs = o.optLong("e"),
                            distanceKm = o.optDouble("d"),
                            durationSec = o.optLong("dur"),
                            avgSpeedKmh = o.optDouble("avg").toFloat(),
                            maxSpeedKmh = o.optDouble("max").toFloat(),
                            harshEvents = o.optInt("h"),
                            ecoScore = o.optInt("eco", 100)
                        )
                    )
                }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun persistParkedCar(rec: ParkedCarRecord) {
        prefs.edit()
            .putLong("park_lat", java.lang.Double.doubleToRawLongBits(rec.lat))
            .putLong("park_lon", java.lang.Double.doubleToRawLongBits(rec.lon))
            .putLong("park_at", rec.savedAtMs)
            .putString("park_street", rec.streetName)
            .putLong("park_meter", rec.meterExpiresAtMs)
            .apply()
    }

    private fun loadParkedCar(): ParkedCarRecord? {
        if (!prefs.contains("park_lat") || !prefs.contains("park_lon")) return null
        return ParkedCarRecord(
            lat = java.lang.Double.longBitsToDouble(prefs.getLong("park_lat", 0L)),
            lon = java.lang.Double.longBitsToDouble(prefs.getLong("park_lon", 0L)),
            savedAtMs = prefs.getLong("park_at", 0L),
            streetName = prefs.getString("park_street", "") ?: "",
            meterExpiresAtMs = prefs.getLong("park_meter", 0L)
        )
    }

    companion object {
        fun calculateEcoScore(distanceKm: Double, maxSpeedKmh: Float, harshEvents: Int): Int {
            var score = 100 - harshEvents * 7
            if (maxSpeedKmh > 130f) score -= 10
            else if (maxSpeedKmh > 115f) score -= 4
            if (distanceKm > 5.0 && harshEvents == 0) score += 2
            return min(100, max(15, score))
        }
    }
}
