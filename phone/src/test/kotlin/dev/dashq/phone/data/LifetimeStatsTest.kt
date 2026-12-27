package dev.dashq.phone.data

import org.junit.Assert.assertEquals
import org.junit.Test

class LifetimeStatsTest {
    private fun ride(
        startedAt: Long,
        km: Double,
        seconds: Long,
        top: Int,
        eco: Double,
        power: Double,
        batteryStart: Int = 90,
        batteryEnd: Int = 80,
    ) = RideRecord(
        startedAt = startedAt,
        endedAt = startedAt + seconds * 1000,
        distanceKm = km,
        movingSeconds = seconds,
        averageSpeedKmh = 20.0,
        topSpeedKmh = top,
        ecoKm = eco,
        powerKm = power,
        batteryStart = batteryStart,
        batteryEnd = batteryEnd,
    )

    @Test
    fun emptyHistoryGivesZeroes() {
        assertEquals(LifetimeStats(), LifetimeStats.from(emptyList()))
    }

    @Test
    fun aggregatesAllRides() {
        val stats =
            LifetimeStats.from(
                listOf(
                    ride(1000, km = 10.0, seconds = 100, top = 40, eco = 7.0, power = 3.0),
                    ride(2000, km = 5.0, seconds = 50, top = 55, eco = 4.0, power = 1.0),
                ),
            )

        assertEquals(2, stats.rides)
        assertEquals(15.0, stats.totalKm, 0.001)
        assertEquals(150L, stats.movingSeconds)
        assertEquals(55, stats.topSpeedKmh)
        assertEquals(11.0, stats.ecoKm, 0.001)
        assertEquals(4.0, stats.powerKm, 0.001)
    }

    @Test
    fun averageKmPerPercentUsesBatteryDrop() {
        val stats =
            LifetimeStats.from(
                listOf(
                    ride(1000, km = 8.0, seconds = 100, top = 40, eco = 5.0, power = 3.0, batteryStart = 90, batteryEnd = 80),
                    ride(2000, km = 12.0, seconds = 100, top = 40, eco = 8.0, power = 4.0, batteryStart = 80, batteryEnd = 60),
                ),
            )

        // 20 km over 30 percentage points
        assertEquals(20.0 / 30.0, stats.averageKmPerPercent, 0.001)
    }

    @Test
    fun unknownBatteryIsIgnoredForAverage() {
        val stats =
            LifetimeStats.from(
                listOf(
                    ride(1000, km = 10.0, seconds = 100, top = 40, eco = 5.0, power = 5.0, batteryStart = -1, batteryEnd = -1),
                ),
            )

        assertEquals(0.0, stats.averageKmPerPercent, 0.001)
        assertEquals(10.0, stats.totalKm, 0.001)
    }

    @Test
    fun mixedKnownAndUnknownBatteryUsesOnlyKnownDrop() {
        val stats =
            LifetimeStats.from(
                listOf(
                    ride(1000, km = 10.0, seconds = 100, top = 40, eco = 5.0, power = 5.0, batteryStart = -1, batteryEnd = -1),
                    ride(2000, km = 8.0, seconds = 100, top = 40, eco = 5.0, power = 3.0, batteryStart = 90, batteryEnd = 80),
                ),
            )

        // total km / known battery drop only
        assertEquals(18.0 / 10.0, stats.averageKmPerPercent, 0.001)
        assertEquals(18.0, stats.totalKm, 0.001)
    }
}
