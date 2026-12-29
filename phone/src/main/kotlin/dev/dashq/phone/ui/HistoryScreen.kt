package dev.dashq.phone.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dev.dashq.phone.data.LifetimeStats
import dev.dashq.phone.data.RideRecord
import dev.dashq.phone.data.SpeedSample
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun HistoryContent(
    rides: List<RideRecord>,
    actions: DashActions,
    editable: Boolean,
    onOpenSettings: () -> Unit = {},
) {
    val tap = rememberTap()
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
    val todayKey = java.time.LocalDate.now()
    val groups = remember(rides, todayKey) { groupRidesByDay(rides, System.currentTimeMillis()) }
    val bottomPadding = 24.dp

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 28.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "history-header") {
            HistoryHeader(
                demoActive = !editable,
                menuOpen = menuOpen,
                onMenuOpen = { tap { menuOpen = true } },
                onMenuDismiss = { menuOpen = false },
                onExport = {
                    menuOpen = false
                    tap { exportLauncher.launch("dashq-rides.csv") }
                },
                onImport = {
                    menuOpen = false
                    tap {
                        importLauncher.launch(
                            arrayOf("text/csv", "text/*", "application/octet-stream"),
                        )
                    }
                },
                onOpenSettings = { tap { onOpenSettings() } },
                editable = editable,
            )
        }

        if (rides.isEmpty()) {
            item(key = "history-empty") {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 72.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "No rides yet",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            item(key = "summary") {
                HistorySummaryCard(remember(rides) { LifetimeStats.from(rides) })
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
        DashAlertDialog(
            title = "Delete this ride?",
            text =
            "The ride started at ${formatClockTime(ride.startedAt)} on " +
                "${formatRideDate(ride.startedAt)} will be removed from this phone.",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = {
                tap { actions.deleteRide(ride.startedAt) }
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null },
        )
    }
}

@Composable
private fun HistoryHeader(
    demoActive: Boolean,
    editable: Boolean,
    menuOpen: Boolean,
    onMenuOpen: () -> Unit,
    onMenuDismiss: () -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "HISTORY",
            style = MaterialTheme.typography.headlineLarge.copy(fontFamily = BarlowDisplay),
            color = MaterialTheme.colorScheme.onSurface,
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (demoActive) {
                Box(
                    modifier =
                    Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onOpenSettings),
                ) {
                    StatusPill(text = "Demo running", dotColor = DashColors.Online)
                }
            }
            if (editable) {
                Box {
                    IconButton(onClick = onMenuOpen) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "History options",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = onMenuDismiss,
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        DropdownMenuItem(
                            text = { Text("Export rides", style = MaterialTheme.typography.bodyMedium) },
                            onClick = onExport,
                        )
                        DropdownMenuItem(
                            text = { Text("Import rides", style = MaterialTheme.typography.bodyMedium) },
                            onClick = onImport,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RideDaySection(group: RideDayGroup, editable: Boolean, onDeleteRequest: (RideRecord) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var expanded by rememberSaveable(group.epochDay) { mutableStateOf(group.heading.startsWith("Today")) }
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable {
                    Haptics.tick(context)
                    expanded = !expanded
                }
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = group.heading,
                    style = MaterialTheme.typography.titleSmall,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = group.dateLabel,
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = "${group.rides.size} ${if (group.rides.size == 1) "ride" else "rides"}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                letterSpacing = 0.em,
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                contentDescription = if (expanded) "Collapse ${group.heading}" else "Expand ${group.heading}",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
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
private fun HistorySummaryCard(stats: LifetimeStats) {
    TftCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth()) {
                HeroStat(
                    label = "Rides",
                    value = "${stats.rides}",
                    modifier = Modifier.weight(1f),
                )
                HeroStat(
                    label = "Distance",
                    value = String.format(Locale.ROOT, "%.1f", stats.totalKm),
                    unit = "km",
                    modifier = Modifier.weight(1f),
                )
                HeroStat(
                    label = "Top",
                    value = "${stats.topSpeedKmh}",
                    unit = "km/h",
                    modifier = Modifier.weight(1f),
                    alignEnd = true,
                )
            }

            val eco = stats.ecoKm.coerceAtLeast(0.0)
            val power = stats.powerKm.coerceAtLeast(0.0)
            val total = eco + power
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.10f)),
                ) {
                    if (total > 0.0) {
                        Row(modifier = Modifier.fillMaxSize()) {
                            if (eco > 0.0) {
                                Box(
                                    modifier =
                                    Modifier
                                        .weight(eco.toFloat())
                                        .fillMaxHeight()
                                        .background(DashColors.Eco),
                                )
                            }
                            if (power > 0.0) {
                                Box(
                                    modifier =
                                    Modifier
                                        .weight(power.toFloat())
                                        .fillMaxHeight()
                                        .background(DashColors.Power),
                                )
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SplitLegend("ECO", stats.ecoKm, DashColors.Eco)
                        SplitLegend("PWR", stats.powerKm, DashColors.Power)
                    }
                    Text(
                        text =
                        if (stats.averageKmPerPercent > 0.0) {
                            String.format(Locale.ROOT, "%.2f km/%%", stats.averageKmPerPercent)
                        } else {
                            "--"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        letterSpacing = 0.em,
                        maxLines = 1,
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 1.dp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "MOVING TIME",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    letterSpacing = 0.12.em,
                )
                Text(
                    text = formatDuration(stats.movingSeconds),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    letterSpacing = 0.em,
                )
            }
        }
    }
}

@Composable
private fun HeroStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    unit: String = "",
    alignEnd: Boolean = false,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start,
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            letterSpacing = 0.14.em,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Row {
            Text(
                text = value,
                style = MaterialTheme.typography.displaySmall,
                fontSize = 36.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            if (unit.isNotEmpty()) {
                Text(
                    text = unit,
                    modifier = Modifier.alignByBaseline().padding(start = 3.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = if (unit == "km") 16.sp else 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun SplitLegend(label: String, km: Double, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(6.dp).background(color, CircleShape))
        Text(
            text = "$label ${String.format(Locale.ROOT, "%.1f", km)} km",
            style = MaterialTheme.typography.labelSmall,
            fontSize = 9.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            letterSpacing = 0.em,
            maxLines = 1,
        )
    }
}

@Composable
private fun RideHistoryCard(ride: RideRecord, editable: Boolean, onDeleteRequest: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var expanded by rememberSaveable(ride.startedAt) { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }

    TftCard(modifier = Modifier.fillMaxWidth(), padding = PaddingValues(0.dp)) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Column(
                    modifier =
                    Modifier
                        .weight(1f)
                        .clickable {
                            Haptics.tick(context)
                            expanded = !expanded
                        }
                        .padding(vertical = 4.dp),
                ) {
                    Text(
                        text = formatClockTime(ride.startedAt),
                        style = MaterialTheme.typography.titleMedium,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text =
                        String.format(
                            Locale.ROOT,
                            "%.1f km · %s",
                            ride.distanceKm,
                            formatDuration(ride.movingSeconds),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (editable) {
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "Ride options",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        DropdownMenu(
                            expanded = menuOpen,
                            onDismissRequest = { menuOpen = false },
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Delete this ride",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                },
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
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 14.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 1.dp)
                    Column(
                        modifier = Modifier.padding(top = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            DetailCell("Started", formatClockTime(ride.startedAt), Modifier.weight(1f))
                            DetailCell("Ended", formatClockTime(ride.endedAt), Modifier.weight(1f))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            DetailCell("Elapsed", formatDuration(rideElapsedSeconds(ride)), Modifier.weight(1f))
                            DetailCell(
                                "Battery",
                                if (ride.batteryStart >= 0 || ride.batteryEnd >= 0) {
                                    val start = if (ride.batteryStart >= 0) "${ride.batteryStart}%" else "--"
                                    val end = if (ride.batteryEnd >= 0) "${ride.batteryEnd}%" else "--"
                                    "$start → $end"
                                } else {
                                    "--"
                                },
                                Modifier.weight(1f),
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            DetailCell(
                                "Average Speed",
                                String.format(Locale.ROOT, "%.1f km/h", ride.averageSpeedKmh),
                                Modifier.weight(1f),
                            )
                            DetailCell("Top Speed", "${ride.topSpeedKmh} km/h", Modifier.weight(1f))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            DetailCell(
                                "ECO",
                                String.format(Locale.ROOT, "%.1f km", ride.ecoKm),
                                Modifier.weight(1f),
                                labelColor = DashColors.Eco,
                            )
                            DetailCell(
                                "POWER",
                                String.format(Locale.ROOT, "%.1f km", ride.powerKm),
                                Modifier.weight(1f),
                                labelColor = DashColors.Power,
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        SpeedTimeline(ride)
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    labelColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontSize = 11.sp,
            color = labelColor,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            maxLines = 1,
        )
    }
}

@Composable
private fun SpeedTimeline(ride: RideRecord) {
    val samples = remember(ride.speedSamples) { ride.speedSamples.sortedBy { it.elapsedSeconds } }
    if (samples.size < 2) {
        Text(
            text = "No speed timeline recorded for this ride.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    val maxSpeed = maxOf(ride.topSpeedKmh, samples.maxOf { it.speedKmh }, 1)
    val rideSeconds = rideElapsedSeconds(ride)
    val totalSeconds = maxOf(rideSeconds, samples.last().elapsedSeconds.toLong(), 1L)
    val startText = formatClockTime(ride.startedAt)
    val endText = formatClockTime(ride.endedAt)
    val gridColor = Color.White.copy(alpha = 0.08f)
    val baselineColor = Color.White.copy(alpha = 0.12f)
    val fillBrush =
        Brush.verticalGradient(
            0f to DashColors.Eco.copy(alpha = 0.42f),
            1f to DashColors.Eco.copy(alpha = 0.02f),
        )

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Speed timeline (km/h)",
                style = MaterialTheme.typography.labelMedium,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                letterSpacing = 0.04.em,
            )
            Text(
                text = "Peak $maxSpeed",
                style = MaterialTheme.typography.labelMedium,
                fontSize = 10.sp,
                fontWeight = FontWeight.Normal,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                letterSpacing = 0.em,
            )
        }
        InnerCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            padding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
            fill = MaterialTheme.colorScheme.surfaceContainerHighest,
            borderColor = MaterialTheme.colorScheme.outlineVariant,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.width(24.dp).height(88.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("$maxSpeed", style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 0.em)
                    Text(
                        "${(maxSpeed / 2f).roundToInt()}",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 9.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        letterSpacing = 0.em,
                    )
                    Text("0", style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 0.em)
                }
                Canvas(
                    modifier =
                    Modifier
                        .weight(1f)
                        .height(88.dp)
                        .semantics {
                            contentDescription =
                                "Speed graph from $startText to $endText, top speed $maxSpeed kilometers per hour"
                        },
                ) {
                    val width = size.width
                    val height = size.height
                    val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                    listOf(0f, 0.5f).forEach { fraction ->
                        val y = fraction * height
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(width, y),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = dash,
                        )
                    }
                    drawLine(
                        color = baselineColor,
                        start = Offset(0f, height),
                        end = Offset(width, height),
                        strokeWidth = 1.dp.toPx(),
                    )

                    val linePath = Path()
                    samples.forEachIndexed { index, sample ->
                        val x = (sample.elapsedSeconds.toFloat() / totalSeconds).coerceIn(0f, 1f) * width
                        val y = height - (sample.speedKmh.toFloat() / maxSpeed).coerceIn(0f, 1f) * height
                        if (index == 0) linePath.moveTo(x, y) else linePath.lineTo(x, y)
                    }
                    val fillPath =
                        Path().apply {
                            addPath(linePath)
                            lineTo(width, height)
                            lineTo(0f, height)
                            close()
                        }
                    drawPath(path = fillPath, brush = fillBrush)
                    drawPath(
                        path = linePath,
                        color = Color.White,
                        style =
                        Stroke(
                            width = 2.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                        ),
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 32.dp, top = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(startText, style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 0.em)
                Text(endText, style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 0.em)
            }
        }
    }
}
