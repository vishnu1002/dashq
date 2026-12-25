package dev.dashq.phone.ui

import dev.dashq.phone.data.RideRecord
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale

class RideHistoryFormatTest {

    private val utc = ZoneOffset.UTC
    private val us = Locale.US
    private val now = Instant.parse("2026-12-23T18:00:00Z").toEpochMilli()

    private fun ride(startedAt: String) = RideRecord(
        startedAt = Instant.parse(startedAt).toEpochMilli(),
        endedAt = Instant.parse(startedAt).toEpochMilli() + 60_000,
        distanceKm = 1.0,
        movingSeconds = 60,
        averageSpeedKmh = 10.0,
        topSpeedKmh = 20,
        ecoKm = 1.0,
        powerKm = 0.0,
        batteryStart = 80,
        batteryEnd = 79,
    )

    @Test
    fun groupsByLocalDateNewestFirst() {
        val today = ride("2026-12-23T17:00:00Z")
        val yesterday = ride("2026-12-22T12:00:00Z")
        val monday = ride("2026-12-21T08:00:00Z")

        val groups =
            groupRidesByDay(
                rides = listOf(yesterday, monday, today),
                nowMillis = now,
                zone = utc,
                locale = us,
            )

        assertEquals(listOf("23 Dec 2026", "22 Dec 2026", "21 Dec 2026"), groups.map { it.dateLabel })
        assertEquals(listOf("Today, Wednesday", "Tuesday", "Monday"), groups.map { it.heading })
        assertEquals(listOf(today), groups[0].rides)
    }

    @Test
    fun sortsRidesInsideADayNewestFirst() {
        val early = ride("2026-12-23T08:00:00Z")
        val late = ride("2026-12-23T17:00:00Z")

        val groups =
            groupRidesByDay(
                rides = listOf(early, late),
                nowMillis = now,
                zone = utc,
                locale = us,
            )

        assertEquals(listOf(late, early), groups.single().rides)
        assertEquals("Today, Wednesday", groups.single().heading)
        assertEquals("23 Dec 2026", groups.single().dateLabel)
    }

    @Test
    fun formatsClockDateAndDuration() {
        assertEquals("6:41 PM", formatClockTime(Instant.parse("2026-12-23T18:41:00Z").toEpochMilli(), utc, us))
        assertEquals("23 Dec 2026", formatRideDate(Instant.parse("2026-12-23T18:41:00Z").toEpochMilli(), utc, us))
        assertEquals("45m 50s", formatDuration(2750))
        assertEquals("0m 00s", formatDuration(-5))
    }

    @Test
    fun elapsedUsesWallClockRideDuration() {
        val ride = ride("2026-12-23T17:00:00Z")
        assertEquals(60L, rideElapsedSeconds(ride))
    }
}
