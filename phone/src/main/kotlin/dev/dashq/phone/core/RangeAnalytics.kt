package dev.dashq.phone.core

/** Range/efficiency values derived from battery, DTE and odometer. Negative = unknown. */
data class RangeInsight(
    val kmPerPercent: Double = -1.0,
    val projectedRangeKm: Double = -1.0,
    val dteKm: Double = -1.0,
)

/**
 * Tracks efficiency since a reference point (usually the start of a ride).
 *
 * - km per % = distance travelled / battery percentage dropped
 * - projected full range = DTE * 100 / battery
 */
class RangeAnalytics {
    private var startOdometerKm = -1.0
    private var startBattery = -1

    fun reset(
        odometerKm: Double,
        battery: Int,
    ) {
        startOdometerKm = odometerKm
        startBattery = battery
    }

    fun onFrame(
        odometerKm: Double,
        battery: Int,
        dteKm: Double,
    ): RangeInsight {
        if (startBattery < 0) reset(odometerKm, battery)

        val drop = startBattery - battery
        val kmPerPercent =
            if (drop > 0 && odometerKm >= startOdometerKm) {
                (odometerKm - startOdometerKm) / drop
            } else {
                -1.0
            }

        val projected =
            if (battery in 1..100 && dteKm >= 0) {
                dteKm * 100.0 / battery
            } else {
                -1.0
            }

        return RangeInsight(
            kmPerPercent = kmPerPercent,
            projectedRangeKm = projected,
            dteKm = dteKm,
        )
    }
}
