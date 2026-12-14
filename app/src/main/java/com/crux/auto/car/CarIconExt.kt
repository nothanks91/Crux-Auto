package com.crux.auto.car

import android.content.Context
import android.text.SpannableString
import android.text.Spanned
import androidx.annotation.DrawableRes
import androidx.car.app.CarContext
import androidx.car.app.model.CarIcon
import androidx.car.app.model.Distance
import androidx.car.app.model.DistanceSpan
import androidx.car.app.navigation.model.Maneuver
import androidx.core.graphics.drawable.IconCompat
import kotlin.math.roundToInt

fun carIcon(carContext: CarContext, @DrawableRes resId: Int): CarIcon {
    return CarIcon.Builder(IconCompat.createWithResource(carContext, resId)).build()
}

fun toCarDistance(meters: Double, mph: Boolean): Distance {
    val safeM = meters.coerceAtLeast(0.0)
    return if (mph) {
        val feet = safeM * 3.28084
        if (feet >= 1000.0) {
            val miles = safeM / 1609.344
            Distance.create(miles, Distance.UNIT_MILES)
        } else {
            Distance.create(feet, Distance.UNIT_FEET)
        }
    } else {
        if (safeM >= 1000.0) {
            Distance.create(safeM / 1000.0, Distance.UNIT_KILOMETERS)
        } else {
            Distance.create(safeM.roundToInt().toDouble(), Distance.UNIT_METERS)
        }
    }
}

fun distanceSpannable(text: String, meters: Double, mph: Boolean): SpannableString {
    val s = SpannableString("  · $text")
    s.setSpan(DistanceSpan.create(toCarDistance(meters, mph)), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    return s
}

/**
 * Maps Crux Nav.Step.icon (0..9) to Car App Library Maneuver.TYPE_*.
 * 0=straight, 1=slight right, 2=right, 3=sharp right, 4=u-turn,
 * 5=sharp left, 6=left, 7=slight left, 8=roundabout, 9=destination
 */
fun toCarManeuver(carContext: CarContext, icon: Int): Maneuver {
    val type = when (icon) {
        1 -> Maneuver.TYPE_TURN_SLIGHT_RIGHT
        2 -> Maneuver.TYPE_TURN_NORMAL_RIGHT
        3 -> Maneuver.TYPE_TURN_SHARP_RIGHT
        4 -> Maneuver.TYPE_U_TURN_LEFT
        5 -> Maneuver.TYPE_TURN_SHARP_LEFT
        6 -> Maneuver.TYPE_TURN_NORMAL_LEFT
        7 -> Maneuver.TYPE_TURN_SLIGHT_LEFT
        8 -> Maneuver.TYPE_ROUNDABOUT_ENTER_AND_EXIT_CW
        9 -> Maneuver.TYPE_DESTINATION
        else -> Maneuver.TYPE_STRAIGHT
    }
    return Maneuver.Builder(type).build()
}

fun formatDurationShort(seconds: Double): String {
    val totalMin = (seconds / 60.0).roundToInt().coerceAtLeast(1)
    val h = totalMin / 60
    val m = totalMin % 60
    return if (h > 0) "${h}h ${m}m" else "$m min"
}

fun formatDistanceShort(meters: Double, mph: Boolean): String {
    return if (mph) {
        val mi = meters / 1609.344
        if (mi >= 0.2) String.format("%.1f mi", mi) else "${(meters * 3.28084).roundToInt()} ft"
    } else {
        if (meters >= 1000.0) String.format("%.1f km", meters / 1000.0) else "${meters.roundToInt()} m"
    }
}
