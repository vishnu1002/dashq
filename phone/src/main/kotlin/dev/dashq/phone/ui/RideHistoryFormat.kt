package dev.dashq.phone.ui

import dev.dashq.phone.data.RideRecord
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** One calendar day of rides, newest day first and newest ride first. */
data class RideDayGroup(
    val epochDay: Long,
    val heading: String,
    val dateLabel: String,
    val rides: List<RideRecord>,
)

fun groupRidesByDay(
    rides: List<RideRecord>,
    nowMillis: Long,
    zone: ZoneId = ZoneId.systemDefault(),
    locale: Locale = Locale.getDefault(),
): List<RideDayGroup> {
    val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
    val dateFormat = DateTimeFormatter.ofPattern("d MMM yyyy", locale)
    return rides
        .groupBy { Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate() }
        .entries
        .sortedByDescending { it.key }
        .map { (date, dayRides) ->
            val weekday = date.dayOfWeek.getDisplayName(TextStyle.FULL, locale)
            val heading = if (date == today) "Today, $weekday" else weekday
            RideDayGroup(
                epochDay = date.toEpochDay(),
                heading = heading,
                dateLabel = date.format(dateFormat),
                rides = dayRides.sortedByDescending { it.startedAt },
            )
        }
}

fun formatClockTime(
    millis: Long,
    zone: ZoneId = ZoneId.systemDefault(),
    locale: Locale = Locale.getDefault(),
): String = DateTimeFormatter.ofPattern("h:mm a", locale)
    .format(Instant.ofEpochMilli(millis).atZone(zone))

fun formatRideDate(
    millis: Long,
    zone: ZoneId = ZoneId.systemDefault(),
    locale: Locale = Locale.getDefault(),
): String = DateTimeFormatter.ofPattern("d MMM yyyy", locale)
    .format(Instant.ofEpochMilli(millis).atZone(zone))

fun formatDuration(seconds: Long): String {
    val safeSeconds = seconds.coerceAtLeast(0)
    return String.format(Locale.ROOT, "%dm %02ds", safeSeconds / 60, safeSeconds % 60)
}

fun rideElapsedSeconds(ride: RideRecord): Long = ((ride.endedAt - ride.startedAt) / 1000).coerceAtLeast(0)
