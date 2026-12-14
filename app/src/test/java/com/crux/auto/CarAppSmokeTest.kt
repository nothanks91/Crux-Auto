package com.crux.auto

import com.crux.auto.data.FaithRepository
import com.crux.auto.data.TripAndParkingRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CarAppSmokeTest {

    @Test
    fun ecoScorePenalizesHarshEventsAndSpeeding() {
        val cleanScore = TripAndParkingRepository.calculateEcoScore(
            distanceKm = 18.5,
            maxSpeedKmh = 95f,
            harshEvents = 0
        )
        val roughScore = TripAndParkingRepository.calculateEcoScore(
            distanceKm = 18.5,
            maxSpeedKmh = 140f,
            harshEvents = 4
        )
        assertEquals(100, cleanScore)
        assertTrue(roughScore < cleanScore)
        assertTrue(roughScore >= 15)
    }

    @Test
    fun routePrayerWarningTriggersOnlyWhenEtaExceedsPrayerWindow() {
        val warn = FaithRepository.computeRoutePrayerWarning(
            activeEtaSec = 2400.0,
            secondsUntilNextPrayer = 1500,
            nextPrayerTitle = "Maghrib"
        )
        assertNotNull(warn)
        assertTrue(warn!!.contains("Maghrib"))

        val noWarn = FaithRepository.computeRoutePrayerWarning(
            activeEtaSec = 900.0,
            secondsUntilNextPrayer = 1800,
            nextPrayerTitle = "Maghrib"
        )
        assertNull(noWarn)
    }

    @Test
    fun powerBuildFlagIsTrueForPowerFlavor() {
        assertTrue(BuildConfig.IS_POWER_BUILD)
    }
}
