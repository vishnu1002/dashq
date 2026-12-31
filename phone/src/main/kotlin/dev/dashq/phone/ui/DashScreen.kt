package dev.dashq.phone.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import dev.dashq.phone.data.sampleRides
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val TAB_DASHBOARD = 0
private const val TAB_HISTORY = 1
private const val TAB_SETTINGS = 2

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashScreen(state: DashUiState, actions: DashActions) {
    var tab by rememberSaveable { mutableStateOf(TAB_DASHBOARD) }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    var selectedTrip by rememberSaveable { mutableIntStateOf(1) }
    var riderName by rememberSaveable { mutableStateOf("dashq") }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    LaunchedEffect(state.tripSelected) {
        if (state.tripSelected in 1..2) {
            selectedTrip = state.tripSelected
        }
    }

    LaunchedEffect(state.demoActive) {
        if (state.demoActive) {
            var tick = 0
            while (true) {
                DashCompose.stepDemo(tick++)
                delay(40)
            }
        }
    }

    DashFullscreen(enabled = tab == TAB_DASHBOARD)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            DashNavigationBar(
                selected = tab,
                onSelect = { tab = it },
                onDashLongClick = {
                    if (tab == TAB_DASHBOARD) sheetOpen = true else tab = TAB_DASHBOARD
                },
            )
        },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when (tab) {
                TAB_HISTORY ->
                    HistoryContent(
                        rides = if (state.demoActive) remember { sampleRides() } else state.rides,
                        actions = actions,
                        editable = !state.demoActive,
                        onOpenSettings = { tab = TAB_SETTINGS },
                    )

                TAB_SETTINGS -> SettingsContent(state, actions, riderName, { riderName = it })

                else -> DashboardContent(state = state, selectedTrip = selectedTrip)
            }

            state.message?.let { message ->
                AppMessage(
                    message = message,
                    onDismiss = { actions.dismissMessage(message.id) },
                    modifier =
                    Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
    }

    if (sheetOpen) {
        ModalBottomSheet(
            onDismissRequest = { sheetOpen = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            RideDetailsContent(
                state = state,
                actions = actions,
                selectedTrip = selectedTrip,
                onSelectTrip = { selectedTrip = it },
                riderName = riderName,
                onClose = {
                    scope.launch {
                        sheetState.hide()
                        sheetOpen = false
                    }
                },
            )
        }
    }
}

@Composable
private fun DashFullscreen(enabled: Boolean) {
    val view = LocalView.current
    DisposableEffect(enabled) {
        val window = view.context.findActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        if (controller != null) {
            if (enabled) {
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.statusBars())
            } else {
                controller.show(WindowInsetsCompat.Type.statusBars())
            }
        }
        onDispose {
            if (enabled) controller?.show(WindowInsetsCompat.Type.statusBars())
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DashNavigationBar(
    selected: Int,
    onSelect: (Int) -> Unit,
    onDashLongClick: () -> Unit,
) {
    NavigationBar {
        NavDest.entries.forEach { dest ->
            val isSelected = selected == dest.tab
            val isDash = dest.tab == TAB_DASHBOARD
            NavBarEntry(
                selected = isSelected,
                label = dest.label,
                selectedIcon = dest.filled,
                unselectedIcon = dest.outlined,
                onClick = { onSelect(dest.tab) },
                onLongClick = if (isDash) onDashLongClick else null,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RowScope.NavBarEntry(
    selected: Boolean,
    label: String,
    selectedIcon: ImageVector,
    unselectedIcon: ImageVector,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val interactionSource = remember { MutableInteractionSource() }
    val colors = MaterialTheme.colorScheme
    val clickModifier =
        if (onLongClick != null) {
            Modifier.combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    Haptics.tick(context)
                    onClick()
                },
                onLongClick = {
                    Haptics.tick(context)
                    onLongClick()
                },
                onLongClickLabel = "Ride details",
            )
        } else {
            Modifier.combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    Haptics.tick(context)
                    onClick()
                },
            )
        }

    Column(
        modifier =
        Modifier
            .weight(1f)
            .then(clickModifier)
            .padding(vertical = 8.dp)
            .semantics { this.selected = selected },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (selected) colors.secondaryContainer else androidx.compose.ui.graphics.Color.Transparent,
        ) {
            Box(
                modifier =
                Modifier
                    .width(56.dp)
                    .height(32.dp)
                    .indication(interactionSource, ripple()),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (selected) selectedIcon else unselectedIcon,
                    contentDescription = label,
                    tint = if (selected) colors.onSecondaryContainer else colors.onSurfaceVariant,
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) colors.onSurface else colors.onSurfaceVariant,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@Composable
private fun AppMessage(message: UiMessage, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    var visible by remember(message.id) { mutableStateOf(false) }
    LaunchedEffect(message.id) {
        visible = true
        delay(2600)
        onDismiss()
    }
    if (visible) {
        Surface(
            modifier = modifier,
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.inverseSurface,
            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            tonalElevation = 6.dp,
            shadowElevation = 4.dp,
        ) {
            Text(
                text = message.text,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
