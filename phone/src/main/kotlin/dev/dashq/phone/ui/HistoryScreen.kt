package dev.dashq.phone.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.dashq.phone.data.LifetimeStats
import dev.dashq.phone.data.RideRecord
import dev.dashq.phone.data.SpeedSample
import java.util.Locale

@Composable
fun HistoryContent(rides: List<RideRecord>, actions: DashActions, editable: Boolean) {
    val tap = rememberHistoryTap()
    var menuOpen by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<RideRecord?>(null) }
    val exportLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
            if (uri != null) actions.exportRides(uri)
        }
    val importLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) actions.importRides(uri)
        }
    val groups = remember(rides) { groupRidesByDay(rides, System.currentTimeMillis()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (editable) {
            item(key = "history-menu") {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Box {
                        IconButton(onClick = { tap { menuOpen = true } }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "History options")
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("Export rides") },
                                onClick = {
                                    menuOpen = false
                                    tap { exportLauncher.launch("dashq-rides.csv") }
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Import rides") },
                                onClick = {
                                    menuOpen = false
                                    tap {
                                        importLauncher.launch(
                                            arrayOf("text/csv", "text/*", "application/octet-stream"),
                                        )
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }

        if (rides.isEmpty()) {
            item {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("No rides yet", style = MaterialTheme.typography.bodyLarge)
                }
            }
        } else {
            item(key = "summary") {
                SummaryCard(remember(rides) { LifetimeStats.from(rides) })
            }
            items(groups, key = { it.epochDay }) { group ->
                RideDaySection(
                    group = group,
                    editable = editable,
                    onDeleteRequest = { pendingDelete = it },
                )
            }
        }
    }

    pendingDelete?.let { ride ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete this ride?") },
            text = {
                Text(
                    "The ride started at ${formatClockTime(ride.startedAt)} on " +
                        "${formatRideDate(ride.startedAt)} will be removed from this phone.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        tap { actions.deleteRide(ride.startedAt) }
                        pendingDelete = null
                    },
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun RideDaySection(group: RideDayGroup, editable: Boolean, onDeleteRequest: (RideRecord) -> Unit) {
    val context = LocalContext.current
    var expanded by rememberSaveable(group.epochDay) { mutableStateOf(group.heading.startsWith("Today")) }
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    Haptics.tick(context)
                    expanded = !expanded
                },
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(group.heading, style = MaterialTheme.typography.titleMedium)
                    Text(
                        group.dateLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    "${group.rides.size} ${if (group.rides.size == 1) "ride" else "rides"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Icon(
                    imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = if (expanded) "Collapse day" else "Expand day",
                )
            }
        }
        AnimatedVisibility(visible = expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                group.rides.forEach { ride ->
                    RideHistoryCard(
                        ride = ride,
                        editable = editable,
                        onDeleteRequest = { onDeleteRequest(ride) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryCard(stats: LifetimeStats) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Rides", style = MaterialTheme.typography.labelMedium)
                    Text("${stats.rides}", style = MaterialTheme.typography.headlineSmall)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Distance", style = MaterialTheme.typography.labelMedium)
                    Text(String.format(Locale.ROOT, "%.1f km", stats.totalKm), style = MaterialTheme.typography.headlineSmall)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Top", style = MaterialTheme.typography.labelMedium)
                    Text("${stats.topSpeedKmh}", style = MaterialTheme.typography.headlineSmall)
                }
            }
            Text(
                String.format(
                    Locale.ROOT,
                    "%s moving · ECO %.1f km · POWER %.1f km · %.2f km/%%",
                    formatDuration(stats.movingSeconds),
                    stats.ecoKm,
                    stats.powerKm,
                    stats.averageKmPerPercent,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun RideHistoryCard(ride: RideRecord, editable: Boolean, onDeleteRequest: () -> Unit) {
    val context = LocalContext.current
    var expanded by rememberSaveable(ride.startedAt) { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable {
                            Haptics.tick(context)
                            expanded = !expanded
                        }
                        .padding(vertical = 4.dp),
                ) {
                    Text(formatClockTime(ride.startedAt), style = MaterialTheme.typography.titleMedium)
                    Text(
                        String.format(
                            Locale.ROOT,
                            "%.1f km · %s",
                            ride.distanceKm,
                            formatDuration(ride.movingSeconds),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (editable) {
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "Ride options")
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("Delete this ride", color = MaterialTheme.colorScheme.error) },
                                onClick = {
                                    menuOpen = false
                                    onDeleteRequest()
                                },
                            )
                        }
                    }
                }
                IconButton(
                    onClick = {
                        Haptics.tick(context)
                        expanded = !expanded
                    },
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = if (expanded) "Hide ride details" else "Show ride details",
                    )
                }
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    DetailRow("Started", formatClockTime(ride.startedAt))
                    DetailRow("Ended", formatClockTime(ride.endedAt))
                    DetailRow("Elapsed", formatDuration(rideElapsedSeconds(ride)))
                    DetailRow("Average Speed", String.format(Locale.ROOT, "%.1f km/h", ride.averageSpeedKmh))
                    DetailRow("Top Speed", "${ride.topSpeedKmh} km/h")
                    DetailRow("ECO", String.format(Locale.ROOT, "%.1f km", ride.ecoKm))
                    DetailRow("POWER", String.format(Locale.ROOT, "%.1f km", ride.powerKm))
                    DetailRow(
                        "Battery",
                        if (ride.batteryStart >= 0) "${ride.batteryStart}% → ${ride.batteryEnd}%" else "--",
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Speed timeline (km/h)", style = MaterialTheme.typography.titleSmall)
                    SpeedTimeline(ride)
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.End)
    }
}

@Composable
private fun SpeedTimeline(ride: RideRecord) {
    val samples = remember(ride.speedSamples) { ride.speedSamples.sortedBy { it.elapsedSeconds } }
    if (samples.size < 2) {
        Text(
            "No speed timeline recorded for this ride.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    val maxSpeed = maxOf(ride.topSpeedKmh, samples.maxOf { it.speedKmh }, 1)
    val rideSeconds = rideElapsedSeconds(ride)
    val totalSeconds = maxOf(rideSeconds, samples.last().elapsedSeconds.toLong(), 1L)
    val lineColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    val startText = formatClockTime(ride.startedAt)
    val endText = formatClockTime(ride.endedAt)

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(
                modifier = Modifier.width(34.dp).height(120.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("$maxSpeed", style = MaterialTheme.typography.labelSmall)
                Text("0", style = MaterialTheme.typography.labelSmall)
            }
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(120.dp)
                    .semantics {
                        contentDescription =
                            "Speed graph from $startText to $endText, top speed $maxSpeed kilometers per hour"
                    },
            ) {
                val width = size.width
                val height = size.height
                listOf(0f, 0.5f, 1f).forEach { fraction ->
                    val y = height - fraction * height
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(width, y),
                        strokeWidth = 1.dp.toPx(),
                    )
                }
                val path = Path()
                samples.forEachIndexed { index, sample ->
                    val x = (sample.elapsedSeconds.toFloat() / totalSeconds).coerceIn(0f, 1f) * width
                    val y = height - (sample.speedKmh.toFloat() / maxSpeed).coerceIn(0f, 1f) * height
                    if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(
                    path = path,
                    color = lineColor,
                    style = Stroke(
                        width = 2.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            Spacer(modifier = Modifier.width(34.dp))
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(startText, style = MaterialTheme.typography.labelSmall)
                Text(endText, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun rememberHistoryTap(): (() -> Unit) -> Unit {
    val context = LocalContext.current
    return { action ->
        Haptics.tick(context)
        action()
    }
}
