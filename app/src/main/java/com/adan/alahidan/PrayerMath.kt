package com.adan.alahidan

import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.*

/** Offline solar approximation: 19° Fajr / 17° Isha, standard Asr (shadow factor 1).
 * Not an official Habous timetable. Historical/legal timezone comes from tzdb. */
object PrayerMath {
    private fun sinD(x: Double) = sin(Math.toRadians(x))
    private fun cosD(x: Double) = cos(Math.toRadians(x))
    private fun tanD(x: Double) = tan(Math.toRadians(x))
    fun normalize(x: Double) = ((x % 360) + 360) % 360
    fun smoothAngle(old: Double, new: Double, alpha: Double = 0.15): Double =
        normalize(old + (((new - old + 540) % 360) - 180) * alpha)
    fun qibla(lat: Double, lon: Double): Double {
        val d = Math.toRadians(39.826206 - lon)
        val a = Math.toRadians(lat)
        val k = Math.toRadians(21.422487)
        return normalize(Math.toDegrees(atan2(sin(d), cos(a) * tan(k) - sin(a) * cos(d))))
    }
    fun offline(date: LocalDate, lat: Double, lon: Double): List<String> {
        val jd = date.toEpochDay() + 2440587.5
        val d = jd - 2451545.0
        val g = normalize(357.529 + 0.98560028 * d)
        val q = normalize(280.459 + 0.98564736 * d)
        val l = normalize(q + 1.915 * sinD(g) + 0.020 * sinD(2 * g))
        val e = 23.439 - 0.00000036 * d
        val ra = normalize(Math.toDegrees(atan2(cosD(e) * sinD(l), cosD(l)))) / 15
        var eq = q / 15 - ra
        if (eq > 12) eq -= 24
        if (eq < -12) eq += 24
        val dec = Math.toDegrees(asin(sinD(e) * sinD(l)))
        val offset = date.atTime(12, 0).atZone(ZoneId.of("Africa/Casablanca")).offset.totalSeconds / 3600.0
        val noon = 12 + offset - lon / 15 - eq
        fun hours(altitude: Double): Double {
            val c = (sinD(altitude) - sinD(lat) * sinD(dec)) / (cosD(lat) * cosD(dec))
            return Math.toDegrees(acos(c.coerceIn(-1.0, 1.0))) / 15
        }
        val asrAlt = Math.toDegrees(atan(1.0 / (1.0 + tanD(abs(lat - dec)))))
        fun fmt(h: Double): String {
            val mins = ((h * 60).roundToInt() % 1440 + 1440) % 1440
            return String.format(java.util.Locale.US, "%02d:%02d", mins / 60, mins % 60)
        }
        return listOf(noon - hours(-19.0), noon - hours(-0.833), noon,
            noon + hours(asrAlt), noon + hours(-0.833), noon + hours(-17.0)).map(::fmt)
    }
}
