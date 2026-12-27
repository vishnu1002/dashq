package dev.dashq.phone.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

@Composable
fun SettingsContent(state: DashUiState, actions: DashActions) {
    val tap = rememberTap()
    Column(
        modifier =
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "SETTINGS",
                style = MaterialTheme.typography.headlineLarge.copy(fontFamily = BarlowDisplay),
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (state.demoActive) {
                StatusPill(text = "Demo running", dotColor = DashColors.Online)
            } else {
                StatusPill(text = "Demo off", dotColor = MaterialTheme.colorScheme.onSurfaceVariant, textColor = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        SettingsSection("Alerts") {
            Text("Overspeed limit", style = MaterialTheme.typography.titleSmall)
            var overspeedText by
                remember(state.overspeedLimit) {
                    mutableStateOf(if (state.overspeedLimit > 0) state.overspeedLimit.toString() else "")
                }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = overspeedText,
                    onValueChange = { overspeedText = it.filter(Char::isDigit) },
                    placeholder = { Text("Off", style = MaterialTheme.typography.bodyLarge) },
                    suffix = { Text("km/h", style = MaterialTheme.typography.labelMedium) },
                    singleLine = true,
                    textStyle =
                    MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                    ),
                    shape = RoundedCornerShape(16.dp),
                    colors = dashTextFieldColors(),
                    modifier = Modifier.weight(1f),
                )
                SaveButton(onClick = { tap { actions.setOverspeedLimit(overspeedText.toIntOrNull() ?: 0) } })
            }
            Text(
                "Blank turns the overspeed alert off.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        SettingsSection("Maintenance") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Service interval", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = serviceStatusText(state.serviceRemainingKm),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            var intervalText by
                remember(state.serviceIntervalKm) { mutableStateOf(state.serviceIntervalKm.toString()) }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = intervalText,
                    onValueChange = { intervalText = it.filter(Char::isDigit) },
                    suffix = { Text("km", style = MaterialTheme.typography.labelMedium) },
                    singleLine = true,
                    textStyle =
                    MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                    ),
                    shape = RoundedCornerShape(16.dp),
                    colors = dashTextFieldColors(),
                    modifier = Modifier.weight(1f),
                )
                SaveButton(
                    onClick = {
                        tap { intervalText.toIntOrNull()?.let(actions::setServiceInterval) }
                    },
                )
            }
            OutlinedButton(
                onClick = { tap { actions.resetService() } },
                modifier = Modifier.fillMaxWidth().height(44.dp),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White.copy(alpha = 0.85f)),
                contentPadding = PaddingValues(horizontal = 14.dp),
            ) {
                Icon(Icons.Rounded.Build, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Reset service", style = MaterialTheme.typography.labelLarge)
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
                modifier = Modifier.fillMaxWidth().height(44.dp),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                contentPadding = PaddingValues(horizontal = 14.dp),
            ) {
                Icon(Icons.Rounded.Notifications, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Notification access", style = MaterialTheme.typography.labelLarge)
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
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                    contentPadding = PaddingValues(horizontal = 14.dp),
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Stop demo", style = MaterialTheme.typography.labelLarge)
                }
            } else {
                Button(
                    onClick = { tap { showDemoDialog = true } },
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(),
                    contentPadding = PaddingValues(horizontal = 14.dp),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Demo", style = MaterialTheme.typography.labelLarge)
                }
            }
            if (showDemoDialog) {
                DashAlertDialog(
                    title = "Start demo?",
                    text = "The dashboard will show simulated values. No data is written to the scooter.",
                    confirmLabel = "Start",
                    onConfirm = {
                        tap {
                            showDemoDialog = false
                            actions.setDemoActive(true)
                        }
                    },
                    onDismiss = { showDemoDialog = false },
                )
            }
        }

        SettingsSection("Debug logs") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Debug logs", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Show the BLE log console",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = state.debugLogs,
                    onCheckedChange = { tap { actions.setDebugLogs(it) } },
                    colors =
                    SwitchDefaults.colors(
                        checkedThumbColor = Color.Black,
                        checkedTrackColor = Color.White,
                        checkedBorderColor = Color.Transparent,
                        uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        uncheckedTrackColor = Color.White.copy(alpha = 0.10f),
                        uncheckedBorderColor = MaterialTheme.colorScheme.outline,
                    ),
                )
            }
            if (state.debugLogs) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Log console",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { tap { actions.mark() } },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(34.dp),
                        ) {
                            Icon(Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Mark", style = MaterialTheme.typography.labelLarge, fontSize = 10.sp)
                        }
                        OutlinedButton(
                            onClick = { tap { actions.clearLog() } },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            colors =
                            ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(34.dp),
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Clear", style = MaterialTheme.typography.labelLarge, fontSize = 10.sp)
                        }
                    }
                }
                RawLog(state.rawLines)
            }
        }
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            letterSpacing = 0.16.em,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        TftCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
        }
    }
}

@Composable
private fun SaveButton(onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.height(56.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(),
        contentPadding = PaddingValues(horizontal = 14.dp),
    ) {
        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text("Save", style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun ButtonDefaults.buttonColors() = ButtonDefaults.buttonColors(
    containerColor = Color.White,
    contentColor = Color.Black,
)

private fun serviceStatusText(remainingKm: Int): String = when {
    remainingKm == -1 -> "not set"
    remainingKm <= 0 -> "DUE"
    else -> "$remainingKm km to go"
}

@Composable
private fun RawLog(lines: List<RawLine>) {
    val listState = rememberLazyListState()
    LaunchedEffect(lines.size) {
        if (lines.isNotEmpty()) listState.scrollToItem(lines.size - 1)
    }
    LazyColumn(
        state = listState,
        modifier =
        Modifier
            .fillMaxWidth()
            .height(240.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        items(lines, key = { it.id }, contentType = { "raw" }) { line ->
            Text(
                text = line.text,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
