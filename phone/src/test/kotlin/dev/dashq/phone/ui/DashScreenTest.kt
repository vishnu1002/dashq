package dev.dashq.phone.ui

import android.net.Uri
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import dev.dashq.phone.data.RideRecord
import dev.dashq.phone.data.SpeedSample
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

    private fun ride(
        startedAt: Long,
        km: Double = 12.0,
        movingSeconds: Long = 2400,
        withSamples: Boolean = true,
    ) = RideRecord(
        startedAt = startedAt,
        endedAt = startedAt + 2_750_000L,
        distanceKm = km,
        movingSeconds = movingSeconds,
        averageSpeedKmh = 19.5,
        topSpeedKmh = 59,
        ecoKm = 10.8,
        powerKm = 3.0,
        batteryStart = 68,
        batteryEnd = 55,
        speedSamples =
        if (withSamples) {
            listOf(
                SpeedSample(0, 0),
                SpeedSample(600, 34),
                SpeedSample(1500, 59),
                SpeedSample(2700, 0),
            )
        } else {
            emptyList()
        },
    )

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
    fun settingsHasNoNavigationStyleChoice() {
        setContent(DashUiState())

        compose.onNodeWithText("Settings").performClick()

        compose.onNodeWithText("Floating").assertDoesNotExist()
        compose.onNodeWithText("Navigation").assertDoesNotExist()
        compose.onNodeWithText("History").assertExists()
    }

    @Test
    fun historyGroupsRidesByDayAndUsesDayAccordions() {
        val now = System.currentTimeMillis()
        val today = ride(now - 30 * 60_000L)
        val yesterday = ride(now - 26 * 60 * 60_000L, km = 8.4, movingSeconds = 1800)
        val todayHeading = groupRidesByDay(listOf(today), now).single().heading
        val yesterdayHeading = groupRidesByDay(listOf(yesterday), now).single().heading
        setContent(DashUiState(rides = listOf(yesterday, today)))

        compose.onNodeWithText("History").performClick()

        compose.onNodeWithText(todayHeading).assertExists()
        compose.onNodeWithText("Recent rides").assertDoesNotExist()
        compose.onNodeWithText("Clear all").assertDoesNotExist()
        compose.onNodeWithText("12.0 km · 40m 00s").assertExists()

        compose.onAllNodes(hasScrollAction())[0].performScrollToNode(hasText(yesterdayHeading))
        compose.onNodeWithText(yesterdayHeading).assertExists()
        compose.onNodeWithText("8.4 km · 30m 00s").assertDoesNotExist()

        compose.onNodeWithText(yesterdayHeading).performClick()
        compose.onNodeWithText("8.4 km · 30m 00s").assertExists()

        compose.onAllNodes(hasScrollAction())[0].performScrollToNode(hasText(todayHeading))
        compose.onNodeWithText(todayHeading).performClick()
        compose.onNodeWithText("12.0 km · 40m 00s").assertDoesNotExist()
    }

    @Test
    fun rideDetailsShowTheRequestedMetricsAndTimeline() {
        val startedAt = System.currentTimeMillis() - 60 * 60_000L
        val today = ride(startedAt)
        setContent(DashUiState(rides = listOf(today)))

        compose.onNodeWithText("History").performClick()
        compose.onNodeWithText(formatClockTime(startedAt)).performClick()

        compose.onNodeWithText("Started").assertExists()
        compose.onNodeWithText("Ended").assertExists()
        compose.onNodeWithText("Elapsed").assertExists()
        compose.onNodeWithText("45m 50s").assertExists()
        compose.onNodeWithText("Average Speed").assertExists()
        compose.onNodeWithText("19.5 km/h").assertExists()
        compose.onNodeWithText("Top Speed").assertExists()
        compose.onNodeWithText("59 km/h").assertExists()
        compose.onNodeWithText("ECO").assertExists()
        compose.onNodeWithText("10.8 km").assertExists()
        compose.onNodeWithText("POWER").assertExists()
        compose.onNodeWithText("3.0 km").assertExists()
        compose.onNodeWithText("Battery").assertExists()
        compose.onNodeWithText("68% → 55%").assertExists()
        compose.onNodeWithContentDescription("Speed graph", substring = true).assertExists()
    }

    @Test
    fun oldRideWithoutSamplesExplainsMissingTimeline() {
        val startedAt = System.currentTimeMillis() - 60 * 60_000L
        setContent(DashUiState(rides = listOf(ride(startedAt, withSamples = false))))

        compose.onNodeWithText("History").performClick()
        compose.onNodeWithText(formatClockTime(startedAt)).performClick()

        compose.onNodeWithText("No speed timeline recorded for this ride.").assertExists()
    }

    @Test
    fun deleteLivesInRideMenuAndNeedsConfirmation() {
        val startedAt = System.currentTimeMillis() - 60 * 60_000L
        setContent(DashUiState(rides = listOf(ride(startedAt))))

        compose.onNodeWithText("History").performClick()
        compose.onNodeWithContentDescription("Ride options").performClick()
        compose.onNodeWithText("Delete this ride").performClick()

        compose.onNodeWithText("Delete this ride?").assertExists()
        assertEquals(null, actions.deletedStart)
        compose.onNodeWithText("Delete").performClick()
        assertEquals(startedAt, actions.deletedStart)
    }

    @Test
    fun exportAndImportLiveInTheTopThreeDotMenu() {
        val startedAt = System.currentTimeMillis() - 60 * 60_000L
        setContent(DashUiState(rides = listOf(ride(startedAt))))

        compose.onNodeWithText("History").performClick()

        compose.onNodeWithText("Export").assertDoesNotExist()
        compose.onNodeWithText("Import").assertDoesNotExist()
        compose.onNodeWithContentDescription("History options").performClick()
        compose.onNodeWithText("Export rides").assertExists()
        compose.onNodeWithText("Import rides").assertExists()
    }

    @Test
    fun settingsToggleUpdatesDebugLogs() {
        setContent(DashUiState(debugLogs = false))

        compose.onNodeWithText("Settings").performClick()
        compose.onNode(isToggleable()).performScrollTo().performClick()

        assertEquals(true, actions.debugLogs)
    }

    @Test
    fun appMessageShowsItsTextWithoutAnIcon() {
        setContent(DashUiState(message = UiMessage(7, "Exported 3 rides")))

        compose.onNodeWithText("Exported 3 rides").assertExists()
    }
}

private class FakeActions : DashActions {
    var debugLogs: Boolean? = null
    var deletedStart: Long? = null

    override fun connect() = Unit

    override fun disconnect() = Unit

    override fun clearLog() = Unit

    override fun mark() = Unit

    override fun sendRiderName(name: String) = Unit

    override fun openNotificationAccess() = Unit

    override fun setDebugLogs(enabled: Boolean) {
        debugLogs = enabled
    }

    override fun dismissMessage(id: Long) = Unit

    override fun setOverspeedLimit(kmh: Int) = Unit

    override fun setServiceInterval(km: Int) = Unit

    override fun resetService() = Unit

    override fun setDemoActive(active: Boolean) = Unit

    override fun resetTrip(trip: Int) = Unit

    override fun deleteRide(startedAt: Long) {
        deletedStart = startedAt
    }

    override fun exportRides(uri: Uri) = Unit

    override fun importRides(uri: Uri) = Unit
}
