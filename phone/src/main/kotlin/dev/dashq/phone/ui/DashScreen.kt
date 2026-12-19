package dev.dashq.phone.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.dashq.phone.data.RideRecord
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
            FloatingNavigation(selected = tab, onSelect = { tab = it })
        },
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            when (tab) {
                TAB_HISTORY -> HistoryContent(state.rides)
                TAB_SETTINGS -> SettingsContent(state, actions)
                else -> DashboardContent(state, actions)
            }
        }
    }
}

private fun isBusy(link: String): Boolean =
    link.contains("Waiting", true) || link.contains("Connecting", true) ||
        link.contains("Scanning", true) || link.contains("Pairing", true)

@Composable
private fun FloatingNavigation(selected: Int, onSelect: (Int) -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp, vertical = 14.dp),
    ) {
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation = 3.dp,
            shadowElevation = 6.dp,
        ) {
            NavigationBar(containerColor = Color.Transparent) {
                NavigationBarItem(
                    selected = selected == TAB_DASHBOARD,
                    onClick = { onSelect(TAB_DASHBOARD) },
                    icon = { Text("⌂", modifier = Modifier.clearAndSetSemantics {}) },
                    label = { Text("Dash") },
                )
                NavigationBarItem(
                    selected = selected == TAB_HISTORY,
                    onClick = { onSelect(TAB_HISTORY) },
                    icon = { Text("⏱", modifier = Modifier.clearAndSetSemantics {}) },
                    label = { Text("History") },
                )
                NavigationBarItem(
                    selected = selected == TAB_SETTINGS,
                    onClick = { onSelect(TAB_SETTINGS) },
                    icon = { Text("⚙", modifier = Modifier.clearAndSetSemantics {}) },
                    label = { Text("Settings") },
                )
            }
        }
    }
}

@Composable
private fun DashboardContent(state: DashUiState, actions: DashActions) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SpeedHero(speed = state.speed, battery = state.battery)

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("Range", if (state.range >= 0) String.format(Locale.ROOT, "%.1f km", state.range) else "--", Modifier.weight(1f))
            StatCard("Odometer", if (state.odometer >= 0) String.format(Locale.ROOT, "%.1f km", state.odometer) else "--", Modifier.weight(1f))
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("Trip", state.trip, Modifier.weight(1f))
            StatCard("Mode", state.mode, Modifier.weight(1f))
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("Ignition", state.ignition?.let { if (it) "ON" else "OFF" } ?: "--", Modifier.weight(1f))
            StatCard("b11 / b12", "${if (state.lock >= 0) state.lock else "--"} / ${if (state.trunk >= 0) state.trunk else "--"}", Modifier.weight(1f))
        }

        RideCard(
            km = state.rideKm,
            seconds = state.rideSeconds,
            average = state.rideAverage,
            top = state.rideTop,
        )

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

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = actions::connect, modifier = Modifier.weight(1f)) {
                Text("Connect")
            }
            OutlinedButton(onClick = actions::disconnect, modifier = Modifier.weight(1f)) {
                Text("Disconnect")
            }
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
            Button(onClick = { actions.sendRiderName(riderName) }) {
                Text("Send")
            }
        }

        if (state.debugLogs) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = actions::mark) { Text("Mark") }
                OutlinedButton(onClick = actions::clearLog) { Text("Clear log") }
            }

            Text("Raw frames", style = MaterialTheme.typography.titleMedium)
            RawLog(state.rawLines)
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
private fun RideCard(km: Double, seconds: Long, average: Double, top: Int) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text("This ride", style = MaterialTheme.typography.labelMedium)
            Text(
                String.format(Locale.ROOT, "%.2f km · %d s", km, seconds),
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                String.format(Locale.ROOT, "Avg %.1f km/h · Top %d km/h", average, top),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun HistoryContent(rides: List<RideRecord>) {
    if (rides.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No rides yet", style = MaterialTheme.typography.bodyLarge)
        }
        return
    }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(rides.asReversed()) { ride ->
            RideHistoryCard(ride)
        }
    }
}

@Composable
private fun RideHistoryCard(ride: RideRecord) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(formatDate(ride.startedAt), style = MaterialTheme.typography.titleMedium)
            Text(
                String.format(Locale.ROOT, "%.2f km · %s", ride.distanceKm, formatDuration(ride.movingSeconds)),
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                String.format(Locale.ROOT, "Avg %.1f km/h · Top %d km/h", ride.averageSpeedKmh, ride.topSpeedKmh),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                String.format(
                    Locale.ROOT,
                    "ECO %.1f km · POWER %.1f km · %s",
                    ride.ecoKm,
                    ride.powerKm,
                    if (ride.batteryStart >= 0) "battery ${ride.batteryStart}% → ${ride.batteryEnd}%" else "battery --",
                ),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

private fun serviceText(remainingKm: Int): String = when {
    remainingKm == -1 -> "not set"
    remainingKm <= 0 -> "DUE"
    else -> "$remainingKm km to go"
}

@Composable
private fun SettingsContent(state: DashUiState, actions: DashActions) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Debug logs", style = MaterialTheme.typography.titleMedium)
                Text("Show raw BLE frames and Mark/Clear controls", style = MaterialTheme.typography.bodySmall)
            }
            Switch(checked = state.debugLogs, onCheckedChange = actions::setDebugLogs)
        }

        Text("Overspeed alert", style = MaterialTheme.typography.titleMedium)
        var overspeedText by remember(state.overspeedLimit) {
            mutableStateOf(if (state.overspeedLimit > 0) state.overspeedLimit.toString() else "")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = overspeedText,
                onValueChange = { overspeedText = it.filter(Char::isDigit) },
                label = { Text("Limit km/h (blank = off)") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Button(onClick = { actions.setOverspeedLimit(overspeedText.toIntOrNull() ?: 0) }) {
                Text("Save")
            }
        }

        Text("Service reminder", style = MaterialTheme.typography.titleMedium)
        var intervalText by remember(state.serviceIntervalKm) {
            mutableStateOf(state.serviceIntervalKm.toString())
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = intervalText,
                onValueChange = { intervalText = it.filter(Char::isDigit) },
                label = { Text("Interval km") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Button(onClick = { intervalText.toIntOrNull()?.let(actions::setServiceInterval) }) {
                Text("Save")
            }
        }
        OutlinedButton(onClick = actions::resetService, modifier = Modifier.fillMaxWidth()) {
            Text("Reset service (odometer now)")
        }

        OutlinedButton(
            onClick = actions::openNotificationAccess,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Notification access")
        }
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
private fun RawLog(lines: List<String>) {
    val listState = rememberLazyListState()
    LaunchedEffect(lines.size) {
        if (lines.isNotEmpty()) listState.scrollToItem(lines.size - 1)
    }
    Card(modifier = Modifier.fillMaxWidth()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .height(240.dp)
                .padding(8.dp),
        ) {
            items(lines) { line ->
                Text(
                    text = line,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                )
            }
        }
    }
}

private fun formatDate(millis: Long): String =
    SimpleDateFormat("dd MMM yyyy, h:mm a", Locale.getDefault()).format(Date(millis))

private fun formatDuration(seconds: Long): String {
    val minutes = seconds / 60
    val rest = seconds % 60
    return String.format(Locale.ROOT, "%dm %02ds", minutes, rest)
}
