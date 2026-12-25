package dev.dashq.phone.data

import kotlin.math.ceil

/** One speed reading, at [elapsedSeconds] after the ride started. */
data class SpeedSample(
    val elapsedSeconds: Int,
    val speedKmh: Int,
)

/** One completed ride, persisted by [RideHistoryStore]. */
data class RideRecord @JvmOverloads constructor(
    val startedAt: Long,
    val endedAt: Long,
    val distanceKm: Double,
    val movingSeconds: Long,
    val averageSpeedKmh: Double,
    val topSpeedKmh: Int,
    val ecoKm: Double,
    val powerKm: Double,
    val batteryStart: Int,
    val batteryEnd: Int,
    /** Empty for rides recorded before speed timelines were added. */
    val speedSamples: List<SpeedSample> = emptyList(),
) {
    fun toLine(): String = listOf(
        startedAt,
        endedAt,
        distanceKm,
        movingSeconds,
        averageSpeedKmh,
        topSpeedKmh,
        ecoKm,
        powerKm,
        batteryStart,
        batteryEnd,
        encodeSpeedSamples(speedSamples),
    ).joinToString(SEPARATOR)

    fun toCsvLine(): String = listOf(
        startedAt,
        endedAt,
        distanceKm,
        movingSeconds,
        averageSpeedKmh,
        topSpeedKmh,
        ecoKm,
        powerKm,
        batteryStart,
        batteryEnd,
        encodeSpeedSamples(speedSamples),
    ).joinToString(",")

    companion object {
        private const val SEPARATOR = "\t"
        private const val MIN_FIELD_COUNT = 10
        private const val MAX_FIELD_COUNT = 11
        private const val CSV_HEADER =
            "startedAt,endedAt,distanceKm,movingSeconds,averageSpeedKmh,topSpeedKmh,ecoKm,powerKm,batteryStart,batteryEnd,speedSamples"

        @JvmStatic
        fun csvHeader(): String = CSV_HEADER

        @JvmStatic
        fun parseCsv(line: String): RideRecord? = fromParts(line, ",")

        fun fromLine(line: String): RideRecord? = fromParts(line, SEPARATOR)

        private fun fromParts(line: String, separator: String): RideRecord? {
            if (line.isBlank()) return null
            if (line.startsWith("startedAt")) return null
            val parts = line.split(separator)
            if (parts.size !in MIN_FIELD_COUNT..MAX_FIELD_COUNT) return null
            return try {
                RideRecord(
                    startedAt = parts[0].toLong(),
                    endedAt = parts[1].toLong(),
                    distanceKm = parts[2].toDouble(),
                    movingSeconds = parts[3].toLong(),
                    averageSpeedKmh = parts[4].toDouble(),
                    topSpeedKmh = parts[5].toInt(),
                    ecoKm = parts[6].toDouble(),
                    powerKm = parts[7].toDouble(),
                    batteryStart = parts[8].toInt(),
                    batteryEnd = parts[9].toInt(),
                    speedSamples = parts.getOrNull(10)?.let(::decodeSpeedSamples).orEmpty(),
                )
            } catch (e: NumberFormatException) {
                null
            }
        }
    }
}

private const val MAX_STORED_SAMPLES = 2000

private fun encodeSpeedSamples(samples: List<SpeedSample>): String {
    if (samples.isEmpty()) return ""
    val ordered = samples.sortedBy { it.elapsedSeconds }
    val stride = maxOf(1, ceil(ordered.size / MAX_STORED_SAMPLES.toDouble()).toInt())
    return buildList {
        ordered.forEachIndexed { index, sample ->
            if (index % stride == 0 || index == ordered.lastIndex) add(sample)
        }
    }.joinToString(";") { "${it.elapsedSeconds}:${it.speedKmh}" }
}

private fun decodeSpeedSamples(encoded: String): List<SpeedSample> {
    if (encoded.isBlank()) return emptyList()
    val samples =
        encoded.split(";").mapNotNull { part ->
            val pair = part.split(":")
            if (pair.size != 2) return@mapNotNull null
            val seconds = pair[0].toIntOrNull() ?: return@mapNotNull null
            val speed = pair[1].toIntOrNull() ?: return@mapNotNull null
            if (seconds < 0 || speed < 0) null else SpeedSample(seconds, speed)
        }
    return samples.sortedBy { it.elapsedSeconds }
}
