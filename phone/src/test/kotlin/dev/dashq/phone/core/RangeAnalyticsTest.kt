package dev.dashq.phone.core

import org.junit.Assert.assertEquals
import org.junit.Test

class RangeAnalyticsTest {
    @Test
    fun firstFrameOnlyProjectsFromDte() {
        val insight = RangeAnalytics().onFrame(odometerKm = 100.0, battery = 80, dteKm = 64.0)

        assertEquals(-1.0, insight.kmPerPercent, 0.001)
        assertEquals(80.0, insight.projectedRangeKm, 0.001)
        assertEquals(64.0, insight.dteKm, 0.001)
    }

    @Test
    fun computesKmPerPercentAfterBatteryDrop() {
        val analytics = RangeAnalytics()
        analytics.reset(odometerKm = 100.0, battery = 90)
        val insight = analytics.onFrame(odometerKm = 105.0, battery = 85, dteKm = 68.0)

        assertEquals(1.0, insight.kmPerPercent, 0.001)
        assertEquals(80.0, insight.projectedRangeKm, 0.01)
    }

    @Test
    fun batteryRisingGivesUnknownEfficiency() {
        val analytics = RangeAnalytics()
        analytics.reset(odometerKm = 100.0, battery = 80)
        val insight = analytics.onFrame(odometerKm = 104.0, battery = 84, dteKm = 80.0)

        assertEquals(-1.0, insight.kmPerPercent, 0.001)
    }

    @Test
    fun odometerGoingBackwardsGivesUnknownEfficiency() {
        val analytics = RangeAnalytics()
        analytics.reset(odometerKm = 100.0, battery = 90)
        val insight = analytics.onFrame(odometerKm = 50.0, battery = 85, dteKm = 60.0)

        assertEquals(-1.0, insight.kmPerPercent, 0.001)
    }

    @Test
    fun zeroBatteryGivesNoProjection() {
        val insight = RangeAnalytics().onFrame(odometerKm = 0.0, battery = 0, dteKm = 0.0)

        assertEquals(-1.0, insight.projectedRangeKm, 0.001)
    }

    @Test
    fun resetStartsANewReference() {
        val analytics = RangeAnalytics()
        analytics.reset(odometerKm = 0.0, battery = 90)
        analytics.onFrame(odometerKm = 10.0, battery = 80, dteKm = 50.0)

        analytics.reset(odometerKm = 10.0, battery = 80)
        val insight = analytics.onFrame(odometerKm = 12.0, battery = 78, dteKm = 48.0)

        assertEquals(1.0, insight.kmPerPercent, 0.001)
    }
}
