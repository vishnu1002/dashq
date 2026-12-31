package dev.dashq.phone.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import java.util.Locale

@Composable
fun RideDetailsContent(
    state: DashUiState,
    actions: DashActions,
    selectedTrip: Int,
    onSelectTrip: (Int) -> Unit,
    riderName: String,
    onClose: () -> Unit,
) {
    Column(
        modifier =
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SheetHeader(
            clusterName = state.clusterName,
            riderName = riderName,
            onClose = onClose,
        )
        ThisRideCard(state = state)
        VehicleSpecsRow(state = state)
        TripMetersCard(
            state = state,
            selectedTrip = selectedTrip,
            onSelectTrip = onSelectTrip,
            actions = actions,
        )
        ConnectionButton(state = state, actions = actions)
    }
}

@Composable
private fun SheetHeader(clusterName: String, riderName: String, onClose: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Ride details",
                style = MaterialTheme.typography.titleLarge,
                fontSize = 18.sp,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Cluster ${clusterName.ifBlank { "--" }} · Rider: ${riderName.ifBlank { "dashq" }}",
                style = MaterialTheme.typography.bodySmall,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Surface(
            onClick = onClose,
            shape = CircleShape,
            color = Color.White.copy(alpha = 0.10f),
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            Text(
                text = "Done",
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                style = MaterialTheme.typography.labelLarge,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ConnectionButton(state: DashUiState, actions: DashActions) {
    val tap = rememberTap()
    val busy = isLinkBusy(state.link)
    val active = isLinkConnected(state.link) || busy
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (busy) {
                LoadingIndicator(modifier = Modifier.size(32.dp))
                Spacer(modifier = Modifier.width(10.dp))
            }
            Text(
                text = state.link.ifBlank { "Idle" }.removeSuffix("..."),
                style = MaterialTheme.typography.bodyMedium,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Button(
            onClick = { tap { if (active) actions.disconnect() else actions.connect() } },
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = CircleShape,
            border = if (active) BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else null,
            colors =
            if (active) {
                ButtonDefaults.buttonColors(
                    containerColor = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                )
            } else {
                ButtonDefaults.buttonColors()
            },
            contentPadding = PaddingValues(horizontal = 16.dp),
        ) {
            Text(
                text = if (active) "Disconnect" else "Connect",
                style = MaterialTheme.typography.labelLarge,
                fontSize = 16.sp,
            )
        }
    }
}

@Composable
private fun ThisRideCard(state: DashUiState) {
    val accent = modeAccentColor(state.mode)
    InnerCard(
        fill = MaterialTheme.colorScheme.surfaceContainerLow,
        borderColor = MaterialTheme.colorScheme.outlineVariant,
        padding = PaddingValues(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "THIS RIDE",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                letterSpacing = 0.10.em,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (state.paused) {
                    Text(
                        text = "PAUSED",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text =
                    String.format(
                        Locale.ROOT,
                        "%.2f km · %s",
                        state.rideKm,
                        formatDuration(state.rideSeconds),
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
            }
        }
        Text(
            text = "Elapsed ${formatDuration(state.elapsedSeconds)}",
            style = MaterialTheme.typography.bodySmall,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            MetricTile(
                label = "Avg",
                value = String.format(Locale.ROOT, "%.1f", state.rideAverage),
                modifier = Modifier.weight(1f),
            )
            MetricTile(
                label = "Top",
                value = state.rideTop.toString(),
                modifier = Modifier.weight(1f),
            )
            MetricTile(
                label = "0-30",
                value = state.best0to30?.let { String.format(Locale.ROOT, "%.1fs", it) } ?: "--",
                modifier = Modifier.weight(1f),
            )
            MetricTile(
                label = "0-60",
                value = state.best0to60?.let { String.format(Locale.ROOT, "%.1fs", it) } ?: "--",
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ModeStat(
                label = "ECO",
                value = String.format(Locale.ROOT, "%.2f km / %ds", state.ecoKm, state.ecoSeconds),
                color = DashColors.Eco,
                modifier = Modifier.weight(1f),
            )
            ModeStat(
                label = "POWER",
                value = String.format(Locale.ROOT, "%.2f km / %ds", state.powerKm, state.powerSeconds),
                color = DashColors.Power,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ModeStat(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Row(
        modifier =
        modifier
            .background(Color.Black.copy(alpha = 0.30f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = color,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 12.sp,
            fontWeight = FontWeight.Normal,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            letterSpacing = 0.em,
            maxLines = 1,
        )
    }
}

@Composable
private fun VehicleSpecsRow(state: DashUiState) {
    val efficiencyValue: String
    val efficiencySub: String
    when {
        state.kmPerPercent >= 0 -> {
            efficiencyValue = String.format(Locale.ROOT, "%.2f km/%%", state.kmPerPercent)
            efficiencySub =
                if (state.projectedRangeKm >= 0) {
                    String.format(Locale.ROOT, "full %.0f km", state.projectedRangeKm)
                } else {
                    "average"
                }
        }

        state.projectedRangeKm >= 0 -> {
            efficiencyValue = String.format(Locale.ROOT, "~%.0f km", state.projectedRangeKm)
            efficiencySub = "full range"
        }

        else -> {
            efficiencyValue = "--"
            efficiencySub = "insufficient data"
        }
    }
    val limitValue = if (state.overspeedLimit > 0) "${state.overspeedLimit} km/h" else "Off"
    val limitSub = if (state.overspeedLimit > 0) "alert limit" else "alerts off"
    val serviceValue =
        when {
            state.serviceRemainingKm == -1 -> "not set"
            state.serviceRemainingKm <= 0 -> "DUE"
            else -> "${state.serviceRemainingKm} km"
        }
    val serviceSub = if (state.serviceRemainingKm == -1) "reminder" else "to service"

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SpecTile(
            label = "Efficiency",
            value = efficiencyValue,
            sub = efficiencySub,
            modifier = Modifier.weight(1f),
        )
        SpecTile(
            label = "Speed Limit",
            value = limitValue,
            sub = limitSub,
            modifier = Modifier.weight(1f),
        )
        SpecTile(
            label = "Service",
            value = serviceValue,
            sub = serviceSub,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun SpecTile(label: String, value: String, sub: String, modifier: Modifier = Modifier) {
    InnerCard(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        padding = PaddingValues(11.dp),
        fill = MaterialTheme.colorScheme.surfaceContainerLow,
        borderColor = MaterialTheme.colorScheme.outlineVariant,
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = sub,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 11.sp,
            fontWeight = FontWeight.Normal,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            letterSpacing = 0.em,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TripMetersCard(
    state: DashUiState,
    selectedTrip: Int,
    onSelectTrip: (Int) -> Unit,
    actions: DashActions,
) {
    val tap = rememberTap()
    var pendingReset by rememberSaveable { mutableIntStateOf(0) }

    InnerCard(
        fill = MaterialTheme.colorScheme.surfaceContainerLow,
        borderColor = MaterialTheme.colorScheme.outlineVariant,
        padding = PaddingValues(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "TRIP METERS",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                letterSpacing = 0.10.em,
            )
            TextButton(
                onClick = { tap { pendingReset = selectedTrip } },
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
            ) {
                Text(
                    text = "Reset Trip",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = selectedTrip == 1,
                onClick = { tap { onSelectTrip(1) } },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                modifier = Modifier.weight(1f).height(56.dp),
                label = { TripSegmentLabel(trip = 1, km = state.tripA) },
            )
            SegmentedButton(
                selected = selectedTrip == 2,
                onClick = { tap { onSelectTrip(2) } },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                modifier = Modifier.weight(1f).height(56.dp),
                label = { TripSegmentLabel(trip = 2, km = state.tripB) },
            )
        }
    }

    if (pendingReset != 0) {
        DashAlertDialog(
            title = "Reset Trip ${if (pendingReset == 2) "B" else "A"}?",
            text = "This sends a reset command to the scooter's cluster.",
            confirmLabel = "Reset",
            onConfirm = {
                tap {
                    actions.resetTrip(pendingReset)
                    pendingReset = 0
                }
            },
            onDismiss = { pendingReset = 0 },
        )
    }
}

@Composable
private fun TripSegmentLabel(trip: Int, km: Double) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = "TRIP ${if (trip == 2) "B" else "A"}",
            style = MaterialTheme.typography.labelMedium,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.08.em,
        )
        Text(
            text = String.format(Locale.ROOT, "%.1f km", km),
            style = MaterialTheme.typography.titleSmall,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}

private fun isLinkConnected(link: String): Boolean = link.equals("connected", true) ||
    link.contains("ready", true) ||
    link.contains("awake", true)

private fun isLinkBusy(link: String): Boolean = link.contains("Waiting", true) ||
    link.contains("Connecting", true) ||
    link.contains("Scanning", true) ||
    link.contains("Pairing", true)
