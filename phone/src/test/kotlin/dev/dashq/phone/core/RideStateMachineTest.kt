package dev.dashq.phone.core

import dev.dashq.phone.data.SpeedSample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RideStateMachineTest {

    private val machine = RideStateMachine(pauseTimeoutMs = 15 * 60 * 1000L)

    private fun frame(
        second: Int,
        speed: Int,
        odo: Double,
        mode: String = "ECO",
        ignition: Boolean = true,
    ): RideSnapshot = machine.onFrame(speed, odo, mode, ignition, second * 1000L)

    @Test
    fun doesNotStartWhenParked() {
        val ride = frame(0, 0, 100.0)
        assertFalse(ride.active)
    }

    @Test
    fun startsWhenIgnitionOnAndMoving() {
        val ride = frame(0, 5, 100.0)
        assertTrue(ride.active)
        assertEquals(0L, ride.movingSeconds)
    }

    @Test
    fun accumulatesDistanceAndMovingTime() {
        frame(0, 0, 100.0)
        frame(1, 10, 100.1)
        frame(2, 10, 100.2)
        val ride = frame(3, 10, 100.3)

        assertEquals(0.2, ride.distanceKm, 0.001)
        assertEquals(2L, ride.movingSeconds)
        assertEquals(2L, ride.elapsedSeconds)
    }

    @Test
    fun averageSpeedIsDistanceOverMovingTime() {
        frame(0, 0, 0.0)
        frame(1, 20, 0.0)
        frame(2, 20, 0.01) // 1 s moving, 10 m
        val ride = frame(3, 20, 0.02) // 2 s moving, 20 m

        // 0.02 km in 2 s -> 36 km/h
        assertEquals(36.0, ride.averageSpeedKmh, 0.5)
    }

    @Test
    fun averageSpeedIgnoresStoppedTime() {
        frame(0, 0, 0.0)
        frame(1, 10, 0.0)
        frame(2, 0, 0.0) // stopped for 8 seconds
        frame(10, 10, 0.01)
        val ride = frame(11, 10, 0.02)

        // 0.02 km over 3 moving seconds -> 24 km/h, not distance over 11 s.
        assertEquals(24.0, ride.averageSpeedKmh, 0.5)
    }

    @Test
    fun tracksTopSpeed() {
        frame(0, 0, 0.0)
        frame(1, 30, 0.1)
        frame(2, 45, 0.2)
        val ride = frame(3, 20, 0.3)
        assertEquals(45, ride.topSpeedKmh)
    }

    @Test
    fun splitsEcoAndPower() {
        frame(0, 0, 0.0)
        frame(1, 10, 0.0, "ECO")
        frame(2, 10, 0.1, "ECO")
        frame(3, 10, 0.1, "POWER")
        val ride = frame(4, 10, 0.3, "POWER")

        assertEquals(0.1, ride.ecoKm, 0.001)
        assertEquals(0.2, ride.powerKm, 0.001)
        assertEquals(1L, ride.ecoSeconds)
        assertEquals(2L, ride.powerSeconds)
    }

    @Test
    fun pausesForIgnitionOffAndResumes() {
        frame(0, 0, 0.0)
        frame(1, 10, 0.1)
        val paused = frame(2, 0, 0.1, "ECO", false)
        assertTrue(paused.paused)
        assertTrue(paused.active)

        frame(3, 0, 0.1, "ECO", false)
        val resumed = frame(4, 10, 0.2)
        assertFalse(resumed.paused)
        assertTrue(resumed.active)
    }

    @Test
    fun doesNotAddDistanceWhilePaused() {
        frame(0, 0, 0.0)
        frame(1, 10, 0.1)
        frame(2, 10, 0.2)
        frame(3, 0, 0.2, "ECO", false)
        val ride = frame(4, 0, 0.5, "ECO", false)
        assertEquals(0.1, ride.distanceKm, 0.001)
    }

    @Test
    fun endsAfterPauseTimeout() {
        frame(0, 0, 0.0)
        frame(1, 10, 0.1)
        frame(2, 0, 0.1, "ECO", false)

        val before = frame(900, 0, 0.1, "ECO", false)
        assertTrue(before.active)

        val after = frame(1000, 0, 0.1, "ECO", false)
        assertFalse(after.active)
        assertFalse(after.paused)
    }

    @Test
    fun ignitionBackWithinTimeoutResumes() {
        frame(0, 0, 0.0)
        frame(1, 10, 0.1)
        frame(2, 0, 0.1, "ECO", false)
        frame(300, 0, 0.1, "ECO", false)
        val ride = frame(301, 10, 0.2)
        assertTrue(ride.active)
        assertFalse(ride.paused)
    }

    @Test
    fun odometerJumpBackwardsIsIgnored() {
        frame(0, 0, 100.0)
        frame(1, 10, 100.1)
        frame(2, 10, 100.2)
        val ride = frame(3, 10, 50.0)
        assertEquals(0.1, ride.distanceKm, 0.001)
    }

    @Test
    fun best0to30() {
        frame(0, 0, 0.0)
        frame(1, 10, 0.0)
        frame(2, 20, 0.0)
        val ride = frame(3, 30, 0.0)
        assertEquals(3.0, ride.best0to30Seconds!!, 0.001)
        assertNull(ride.best0to60Seconds)
    }

    @Test
    fun best0to60() {
        frame(0, 0, 0.0)
        for (s in 1..5) frame(s, s * 10, 0.0)
        val ride = frame(7, 60, 0.0)
        assertEquals(7.0, ride.best0to60Seconds!!, 0.001)
    }

    @Test
    fun snapshotCarriesTimestamps() {
        val ride = frame(5, 10, 0.0)
        assertEquals(5000L, ride.startedAtMs)
        assertEquals(5000L, ride.lastTimestampMs)
    }

    @Test
    fun elapsedTimeIncludesStops() {
        frame(0, 0, 0.0)
        frame(1, 10, 0.0)
        frame(6, 10, 0.0)
        val ride = frame(11, 10, 0.0)
        assertEquals(10L, ride.elapsedSeconds)
    }

    @Test
    fun averageIsZeroWithoutMovement() {
        frame(0, 0, 0.0)
        val ride = frame(1, 0, 0.0)
        assertEquals(0.0, ride.averageSpeedKmh, 0.001)
    }

    @Test
    fun longGapIsClamped() {
        frame(0, 0, 0.0)
        frame(1, 10, 0.0)
        val ride = frame(11, 10, 0.0)
        assertEquals(2L, ride.movingSeconds)
    }

    @Test
    fun secondRideResetsBestTimes() {
        frame(0, 0, 0.0)
        frame(1, 10, 0.0)
        frame(2, 20, 0.0)
        val first = frame(3, 30, 0.0)
        assertEquals(3.0, first.best0to30Seconds!!, 0.001)

        frame(4, 0, 0.0, ignition = false)
        frame(1000, 0, 0.0, ignition = false) // ends after the pause timeout

        frame(1001, 0, 0.0)
        val second = frame(1002, 10, 0.0)
        assertNull(second.best0to30Seconds)
    }

    @Test
    fun newRideResetsTotals() {
        frame(0, 0, 0.0)
        frame(1, 10, 0.1)
        frame(2, 0, 0.1, "ECO", false)
        frame(1000, 0, 0.1, "ECO", false) // ends

        val ride = frame(1001, 10, 200.0)
        assertTrue(ride.active)
        assertEquals(0.0, ride.distanceKm, 0.001)
        assertEquals(0L, ride.movingSeconds)
    }

    @Test
    fun recordsSpeedSamplesEveryFiveSeconds() {
        val start = frame(0, 10, 0.0)
        assertEquals(listOf(SpeedSample(0, 10)), start.speedSamples)

        frame(1, 20, 0.0)
        frame(4, 25, 0.0)
        val beforeDue = frame(4, 25, 0.0)
        assertEquals(listOf(SpeedSample(0, 10)), beforeDue.speedSamples)

        val due = frame(5, 30, 0.0)
        assertEquals(listOf(SpeedSample(0, 10), SpeedSample(5, 30)), due.speedSamples)
    }

    @Test
    fun samplesPauseAndResumePoints() {
        frame(0, 10, 0.0)
        frame(2, 0, 0.0, ignition = false)
        val resumed = frame(8, 10, 0.0)

        assertEquals(
            listOf(SpeedSample(0, 10), SpeedSample(2, 0), SpeedSample(8, 10)),
            resumed.speedSamples,
        )
    }

    @Test
    fun samplesRideEndAfterPauseTimeout() {
        frame(0, 10, 0.0)
        frame(2, 0, 0.0, ignition = false)
        val ended = frame(1000, 0, 0.0, ignition = false)

        assertFalse(ended.active)
        assertEquals(
            listOf(SpeedSample(0, 10), SpeedSample(2, 0), SpeedSample(1000, 0)),
            ended.speedSamples,
        )
    }

    @Test
    fun newRideStartsWithEmptySamples() {
        frame(0, 0, 0.0)
        frame(1, 10, 0.1)
        frame(2, 0, 0.1, "ECO", false)
        frame(1000, 0, 0.1, "ECO", false)

        val ride = frame(1001, 10, 200.0)

        assertEquals(listOf(SpeedSample(0, 10)), ride.speedSamples)
    }

    @Test
    fun pausedDoesNotOscillateWhenIgnitionOffAndSpeedPositive() {
        frame(0, 10, 0.0, ignition = true)
        val paused = frame(2, 10, 0.0, ignition = false)
        assertTrue(paused.paused)

        val stillPaused = frame(3, 10, 0.0, ignition = false)
        assertTrue(stillPaused.paused)
        assertEquals(listOf(SpeedSample(0, 10), SpeedSample(2, 10)), stillPaused.speedSamples)
    }
}
