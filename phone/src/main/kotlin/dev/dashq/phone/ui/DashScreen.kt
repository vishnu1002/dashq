package dev.dashq.phone.ui

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.dashq.phone.data.LifetimeStats
import dev.dashq.phone.data.RideRecord
import dev.dashq.phone.data.sampleRides
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAB_DASHBOARD = 0
private const val TAB_HISTORY = 1
private const val TAB_SETTINGS = 2

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DashScreen(state: DashUiState, actions: DashActions) {
    var tab by rememberSaveable { mutableStateOf(TAB_DASHBOARD) }

    LaunchedEffect(state.demoActive) {
        if (state.demoActive) {
            var tick = 0
            while (true) {
                DashCompose.stepDemo(tick++)
                delay(150)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("dashq", fontWeight = FontWeight.Bold) },
                actions = {
                    AssistChip(
                        onClick = {},
                        label = {
                            Text(
                                state.link,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 170.dp),
                            )
                        },
                        leadingIcon = {
                            if (isBusy(state.link)) {
                                LoadingIndicator(modifier = Modifier.size(16.dp))
                            }
                        },
                    )
                },
            )
        },
        bottomBar = {
            DashNavigation(selected = tab, onSelect = { tab = it }, floating = state.floatingNav)
        },
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            when (tab) {
                TAB_HISTORY -> HistoryContent(
                    rides = if (state.demoActive) remember { sampleRides() } else state.rides,
                    actions = actions,
                    editable = !state.demoActive,
                )

                TAB_SETTINGS -> SettingsContent(state, actions)

                else -> DashboardContent(state, actions)
            }
        }
    }
}

private fun isBusy(link: String): Boolean = link.contains("Waiting", true) || link.contains("Connecting", true) ||
    link.contains("Scanning", true) || link.contains("Pairing", true)

private enum class NavDest(
    val tab: Int,
    val label: String,
    val filled: ImageVector,
    val outlined: ImageVector,
) {
    HISTORY(TAB_HISTORY, "History", Icons.Rounded.DateRange, Icons.Outlined.DateRange),
    DASH(TAB_DASHBOARD, "Dash", Icons.Rounded.Home, Icons.Outlined.Home),
    SETTINGS(TAB_SETTINGS, "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings),
}

/**
 * Two switchable navigations: the standard M3 NavigationBar and an M3 Expressive
 * floating toolbar. Dash sits in the middle and selected icons are filled.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DashNavigation(selected: Int, onSelect: (Int) -> Unit, floating: Boolean) {
    val context = LocalContext.current
    if (floating) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 48.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            HorizontalFloatingToolbar(
                expanded = true,
                colors = FloatingToolbarDefaults.standardFloatingToolbarColors(
                    toolbarContainerColor = Color.Transparent,
                ),
                content = {
                    NavDest.entries.forEachIndexed { index, dest ->
                        if (index > 0) Spacer(modifier = Modifier.width(10.dp))
                        FloatingNavItem(dest, selected == dest.tab) { onSelect(dest.tab) }
                    }
                },
            )
        }
    } else {
        NavigationBar {
            NavDest.entries.forEach { dest ->
                NavigationBarItem(
                    selected = selected == dest.tab,
                    onClick = {
                        Haptics.tick(context)
                        onSelect(dest.tab)
                    },
                    icon = {
                        Icon(
                            imageVector = if (selected == dest.tab) dest.filled else dest.outlined,
                            contentDescription = dest.label,
                        )
                    },
                    label = { Text(dest.label) },
                )
            }
        }
    }
}

@Composable
private fun FloatingNavItem(dest: NavDest, selected: Boolean, onClick: () -> Unit) {
    val context = LocalContext.current
    if (selected) {
        FilledIconButton(onClick = {
            Haptics.tick(context)
            onClick()
        }) {
            Icon(dest.filled, contentDescription = dest.label)
        }
    } else {
        IconButton(onClick = {
            Haptics.tick(context)
            onClick()
        }) {
            Icon(dest.outlined, contentDescription = dest.label)
        }
    }
}

/** Short vibration for custom tap handlers. */
@Composable
private fun rememberTap(): (() -> Unit) -> Unit {
    val context = LocalContext.current
    return { action ->
        Haptics.tick(context)
        action()
    }
}

@Composable
private fun DashboardContent(state: DashUiState, actions: DashActions) {
    val tap = rememberTap()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SpeedHero(speed = state.speed, battery = state.battery)

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard(
                "Range",
                if (state.range >= 0) String.format(Locale.ROOT, "%.1f km", state.range) else "--",
                Modifier.weight(1f),
            )
            StatCard(
                "Odometer",
                if (state.odometer >= 0) String.format(Locale.ROOT, "%.1f km", state.odometer) else "--",
                Modifier.weight(1f),
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("Trip", state.trip, Modifier.weight(1f))
            StatCard("Mode", state.mode, Modifier.weight(1f))
        }

        StatCard(
            "Ignition",
            state.ignition?.let { if (it) "ON" else "OFF" } ?: "--",
            Modifier.fillMaxWidth(),
        )

        RideCard(state)

        StatCard(
            "Efficiency",
            when {
                state.kmPerPercent >= 0 ->
                    String.format(Locale.ROOT, "%.2f km/%% · full %.0f km", state.kmPerPercent, state.projectedRangeKm)

                state.projectedRangeKm >= 0 ->
                    String.format(Locale.ROOT, "full range ~%.0f km", state.projectedRangeKm)

                else -> "--"
            },
            Modifier.fillMaxWidth(),
        )

        ConnectionCard(state = state, actions = actions)

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("Service", serviceText(state.serviceRemainingKm), Modifier.weight(1f))
            StatCard(
                "Speed limit",
                if (state.overspeedLimit > 0) "${state.overspeedLimit} km/h" else "off",
                Modifier.weight(1f),
            )
        }

        StatCard(
            "Cluster",
            "${state.clusterName}\nSKU ${state.clusterSku} · rev ${if (state.clusterRevision >= 0) state.clusterRevision else "--"}\nFW ${state.clusterVersion}",
            Modifier.fillMaxWidth(),
        )

        if (state.lastEvent.isNotEmpty()) {
            Text(
                state.lastEvent,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        var riderName by remember { mutableStateOf("dashq") }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = riderName,
                onValueChange = { riderName = it },
                label = { Text("Rider name") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Button(onClick = { tap { actions.sendRiderName(riderName) } }) {
                Text("Send")
            }
        }
    }
}

@Composable
private fun ConnectionCard(state: DashUiState, actions: DashActions) {
    val active = state.link.contains("ready", true) || state.link.contains("awake", true)
    val dotColor = if (active) Color(0xFF4CAF50) else MaterialTheme.colorScheme.outline

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text("Scooter", style = MaterialTheme.typography.titleMedium)
                    Text(
                        state.link,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val tap = rememberTap()
                Button(onClick = { tap { actions.connect() } }, modifier = Modifier.weight(1f)) {
                    Text("Connect")
                }
                TextButton(onClick = { tap { actions.disconnect() } }) {
                    Text("Disconnect")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SpeedHero(speed: Int, battery: Int) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (speed < 0) "--" else speed.toString(),
                    fontSize = 84.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text("km/h", style = MaterialTheme.typography.labelLarge)
                if (speed >= 0) {
                    LinearWavyProgressIndicator(
                        progress = { (speed / 80f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp),
                    )
                }
            }
            BatteryDial(battery)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BatteryDial(battery: Int) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(92.dp)) {
        CircularWavyProgressIndicator(
            progress = { if (battery < 0) 0f else (battery / 100f).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxSize(),
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
        )
        Text(
            text = if (battery < 0) "--" else "$battery%",
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

@Composable
private fun RideCard(state: DashUiState) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("This ride", style = MaterialTheme.typography.labelMedium)
                if (state.paused) {
                    Text("paused", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
            Text(
                String.format(Locale.ROOT, "%.2f km · %s", state.rideKm, formatDuration(state.rideSeconds)),
                style = MaterialTheme.typography.titleLarge,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Metric("Avg", String.format(Locale.ROOT, "%.1f", state.rideAverage))
                Metric("Top", state.rideTop.toString())
                Metric("Elapsed", formatDuration(state.elapsedSeconds))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Metric("0-30", state.best0to30?.let { String.format(Locale.ROOT, "%.1fs", it) } ?: "--")
                Metric("0-60", state.best0to60?.let { String.format(Locale.ROOT, "%.1fs", it) } ?: "--")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Metric("ECO", String.format(Locale.ROOT, "%.1f km / %ds", state.ecoKm, state.ecoSeconds))
                Metric("POWER", String.format(Locale.ROOT, "%.1f km / %ds", state.powerKm, state.powerSeconds))
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.Metric(label: String, value: String) {
    Column(modifier = Modifier.weight(1f)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
    }
}

@Composable
private fun HistoryContent(rides: List<RideRecord>, actions: DashActions, editable: Boolean) {
    var confirmClear by remember { mutableStateOf(false) }
    val tap = rememberTap()
    val context = LocalContext.current
    val reversed = remember(rides) { rides.asReversed() }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri -> if (uri != null) actions.exportRides(uri) }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> if (uri != null) actions.importRides(uri) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { tap { exportLauncher.launch("dashq-rides.csv") } },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Export")
                }
                OutlinedButton(
                    onClick = {
                        tap {
                            importLauncher.launch(arrayOf("text/csv", "text/*", "application/octet-stream"))
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Import")
                }
            }
        }

        if (rides.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("No rides yet", style = MaterialTheme.typography.bodyLarge)
                }
            }
        } else {
            item {
                SummaryCard(remember(rides) { LifetimeStats.from(rides) })
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Recent rides", style = MaterialTheme.typography.titleMedium)
                    if (editable) {
                        TextButton(onClick = { tap { confirmClear = true } }) {
                            Text("Clear all")
                        }
                    }
                }
            }
            items(reversed, key = { it.startedAt }, contentType = { "ride" }) { ride ->
                RideHistoryCard(
                    ride = ride,
                    editable = editable,
                    context = context,
                    onDelete = { actions.deleteRide(ride.startedAt) },
                )
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear all rides?") },
            text = { Text("This deletes ${rides.size} saved rides from this phone.") },
            confirmButton = {
                TextButton(onClick = {
                    tap { actions.clearRides() }
                    confirmClear = false
                }) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun SummaryCard(stats: LifetimeStats) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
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
private fun RideHistoryCard(ride: RideRecord, editable: Boolean, context: Context, onDelete: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                Haptics.tick(context)
                expanded = !expanded
            },
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(formatShortDate(ride.startedAt), style = MaterialTheme.typography.titleSmall)
                Text(
                    String.format(Locale.ROOT, "%.1f km · %s", ride.distanceKm, formatDuration(ride.movingSeconds)),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    DetailRow("Started", formatDate(ride.startedAt))
                    DetailRow("Ended", formatDate(ride.endedAt))
                    DetailRow("Elapsed", formatDuration(((ride.endedAt - ride.startedAt) / 1000).coerceAtLeast(0)))
                    DetailRow("Average", String.format(Locale.ROOT, "%.1f km/h", ride.averageSpeedKmh))
                    DetailRow("Top speed", "${ride.topSpeedKmh} km/h")
                    DetailRow("ECO", String.format(Locale.ROOT, "%.1f km", ride.ecoKm))
                    DetailRow("POWER", String.format(Locale.ROOT, "%.1f km", ride.powerKm))
                    DetailRow(
                        "Battery",
                        if (ride.batteryStart >= 0) "${ride.batteryStart}% → ${ride.batteryEnd}%" else "--",
                    )
                    if (editable) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                Haptics.tick(context)
                                onDelete()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error,
                            ),
                        ) {
                            Text("Delete this ride")
                        }
                    }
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
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

private fun serviceText(remainingKm: Int): String = when {
    remainingKm == -1 -> "not set"
    remainingKm <= 0 -> "DUE"
    else -> "$remainingKm km to go"
}

@Composable
private fun SettingsContent(state: DashUiState, actions: DashActions) {
    val tap = rememberTap()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        SettingsSection("Display") {
            SettingSwitch(
                title = "Debug logs",
                subtitle = "Show the BLE log console at the bottom of this page",
                checked = state.debugLogs,
                onCheckedChange = { tap { actions.setDebugLogs(it) } },
            )
        }

        SettingsSection("Navigation") {
            Text("Style", style = MaterialTheme.typography.titleSmall)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = !state.floatingNav,
                    onClick = { tap { actions.setFloatingNav(false) } },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                ) {
                    Text("Bar")
                }
                SegmentedButton(
                    selected = state.floatingNav,
                    onClick = { tap { actions.setFloatingNav(true) } },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                ) {
                    Text("Floating")
                }
            }
        }

        SettingsSection("Alerts") {
            Text("Overspeed limit", style = MaterialTheme.typography.titleSmall)
            var overspeedText by remember(state.overspeedLimit) {
                mutableStateOf(if (state.overspeedLimit > 0) state.overspeedLimit.toString() else "")
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = overspeedText,
                    onValueChange = { overspeedText = it.filter(Char::isDigit) },
                    label = { Text("km/h (blank = off)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                Button(onClick = { tap { actions.setOverspeedLimit(overspeedText.toIntOrNull() ?: 0) } }) {
                    Text("Save")
                }
            }
        }

        SettingsSection("Maintenance") {
            Text("Service interval", style = MaterialTheme.typography.titleSmall)
            var intervalText by remember(state.serviceIntervalKm) {
                mutableStateOf(state.serviceIntervalKm.toString())
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = intervalText,
                    onValueChange = { intervalText = it.filter(Char::isDigit) },
                    label = { Text("km") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                Button(onClick = { tap { intervalText.toIntOrNull()?.let(actions::setServiceInterval) } }) {
                    Text("Save")
                }
            }
            OutlinedButton(
                onClick = { tap { actions.resetService() } },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Reset service")
            }
            Text(
                "Records the current odometer as the last service point, so the reminder counts from now.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        SettingsSection("Permissions") {
            OutlinedButton(
                onClick = { tap { actions.openNotificationAccess() } },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Notification access")
            }
            Text(
                "Needed for caller info and Google Maps navigation on the cluster.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        SettingsSection("Demo") {
            Text(
                "Fills the dashboard with animated speed, battery and ride values to preview the UI. Nothing is sent to the scooter.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            var showDemoDialog by remember { mutableStateOf(false) }
            if (state.demoActive) {
                OutlinedButton(
                    onClick = { tap { actions.setDemoActive(false) } },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Stop demo")
                }
            } else {
                Button(
                    onClick = { tap { showDemoDialog = true } },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Demo")
                }
            }
            if (showDemoDialog) {
                AlertDialog(
                    onDismissRequest = { showDemoDialog = false },
                    title = { Text("Start demo?") },
                    text = {
                        Text("The dashboard will show simulated values. No data is written to the scooter.")
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            tap {
                                showDemoDialog = false
                                actions.setDemoActive(true)
                            }
                        }) {
                            Text("Start")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { tap { showDemoDialog = false } }) {
                            Text("Cancel")
                        }
                    },
                )
            }
        }

        if (state.debugLogs) {
            SettingsSection("Log console") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { tap { actions.mark() } }) { Text("Mark") }
                    OutlinedButton(onClick = { tap { actions.clearLog() } }) { Text("Clear") }
                }
                RawLog(state.rawLines)
            }
        }
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content,
            )
        }
    }
}

@Composable
private fun SettingSwitch(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(
                value,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 2,
            )
        }
    }
}

@Composable
private fun RawLog(lines: List<RawLine>) {
    val listState = rememberLazyListState()
    LaunchedEffect(lines.size) {
        if (lines.isNotEmpty()) listState.scrollToItem(lines.size - 1)
    }
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxWidth()
            .height(260.dp),
    ) {
        items(lines, key = { it.id }, contentType = { "raw" }) { line ->
            Text(
                text = line.text,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
            )
        }
    }
}

private fun formatDate(millis: Long): String = SimpleDateFormat("dd MMM yyyy, h:mm a", Locale.getDefault()).format(Date(millis))

private fun formatShortDate(millis: Long): String = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(millis))

private fun formatDuration(seconds: Long): String {
    val minutes = seconds / 60
    val rest = seconds % 60
    return String.format(Locale.ROOT, "%dm %02ds", minutes, rest)
}
