package dev.dashq.phone.data

import kotlin.math.PI
import kotlin.math.sin

/**
 * Deterministic sample rides for the demo mode. They are displayed only while
 * the demo is active and are never persisted to the real ride history.
 */
fun sampleRides(now: Long = System.currentTimeMillis()): List<RideRecord> = listOf(
    ride(now, daysAgo = 1, km = 8.4, minutes = 28, avg = 18.2, top = 42, eco = 6.1, power = 2.3, start = 88, end = 82),
    ride(now, daysAgo = 2, km = 12.7, minutes = 41, avg = 19.5, top = 47, eco = 9.0, power = 3.7, start = 82, end = 73),
    ride(now, daysAgo = 3, km = 3.2, minutes = 12, avg = 16.0, top = 31, eco = 2.5, power = 0.7, start = 73, end = 71),
    ride(now, daysAgo = 5, km = 21.5, minutes = 66, avg = 20.8, top = 51, eco = 14.2, power = 7.3, start = 96, end = 84),
    ride(now, daysAgo = 8, km = 6.8, minutes = 24, avg = 17.1, top = 38, eco = 4.9, power = 1.9, start = 84, end = 80),
    ride(now, daysAgo = 12, km = 15.3, minutes = 49, avg = 18.7, top = 45, eco = 10.8, power = 4.5, start = 80, end = 69),
    ride(now, daysAgo = 18, km = 9.9, minutes = 33, avg = 18.0, top = 40, eco = 7.1, power = 2.8, start = 69, end = 63),
    ride(now, daysAgo = 26, km = 18.2, minutes = 58, avg = 20.1, top = 49, eco = 12.6, power = 5.6, start = 100, end = 88),
).sortedBy { it.startedAt }

private fun ride(
    now: Long,
    daysAgo: Int,
    km: Double,
    minutes: Int,
    avg: Double,
    top: Int,
    eco: Double,
    power: Double,
    start: Int,
    end: Int,
): RideRecord {
    val startedAt = now - daysAgo * 24L * 60 * 60 * 1000
    val durationSeconds = minutes * 60
    val samples =
        buildList {
            add(SpeedSample(0, 0))
            var elapsed = 5
            while (elapsed < durationSeconds) {
                val phase = elapsed.toDouble() / durationSeconds
                val wave = (sin(phase * PI * 7 + daysAgo) + 1.0) / 2.0
                val speed = (avg * 0.55 + wave * (top - avg * 0.55)).toInt().coerceIn(0, top)
                add(SpeedSample(elapsed, speed))
                elapsed += 5
            }
            add(SpeedSample(durationSeconds, 0))
        }.toMutableList()
    val peakIndex = samples.size * 2 / 5
    samples[peakIndex] = SpeedSample(samples[peakIndex].elapsedSeconds, top)
    samples.sortBy { it.elapsedSeconds }
    return RideRecord(
        startedAt = startedAt,
        endedAt = startedAt + minutes * 60_000L,
        distanceKm = km,
        movingSeconds = (minutes * 60L * 4) / 5,
        averageSpeedKmh = avg,
        topSpeedKmh = top,
        ecoKm = eco,
        powerKm = power,
        batteryStart = start,
        batteryEnd = end,
        speedSamples = samples,
    )
}
