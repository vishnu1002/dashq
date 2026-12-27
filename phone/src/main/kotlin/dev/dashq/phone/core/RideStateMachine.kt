package dev.dashq.phone.core

import dev.dashq.phone.data.SpeedSample

/** Immutable snapshot of the current or last ride. */
data class RideSnapshot(
    val active: Boolean = false,
    val paused: Boolean = false,
    val startedAtMs: Long = 0,
    val lastTimestampMs: Long = 0,
    val distanceKm: Double = 0.0,
    val movingSeconds: Long = 0,
    val elapsedSeconds: Long = 0,
    val averageSpeedKmh: Double = 0.0,
    val topSpeedKmh: Int = 0,
    val ecoKm: Double = 0.0,
    val powerKm: Double = 0.0,
    val ecoSeconds: Long = 0,
    val powerSeconds: Long = 0,
    val best0to30Seconds: Double? = null,
    val best0to60Seconds: Double? = null,
    val speedSamples: List<SpeedSample> = emptyList(),
)

/**
 * Turns the stream of iQube frames into a ride.
 *
 * - A ride starts when the ignition is on and the scooter moves.
 * - Ignition off pauses it; it resumes if the ignition returns within
 *   [pauseTimeoutMs] (the TVS app uses 15 minutes), otherwise it ends.
 * - Distance comes from positive odometer deltas only, so a jump backwards
 *   cannot corrupt the ride.
 *
 * Pure Kotlin, no Android imports, so it is fully unit-testable.
 */
class RideStateMachine(private val pauseTimeoutMs: Long = 15 * 60 * 1000L) {

    private enum class Phase { IDLE, RIDING, PAUSED }

    private var phase = Phase.IDLE

    private var lastTimestampMs = 0L
    private var lastOdometerKm = 0.0
    private var rideStartedAtMs = 0L
    private var pausedAtMs = 0L

    private var distanceKm = 0.0
    private var movingMs = 0L
    private var topSpeedKmh = 0
    private var ecoKm = 0.0
    private var powerKm = 0.0
    private var ecoMs = 0L
    private var powerMs = 0L

    private var best0to30Seconds: Double? = null
    private var best0to60Seconds: Double? = null
    private var zeroAtMs: Long? = null
    private var armed30 = false
    private var armed60 = false

    private val speedSamples = ArrayList<SpeedSample>()
    private var speedSamplesSnapshot: List<SpeedSample> = emptyList()
    private var speedSamplesDirty = false
    private var lastSampleAtMs = 0L

    private companion object {
        /** Frames arrive several times per second; a longer gap is not counted as moving time. */
        const val MAX_DELTA_MS = 2000L

        const val SAMPLE_INTERVAL_MS = 5000L
    }

    fun onFrame(
        speedKmh: Int,
        odometerKm: Double,
        mode: String,
        ignitionOn: Boolean,
        timestampMs: Long,
    ): RideSnapshot {
        if (speedKmh == 0) {
            zeroAtMs = timestampMs
            armed30 = true
            armed60 = true
        }
        when (phase) {
            Phase.IDLE ->
                if (ignitionOn && speedKmh > 0) {
                    startRide(odometerKm, timestampMs)
                    recordSample(timestampMs, speedKmh, force = true)
                }

            Phase.RIDING -> {
                val deltaMs = (timestampMs - lastTimestampMs).coerceIn(0, MAX_DELTA_MS)
                if (speedKmh > 0) {
                    movingMs += deltaMs
                    val deltaKm = odometerKm - lastOdometerKm
                    if (deltaKm > 0) {
                        distanceKm += deltaKm
                        if (mode == "POWER") powerKm += deltaKm else ecoKm += deltaKm
                    }
                    if (mode == "POWER") powerMs += deltaMs else ecoMs += deltaMs
                    if (speedKmh > topSpeedKmh) topSpeedKmh = speedKmh
                    updateAcceleration(speedKmh, timestampMs)
                }
                if (!ignitionOn) {
                    recordSample(timestampMs, speedKmh, force = true)
                    phase = Phase.PAUSED
                    pausedAtMs = timestampMs
                } else {
                    recordSample(timestampMs, speedKmh)
                }
            }

            Phase.PAUSED -> {
                when {
                    ignitionOn || speedKmh > 0 -> {
                        phase = Phase.RIDING
                        recordSample(timestampMs, speedKmh, force = true)
                    }

                    timestampMs - pausedAtMs > pauseTimeoutMs -> {
                        recordSample(timestampMs, speedKmh, force = true)
                        phase = Phase.IDLE
                    }
                }
            }
        }

        lastTimestampMs = timestampMs
        lastOdometerKm = odometerKm
        return snapshot()
    }

    /** Forgets the current ride. Best times belong to the ride, so they reset too. */
    fun reset() {
        phase = Phase.IDLE
        lastTimestampMs = 0L
        lastOdometerKm = 0.0
        rideStartedAtMs = 0L
        pausedAtMs = 0L
        distanceKm = 0.0
        movingMs = 0L
        topSpeedKmh = 0
        ecoKm = 0.0
        powerKm = 0.0
        ecoMs = 0L
        powerMs = 0L
        best0to30Seconds = null
        best0to60Seconds = null
        zeroAtMs = null
        armed30 = false
        armed60 = false
        speedSamples.clear()
        speedSamplesSnapshot = emptyList()
        speedSamplesDirty = false
        lastSampleAtMs = 0L
    }

    private fun recordSample(timestampMs: Long, speedKmh: Int, force: Boolean = false) {
        if (!force && timestampMs - lastSampleAtMs < SAMPLE_INTERVAL_MS) return
        val elapsedSeconds = ((timestampMs - rideStartedAtMs).coerceAtLeast(0L) / 1000).toInt()
        val sample = SpeedSample(elapsedSeconds, speedKmh)
        if (speedSamples.isNotEmpty() && speedSamples.last().elapsedSeconds == elapsedSeconds) {
            speedSamples[speedSamples.lastIndex] = sample
        } else {
            speedSamples.add(sample)
        }
        speedSamplesDirty = true
        lastSampleAtMs = timestampMs
    }

    private fun startRide(odometerKm: Double, timestampMs: Long) {
        // Keep the acceleration arming from the standstill frame that preceded this one.
        val zero = zeroAtMs
        val a30 = armed30
        val a60 = armed60

        reset()
        zeroAtMs = zero
        armed30 = a30
        armed60 = a60

        phase = Phase.RIDING
        rideStartedAtMs = timestampMs
        lastTimestampMs = timestampMs
        lastOdometerKm = odometerKm
    }

    private fun updateAcceleration(speedKmh: Int, timestampMs: Long) {
        if (speedKmh == 0) {
            zeroAtMs = timestampMs
            armed30 = true
            armed60 = true
            return
        }
        val zero = zeroAtMs ?: return
        val seconds = (timestampMs - zero) / 1000.0
        if (armed30 && speedKmh >= 30) {
            best0to30Seconds = minOf(best0to30Seconds ?: seconds, seconds)
            armed30 = false
        }
        if (armed60 && speedKmh >= 60) {
            best0to60Seconds = minOf(best0to60Seconds ?: seconds, seconds)
            armed60 = false
        }
    }

    private fun snapshot(): RideSnapshot {
        if (speedSamplesDirty) {
            speedSamplesSnapshot = speedSamples.toList()
            speedSamplesDirty = false
        }
        val elapsedSeconds = if (rideStartedAtMs == 0L) {
            0
        } else {
            ((lastTimestampMs - rideStartedAtMs) / 1000).coerceAtLeast(0)
        }
        val average = if (movingMs > 0) distanceKm / (movingMs / 3_600_000.0) else 0.0

        return RideSnapshot(
            active = phase != Phase.IDLE,
            paused = phase == Phase.PAUSED,
            startedAtMs = rideStartedAtMs,
            lastTimestampMs = lastTimestampMs,
            distanceKm = distanceKm,
            movingSeconds = movingMs / 1000,
            elapsedSeconds = elapsedSeconds,
            averageSpeedKmh = average,
            topSpeedKmh = topSpeedKmh,
            ecoKm = ecoKm,
            powerKm = powerKm,
            ecoSeconds = ecoMs / 1000,
            powerSeconds = powerMs / 1000,
            best0to30Seconds = best0to30Seconds,
            best0to60Seconds = best0to60Seconds,
            speedSamples = speedSamplesSnapshot,
        )
    }
}
