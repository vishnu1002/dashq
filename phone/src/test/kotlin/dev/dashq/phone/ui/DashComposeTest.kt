package dev.dashq.phone.ui

import dev.dashq.phone.IqubeFrame
import dev.dashq.phone.data.RideRecord
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DashComposeTest {

    @After
    fun tearDown() {
        DashCompose.resetForTest()
    }

    @Test
    fun speedFrameUpdatesOnlyTheActiveTrip() {
        DashCompose.setTripMeters(1.0, 2.0)
        val frame = ByteArray(20)
        frame[0] = 0x5A
        frame[1] = IqubeFrame.DATA_SPEED.toByte()
        frame[14] = 0x00
        frame[15] = 0x00
        frame[16] = 0x7B // 123 -> 12.3 km
        frame[18] = 1 // Trip A
        frame[19] = 0xFF.toByte()

        DashCompose.applyFrame(IqubeFrame.parse(frame)!!, null, Double.NaN, Double.NaN)

        assertEquals(12.3, DashCompose.state.tripA, 0.001)
        assertEquals(2.0, DashCompose.state.tripB, 0.001)
    }

    @Test
    fun savedTripMetersRestoreIntoState() {
        DashCompose.setTripMeters(10.5, 22.7)

        assertEquals(10.5, DashCompose.state.tripA, 0.001)
        assertEquals(22.7, DashCompose.state.tripB, 0.001)
    }

    @Test
    fun exitingDemoModePreservesRidesSettingsAndLastEvent() {
        val initialRide =
            RideRecord(
                startedAt = 1_000L,
                endedAt = 2_000L,
                distanceKm = 3.2,
                movingSeconds = 300L,
                averageSpeedKmh = 38.4,
                topSpeedKmh = 55,
                ecoKm = 2.0,
                powerKm = 1.2,
                batteryStart = 80,
                batteryEnd = 76,
            )
        val savedDuringDemo = initialRide.copy(startedAt = 10_000L, endedAt = 20_000L, distanceKm = 5.5)

        DashCompose.setRides(listOf(initialRide))
        DashCompose.setOverspeedLimit(60)
        DashCompose.setLink("Connected")

        DashCompose.setDemoActive(true)
        assertTrue(DashCompose.state.demoActive)
        DashCompose.stepDemo(0)

        DashCompose.setRides(listOf(initialRide, savedDuringDemo))
        DashCompose.setOverspeedLimit(70)
        DashCompose.setServiceIntervalKm(4000)
        DashCompose.setLastEvent("Ride saved")

        DashCompose.setDemoActive(false)
        assertFalse(DashCompose.state.demoActive)
        assertEquals(listOf(initialRide, savedDuringDemo), DashCompose.state.rides)
        assertEquals(70, DashCompose.state.overspeedLimit)
        assertEquals(4000, DashCompose.state.serviceIntervalKm)
        assertEquals("Ride saved", DashCompose.state.lastEvent)
        assertEquals("Demo stopped", DashCompose.state.link)
    }

    @Test
    fun showMessageBuffersWhenActivityIsPausedAndFlushesOnResume() {
        DashCompose.setAppVisible(false)
        DashCompose.showMessage("Exported 3 rides")
        assertNull(DashCompose.state.message)

        DashCompose.setAppVisible(true)
        val message = DashCompose.state.message
        assertNotNull(message)
        assertEquals("Exported 3 rides", message?.text)
    }
}
