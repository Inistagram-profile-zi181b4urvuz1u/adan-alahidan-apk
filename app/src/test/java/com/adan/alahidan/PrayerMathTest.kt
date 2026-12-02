package com.adan.alahidan
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
class PrayerMathTest {
    @Test fun qiblaCasablanca() { assertEquals(93.7, PrayerMath.qibla(33.5731,-7.5898), 1.0) }
    @Test fun circularFilterCrossesNorth() {
        val x=PrayerMath.smoothAngle(359.0,1.0,0.5)
        assertTrue(x<0.01 || x>359.99)
    }
    @Test fun fallbackIsOrderedAcrossMoroccoAndSeasons() {
        for (lat in listOf(23.6848,33.5731,35.7595)) for (month in 1..12) {
            val t=PrayerMath.offline(LocalDate.of(2026,month,15),lat,-7.5898)
            assertEquals(6,t.size)
            assertTrue(t.all { it.matches(Regex("\\d{2}:\\d{2}")) })
            assertEquals(t.sorted(),t)
        }
    }
    @Test fun fallbackVariesByDate() {
        assertNotEquals(PrayerMath.offline(LocalDate.of(2026,1,1),33.57,-7.59),PrayerMath.offline(LocalDate.of(2026,7,1),33.57,-7.59))
    }
}
