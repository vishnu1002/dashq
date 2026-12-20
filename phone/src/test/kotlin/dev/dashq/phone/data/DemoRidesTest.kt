package dev.dashq.phone.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DemoRidesTest {

    private val now = 1_800_000_000_000L
    private val rides = sampleRides(now)

    @Test
    fun hasEnoughRides() {
        assertEquals(8, rides.size)
    }

    @Test
    fun isSortedOldestFirst() {
        assertEquals(rides.sortedBy { it.startedAt }, rides)
    }

    @Test
    fun everyRideIsInThePast() {
        assertTrue(rides.all { it.startedAt < now })
        assertTrue(rides.all { it.endedAt > it.startedAt })
    }

    @Test
    fun valuesArePlausible() {
        rides.forEach { ride ->
            assertTrue(ride.distanceKm > 0)
            assertTrue(ride.averageSpeedKmh > 0)
            assertTrue(ride.topSpeedKmh >= ride.averageSpeedKmh)
            assertTrue(ride.ecoKm + ride.powerKm <= ride.distanceKm + 0.01)
            assertTrue(ride.batteryStart >= ride.batteryEnd)
        }
    }

    @Test
    fun startTimesAreUnique() {
        assertEquals(rides.size, rides.map { it.startedAt }.distinct().size)
    }
}
