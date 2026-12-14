package com.crux.core;

import org.junit.Test;

import java.util.Calendar;
import java.util.GregorianCalendar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class CoreEnginesTest {

    @Test
    public void prayerTimesAreValidAndStrictlyOrdered() {
        Calendar cal = new GregorianCalendar(2026, Calendar.MARCH, 15);
        Prayer.DayTimes dt = Prayer.compute(31.5204, 74.3587, 5.0, cal, 4, true);
        assertTrue(dt.valid);
        for (int i = 0; i < 5; i++) {
            assertTrue("Expected prayer[" + i + "] < prayer[" + (i + 1) + "]", dt.mins[i] < dt.mins[i + 1]);
        }
        double qibla = Prayer.qiblaBearingDeg(31.5204, 74.3587);
        assertTrue("Qibla bearing from Lahore should be southwest (~260 deg), got " + qibla, qibla > 240.0 && qibla < 280.0);
    }

    @Test
    public void dtcSystemClassificationMatchesSaeJ2012() {
        String misfire = DtcInfo.system("P0300");
        assertTrue(misfire.toLowerCase().contains("ignition") || misfire.toLowerCase().contains("misfire"));

        String chassis = DtcInfo.system("C0035");
        assertTrue(chassis.toLowerCase().contains("chassis"));
    }

    @Test
    public void adasCalibrationFocalLengthComputesExpectedValue() {
        AdasTypes.Calibration cal = new AdasTypes.Calibration(0.44f, 0.86f, 0.50f, 90);
        float focal = cal.focalPx(640);
        assertEquals(320.0f, focal, 1.0f);
    }
}
