package dev.dashq.phone.ui

import android.net.Uri
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import dev.dashq.phone.data.RideRecord
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DashScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val actions = FakeActions()

    private fun setContent(state: DashUiState) {
        compose.setContent {
            DashTheme {
                DashScreen(state, actions)
            }
        }
    }

    @Test
    fun speedBatteryAndRangeAreShown() {
        setContent(DashUiState(speed = 42, battery = 97, range = 102.0, odometer = 18177.1))

        compose.onNodeWithText("42").assertExists()
        compose.onNodeWithText("97%").assertExists()
        compose.onNodeWithText("102.0 km").assertExists()
    }

    @Test
    fun debugLogIsHiddenByDefault() {
        setContent(DashUiState(rawLines = listOf(RawLine(1, "5A100002C60E"))))

        compose.onNodeWithText("Settings").performClick()

        compose.onNodeWithText("Log console").assertDoesNotExist()
    }

    @Test
    fun debugLogIsShownWhenEnabled() {
        setContent(DashUiState(debugLogs = true, rawLines = listOf(RawLine(1, "5A100002C60E"))))

        compose.onNodeWithText("Settings").performClick()
        compose.onAllNodes(hasScrollAction())[0].performScrollToNode(hasText("Log console"))

        compose.onNodeWithText("Log console").assertExists()
        compose.onNodeWithText("5A100002C60E").assertExists()
    }

    @Test
    fun historyRowExpandsIntoDetails() {
        val ride = RideRecord(
            startedAt = 1_700_000_000_000,
            endedAt = 1_700_002_400_000,
            distanceKm = 12.0,
            movingSeconds = 2400,
            averageSpeedKmh = 18.0,
            topSpeedKmh = 44,
            ecoKm = 8.0,
            powerKm = 4.0,
            batteryStart = 90,
            batteryEnd = 78,
        )
        setContent(DashUiState(rides = listOf(ride)))

        compose.onNodeWithText("History").performClick()
        compose.onNodeWithText("Recent rides").assertExists()
        compose.onNodeWithText("Average").assertDoesNotExist()

        compose.onNode(hasText("12.0 km · 40m 00s") and hasClickAction()).performClick()

        compose.onNodeWithText("Average").assertExists()
        compose.onNodeWithText("44 km/h").assertExists()
    }

    @Test
    fun settingsToggleUpdatesDebugLogs() {
        setContent(DashUiState(debugLogs = false))

        compose.onNodeWithText("Settings").performClick()
        compose.onNode(isToggleable()).performClick()

        assertEquals(true, actions.debugLogs)
    }
}

private class FakeActions : DashActions {
    var debugLogs: Boolean? = null

    override fun connect() = Unit
    override fun disconnect() = Unit
    override fun clearLog() = Unit
    override fun mark() = Unit
    override fun sendRiderName(name: String) = Unit
    override fun openNotificationAccess() = Unit
    override fun setDebugLogs(enabled: Boolean) {
        debugLogs = enabled
    }

    override fun setFloatingNav(enabled: Boolean) = Unit

    override fun setOverspeedLimit(kmh: Int) = Unit
    override fun setServiceInterval(km: Int) = Unit
    override fun resetService() = Unit
    override fun setDemoActive(active: Boolean) = Unit
    override fun resetTrip(trip: Int) = Unit
    override fun deleteRide(startedAt: Long) = Unit
    override fun clearRides() = Unit
    override fun exportRides(uri: Uri) = Unit
    override fun importRides(uri: Uri) = Unit
}
