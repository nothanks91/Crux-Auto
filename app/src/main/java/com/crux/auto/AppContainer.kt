package com.crux.auto

import android.content.Context
import com.crux.auto.data.AdasRepository
import com.crux.auto.data.FaithRepository
import com.crux.auto.data.LocationNavRepository
import com.crux.auto.data.TelemetryRepository
import com.crux.auto.data.TripAndParkingRepository

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val tripAndParkingRepository = TripAndParkingRepository(appContext)
    val telemetryRepository = TelemetryRepository(appContext)
    val locationNavRepository = LocationNavRepository(appContext, tripAndParkingRepository)
    val faithRepository = FaithRepository(appContext)
    val adasRepository = AdasRepository(appContext)
}
