package dev.dashq.phone.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashScreen(state: DashUiState, actions: DashActions) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("dashq", fontWeight = FontWeight.Bold) },
                actions = {
                    AssistChip(onClick = {}, label = { Text(state.link) })
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SpeedHero(state.speed)

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard("Battery", if (state.battery >= 0) "${state.battery}%" else "--", Modifier.weight(1f))
                StatCard(
                    "Range",
                    if (state.range >= 0) String.format(Locale.ROOT, "%.1f km", state.range) else "--",
                    Modifier.weight(1f),
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard(
                    "Odometer",
                    if (state.odometer >= 0) String.format(Locale.ROOT, "%.1f km", state.odometer) else "--",
                    Modifier.weight(1f),
                )
                StatCard("Trip", state.trip, Modifier.weight(1f))
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard("Mode", state.mode, Modifier.weight(1f))
                StatCard(
                    "Ignition",
                    state.ignition?.let { if (it) "ON" else "OFF" } ?: "--",
                    Modifier.weight(1f),
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard("b11", if (state.lock >= 0) state.lock.toString() else "--", Modifier.weight(1f))
                StatCard("b12", if (state.trunk >= 0) state.trunk.toString() else "--", Modifier.weight(1f))
            }

            StatCard(
                "This ride",
                String.format(Locale.ROOT, "%.2f km · %d s", state.rideKm, state.rideSeconds),
                Modifier.fillMaxWidth(),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard("Avg", String.format(Locale.ROOT, "%.1f km/h", state.rideAverage), Modifier.weight(1f))
                StatCard("Top", "${state.rideTop} km/h", Modifier.weight(1f))
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = actions::connect, modifier = Modifier.weight(1f)) {
                    Text("Connect")
                }
                OutlinedButton(onClick = actions::disconnect, modifier = Modifier.weight(1f)) {
                    Text("Disconnect")
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = actions::mark) { Text("Mark") }
                OutlinedButton(onClick = actions::clearLog) { Text("Clear log") }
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

            OutlinedButton(
                onClick = actions::openNotificationAccess,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Notification access")
            }

            Text("Raw frames", style = MaterialTheme.typography.titleMedium)
            RawLog(state.rawLines)
        }
    }
}

@Composable
private fun SpeedHero(speed: Int) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = if (speed < 0) "--" else speed.toString(),
                fontSize = 72.sp,
                fontWeight = FontWeight.Bold,
            )
            Text("km/h", style = MaterialTheme.typography.labelLarge)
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
