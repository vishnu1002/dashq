package dev.dashq.phone.ui

import android.net.Uri
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import dev.dashq.phone.data.RideRecord
import dev.dashq.phone.data.SpeedSample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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

    private fun openRideDetails() {
        compose.onNodeWithText("Dash").performSemanticsAction(SemanticsActions.OnLongClick)
        compose.waitUntilAtLeastOneExists(hasText("Ride details"), timeoutMillis = 5_000)
    }

    private fun clickText(text: String) {
        compose
            .onNode(hasText(text) and hasClickAction())
            .performSemanticsAction(SemanticsActions.OnClick)
    }

    @Test
    fun speedBatteryAndRangeAreShown() {
        setContent(
            DashUiState(
                speed = 42,
                battery = 97,
                range = 102.0,
                odometer = 18177.1,
                tripA = 12.3,
                mode = "ECO",
            ),
        )

        compose.onNodeWithText("42").assertExists()
        compose.onNodeWithText("97%").assertExists()
        compose.onNodeWithText("102.0").assertExists()
        compose.onNodeWithText("18177.1").assertExists()
        compose.onNodeWithText("12.3").assertExists()
        compose.onNodeWithText("TRIP A").assertExists()
        compose.onNodeWithText("ECO").assertExists()
    }

    @Test
    fun unknownValuesRenderAsPlaceholders() {
        setContent(DashUiState())

        compose.onNodeWithText("0.0").assertExists()
        compose.onAllNodesWithText("--").assertCountEquals(5)
    }

    @Test
    fun longPressDashOpensRideDetails() {
        setContent(DashUiState())

        compose.onNodeWithText("Dash").performTouchInput { longClick() }
        compose.waitUntilAtLeastOneExists(hasText("Ride details"), timeoutMillis = 5_000)

        compose.onNodeWithText("Ride details").assertExists()
    }

    @Test
    fun navSwitchesTabsAndRetainsSelection() {
        setContent(DashUiState())

        compose.onNodeWithText("Settings").performClick()
        compose.onNodeWithText("SETTINGS").assertExists()
        compose.onNodeWithText("Settings").assertIsSelected()

        compose.onNodeWithText("History").performClick()
        compose.onNodeWithText("HISTORY").assertExists()
        compose.onNodeWithText("History").assertIsSelected()

        compose.onNodeWithText("Dash").performClick()
        compose.onNodeWithText("KM/H").assertExists()
        compose.onNodeWithText("Dash").assertIsSelected()
    }

    @Test
    fun holdOnSelectedDashOpensRideDetails() {
        setContent(DashUiState(link = "Ready", clusterName = "TVSiQUBEBA529"))

        openRideDetails()

        compose.onNodeWithText("Ride details").assertExists()
    }

    @Test
    fun holdOnInactiveDashSelectsDashWithoutOpeningSheet() {
        setContent(DashUiState())

        compose.onNodeWithText("History").performClick()
        compose.onNodeWithText("HISTORY").assertExists()

        compose.onNodeWithText("Dash").performSemanticsAction(SemanticsActions.OnLongClick)
        compose.waitForIdle()

        compose.onNodeWithText("KM/H").assertExists()
        compose.onNodeWithText("Ride details").assertDoesNotExist()
    }

    @Test
    fun rideDetailsShowsRealDataAndConnectionActions() {
        setContent(
            DashUiState(
                link = "Ready",
                clusterName = "TVSiQUBEBA529",
                clusterSku = "SKU123",
                clusterRevision = 42,
                clusterVersion = "1.2.3",
                ignition = true,
                mode = "POWER",
                rideKm = 12.34,
                rideSeconds = 3600,
                elapsedSeconds = 3900,
                paused = true,
                rideAverage = 22.5,
                rideTop = 61,
                best0to30 = 3.4,
                best0to60 = 7.8,
                ecoKm = 8.5,
                powerKm = 3.84,
                ecoSeconds = 2000,
                powerSeconds = 1000,
                kmPerPercent = 1.23,
                projectedRangeKm = 102.0,
                overspeedLimit = 80,
                serviceRemainingKm = 1500,
                lastEvent = "Telemetry active",
                tripA = 10.5,
                tripB = 22.7,
            ),
        )

        openRideDetails()

        compose.onNodeWithText("Ride details").assertExists()
        compose.onNodeWithText("Cluster TVSiQUBEBA529", substring = true).assertExists()
        compose.onNodeWithText("Rider: dashq", substring = true).assertExists()
        compose.onNodeWithText("TVSiQUBEBA529").assertExists()
        compose.onNodeWithText("Ready").assertExists()
        compose.onNodeWithText("IGN: ON").assertExists()
        compose.onNodeWithText("SKU SKU123 · rev 42", substring = true).assertExists()
        compose.onNodeWithText("FW 1.2.3", substring = true).assertExists()
        compose.onNodeWithText("Telemetry active").assertExists()

        compose.onNodeWithText("12.34 km · 60m 00s").assertExists()
        compose.onNodeWithText("PAUSED").assertExists()
        compose.onNodeWithText("Elapsed 65m 00s").assertExists()
        compose.onNodeWithText("22.5").assertExists()
        compose.onNodeWithText("61").assertExists()
        compose.onNodeWithText("3.4s").assertExists()
        compose.onNodeWithText("7.8s").assertExists()
        compose.onNodeWithText("8.50 km / 2000s").assertExists()
        compose.onNodeWithText("3.84 km / 1000s").assertExists()

        compose.onNodeWithText("1.23 km/%").assertExists()
        compose.onNodeWithText("full 102 km").assertExists()
        compose.onNodeWithText("80 km/h").assertExists()
        compose.onNodeWithText("1500 km").assertExists()
        compose.onNodeWithText("10.5 km").assertExists()
        compose.onNodeWithText("22.7 km").assertExists()

        clickText("Connect")
        assertEquals(1, actions.connected)
        clickText("Disconnect")
        assertEquals(1, actions.disconnected)
        assertNull(actions.resetTripNumber)
        assertNull(actions.demoActive)
    }

    @Test
    fun rideDetailsShowsUnknownPlaceholders() {
        setContent(DashUiState())

        openRideDetails()

        compose.onNodeWithText("Idle").assertExists()
        compose.onNodeWithText("IGN: --").assertExists()
        compose.onNodeWithText("SKU -- · rev --", substring = true).assertExists()
        compose.onNodeWithText("FW --", substring = true).assertExists()
    }

    @Test
    fun riderNameIsSentFromTheSheetAndUpdatesHeader() {
        setContent(DashUiState())

        openRideDetails()

        compose.onNodeWithText("dashq").performScrollTo().performTextReplacement("Aarav")
        compose.onNodeWithText("Rider: Aarav", substring = true).assertExists()
        clickText("Send")

        assertEquals("Aarav", actions.sentRiderName)
    }

    @Test
    fun tripSelectionUpdatesDashTelemetryAndSheetCards() {
        setContent(DashUiState(tripA = 10.5, tripB = 22.7))

        compose.onNodeWithText("10.5").assertExists()
        compose.onNodeWithText("TRIP A").assertExists()

        openRideDetails()
        clickText("TRIP B")
        compose.onNode(hasText("TRIP B") and hasClickAction()).assertIsSelected()

        clickText("Done")
        compose.waitUntilDoesNotExist(hasText("Ride details"), timeoutMillis = 5_000)

        compose.onNodeWithText("22.7").assertExists()
        compose.onNodeWithText("TRIP B").assertExists()
    }

    @Test
    fun resetActiveTripNeedsConfirmationAndLongPressWorksToo() {
        setContent(DashUiState(tripA = 10.5, tripB = 22.7))

        openRideDetails()

        clickText("Reset Active")
        compose.onNodeWithText("Reset Trip A?").assertExists()
        assertNull(actions.resetTripNumber)
        clickText("Reset")
        assertEquals(1, actions.resetTripNumber)

        compose
            .onNode(hasText("TRIP B") and hasClickAction())
            .performSemanticsAction(SemanticsActions.OnLongClick)
        compose.onNodeWithText("Reset Trip B?").assertExists()
        clickText("Reset")
        assertEquals(2, actions.resetTripNumber)
    }

    @Test
    fun debugLogIsHiddenByDefault() {
        setContent(DashUiState(rawLines = listOf(RawLine(1, "5A100002C60E"))))

        compose.onNodeWithText("Settings").performClick()

        compose.onNodeWithText("Log console").assertDoesNotExist()
    }

    @Test
    fun debugLogIsShownWhenEnabledBelowDemo() {
        setContent(DashUiState(debugLogs = true, rawLines = listOf(RawLine(1, "5A100002C60E"))))

        compose.onNodeWithText("Settings").performClick()
        compose.onAllNodes(hasScrollAction())[0].performScrollToNode(hasText("Log console"))

        compose.onNodeWithText("Log console").assertExists()
        compose.onNodeWithText("5A100002C60E").assertExists()

        val demoY = compose.onNodeWithText("Demo").fetchSemanticsNode().positionInRoot.y
        val consoleY = compose.onNodeWithText("Log console").fetchSemanticsNode().positionInRoot.y
        assert(demoY < consoleY) { "Debug console should stay below the Demo section" }

        clickText("Mark")
        clickText("Clear")
        assertEquals(1, actions.marked)
        assertEquals(1, actions.cleared)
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
    fun settingsSectionsStayInOrder() {
        setContent(DashUiState())

        compose.onNodeWithText("Settings").performClick()

        val y =
            listOf("ALERTS", "MAINTENANCE", "PERMISSIONS & ACCESS", "DEMO", "DEBUG LOGS")
                .map { compose.onNodeWithText(it).fetchSemanticsNode().positionInRoot.y }
        assertEquals(y.sorted(), y)
    }

    @Test
    fun settingsSavesFieldsAndRunsMaintenanceAndPermissionActions() {
        setContent(DashUiState(overspeedLimit = 80, serviceIntervalKm = 6000))

        compose.onNodeWithText("Settings").performClick()

        compose.onAllNodes(hasSetTextAction())[0].performScrollTo().performTextReplacement("90")
        compose
            .onAllNodes(hasText("Save") and hasClickAction())[0]
            .performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(90, actions.overspeedLimit)

        compose.onAllNodes(hasSetTextAction())[1].performScrollTo().performTextReplacement("7000")
        compose
            .onAllNodes(hasText("Save") and hasClickAction())[1]
            .performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(7000, actions.serviceInterval)

        clickText("Reset service")
        assertEquals(1, actions.serviceResets)

        clickText("Open notification access")
        assertEquals(1, actions.notificationAccessOpened)
    }

    @Test
    fun settingsDemoNeedsConfirmationAndShowsRealStatus() {
        val inactive = DashUiState(demoActive = false)
        compose.setContent {
            DashTheme {
                DashScreen(inactive, actions)
            }
        }

        compose.onNodeWithText("Settings").performClick()
        compose.onNodeWithText("Demo off").assertExists()
        clickText("Demo")
        compose.onNodeWithText("Start demo?").assertExists()
        assertNull(actions.demoActive)
        clickText("Start")
        assertEquals(true, actions.demoActive)
    }

    @Test
    fun settingsStopDemoCallsAction() {
        setContent(DashUiState(demoActive = true))

        compose.onNodeWithText("Settings").performClick()
        compose.onNodeWithText("Demo running").assertExists()
        clickText("Stop demo")

        assertEquals(false, actions.demoActive)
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

        compose.onNodeWithText("HISTORY").assertExists()
        compose.onNodeWithText("MOVING TIME").assertExists()
        compose.onNodeWithText("70m 00s").assertExists()
        compose.onNodeWithText("ECO 21.6 km").assertExists()
        compose.onNodeWithText("PWR 6.0 km").assertExists()
        compose.onNodeWithText(todayHeading).assertExists()
        compose.onNodeWithText("Recent rides").assertDoesNotExist()
        compose.onNodeWithText("Clear all").assertDoesNotExist()
        compose.onNodeWithText("12.0 km · 40m 00s").assertExists()

        compose.onAllNodes(hasScrollAction())[0].performScrollToNode(hasText(yesterdayHeading))
        compose.onNodeWithText(yesterdayHeading).assertExists()
        compose.onNodeWithText("8.4 km · 30m 00s").assertDoesNotExist()

        clickText(yesterdayHeading)
        compose.onNodeWithText("8.4 km · 30m 00s").assertExists()

        compose.onAllNodes(hasScrollAction())[0].performScrollToNode(hasText(todayHeading))
        clickText(todayHeading)
        compose.onNodeWithText("12.0 km · 40m 00s").assertDoesNotExist()
    }

    @Test
    fun historyEmptyStateKeepsImportAndExportAvailable() {
        setContent(DashUiState())

        compose.onNodeWithText("History").performClick()

        compose.onNodeWithText("No rides yet").assertExists()
        compose.onNodeWithContentDescription("History options").performClick()
        compose.onNodeWithText("Export rides").assertExists()
        compose.onNodeWithText("Import rides").assertExists()
    }

    @Test
    fun historyDemoIsReadOnlyAndBadgeOpensSettings() {
        setContent(DashUiState(demoActive = true))

        compose.onNodeWithText("History").performClick()

        compose.onNodeWithText("Demo running").assertExists()
        compose.onNodeWithContentDescription("History options").assertDoesNotExist()
        compose.onNodeWithText("Demo running").performClick()
        compose.onNodeWithText("SETTINGS").assertExists()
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
    fun appMessageShowsItsTextWithoutAnIconAndDismissesAfterTimeout() {
        compose.mainClock.autoAdvance = false
        setContent(DashUiState(message = UiMessage(7, "Exported 3 rides")))

        compose.mainClock.advanceTimeBy(400)
        compose.onNodeWithText("Exported 3 rides").assertExists()
        assertNull(actions.dismissedMessageId)

        compose.mainClock.advanceTimeBy(3_000)
        compose.mainClock.advanceTimeByFrame()

        assertEquals(7L, actions.dismissedMessageId)
    }
}

private class FakeActions : DashActions {
    var debugLogs: Boolean? = null
    var deletedStart: Long? = null
    var connected = 0
    var disconnected = 0
    var sentRiderName: String? = null
    var notificationAccessOpened = 0
    var overspeedLimit: Int? = null
    var serviceInterval: Int? = null
    var serviceResets = 0
    var demoActive: Boolean? = null
    var resetTripNumber: Int? = null
    var marked = 0
    var cleared = 0
    var dismissedMessageId: Long? = null

    override fun connect() {
        connected++
    }

    override fun disconnect() {
        disconnected++
    }

    override fun clearLog() {
        cleared++
    }

    override fun mark() {
        marked++
    }

    override fun sendRiderName(name: String) {
        sentRiderName = name
    }

    override fun openNotificationAccess() {
        notificationAccessOpened++
    }

    override fun setDebugLogs(enabled: Boolean) {
        debugLogs = enabled
    }

    override fun dismissMessage(id: Long) {
        dismissedMessageId = id
    }

    override fun setOverspeedLimit(kmh: Int) {
        overspeedLimit = kmh
    }

    override fun setServiceInterval(km: Int) {
        serviceInterval = km
    }

    override fun resetService() {
        serviceResets++
    }

    override fun setDemoActive(active: Boolean) {
        demoActive = active
    }

    override fun resetTrip(trip: Int) {
        resetTripNumber = trip
    }

    override fun deleteRide(startedAt: Long) {
        deletedStart = startedAt
    }

    override fun exportRides(uri: Uri) = Unit

    override fun importRides(uri: Uri) = Unit
}
