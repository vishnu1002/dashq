package dev.dashq.phone.data

/** Aggregated totals across all saved rides. */
data class LifetimeStats(
    val rides: Int = 0,
    val totalKm: Double = 0.0,
    val movingSeconds: Long = 0,
    val topSpeedKmh: Int = 0,
    val ecoKm: Double = 0.0,
    val powerKm: Double = 0.0,
    val averageKmPerPercent: Double = 0.0,
) {
    companion object {
        @JvmStatic
        fun from(rides: List<RideRecord>): LifetimeStats {
            if (rides.isEmpty()) return LifetimeStats()

            val totalKm = rides.sumOf { it.distanceKm }
            val batteryDrop =
                rides
                    .filter { it.batteryStart >= 0 && it.batteryEnd >= 0 }
                    .sumOf { (it.batteryStart - it.batteryEnd).coerceAtLeast(0) }

            return LifetimeStats(
                rides = rides.size,
                totalKm = totalKm,
                movingSeconds = rides.sumOf { it.movingSeconds },
                topSpeedKmh = rides.maxOf { it.topSpeedKmh },
                ecoKm = rides.sumOf { it.ecoKm },
                powerKm = rides.sumOf { it.powerKm },
                averageKmPerPercent = if (batteryDrop > 0) totalKm / batteryDrop else 0.0,
            )
        }
    }
}
