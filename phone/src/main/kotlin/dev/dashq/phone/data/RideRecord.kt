package dev.dashq.phone.data

/** One completed ride, persisted by [RideHistoryStore]. */
data class RideRecord(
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
    ).joinToString(",")

    companion object {
        private const val SEPARATOR = "\t"
        private const val FIELD_COUNT = 10
        private const val CSV_HEADER =
            "startedAt,endedAt,distanceKm,movingSeconds,averageSpeedKmh,topSpeedKmh,ecoKm,powerKm,batteryStart,batteryEnd"

        @JvmStatic
        fun csvHeader(): String = CSV_HEADER

        @JvmStatic
        fun parseCsv(line: String): RideRecord? = fromParts(line, ",")

        fun fromLine(line: String): RideRecord? = fromParts(line, SEPARATOR)

        private fun fromParts(line: String, separator: String): RideRecord? {
            if (line.isBlank()) return null
            if (line.startsWith("startedAt")) return null
            val parts = line.split(separator)
            if (parts.size != FIELD_COUNT) return null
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
                )
            } catch (e: NumberFormatException) {
                null
            }
        }
    }
}
