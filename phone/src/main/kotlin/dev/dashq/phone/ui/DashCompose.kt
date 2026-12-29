package dev.dashq.phone.ui

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.dashq.phone.IqubeFrame
import dev.dashq.phone.core.RideSnapshot
import dev.dashq.phone.data.RideRecord
import java.util.Locale

/**
 * Bridge between the Java BLE activity and the Compose UI.
 *
 * The activity pushes state in through the static setters; the UI observes it.
 */
object DashCompose {
    private const val MAX_RAW_LINES = 200

    internal var state by mutableStateOf(DashUiState())
        private set
    private var preDemoState: DashUiState? = null
    private var nextRawId = 0L
    private var nextMessageId = 0L
    private var appVisible = false
    private var pendingMessage: UiMessage? = null

    @JvmStatic
    fun setContent(
        activity: ComponentActivity,
        actions: DashActions,
    ) {
        activity.setContent {
            DashTheme {
                DashScreen(state, actions)
            }
        }
    }

    @JvmStatic
    fun setLink(text: String) {
        if (state.demoActive) return
        state = state.copy(link = text)
    }

    @JvmStatic
    fun setDemoActive(active: Boolean) {
        if (active) {
            if (!state.demoActive) preDemoState = state
            resetDemo()
            state = state.copy(demoActive = true, link = "Demo running")
        } else {
            val previous = preDemoState
            val current = state
            preDemoState = null
            state =
                if (previous != null) {
                    previous.copy(
                        demoActive = false,
                        link = "Demo stopped",
                        rides = current.rides,
                        overspeedLimit = current.overspeedLimit,
                        serviceIntervalKm = current.serviceIntervalKm,
                        serviceRemainingKm = current.serviceRemainingKm,
                        debugLogs = current.debugLogs,
                        rawLines = current.rawLines,
                        lastEvent = current.lastEvent,
                        message = current.message,
                    )
                } else {
                    current.copy(demoActive = false, link = "Demo stopped")
                }
        }
    }

    /**
     * One animation step for the demo. Produces plausible, moving values so the
     * dashboard and speedometer can be seen working without the scooter.
     */
    private var demoSpeed = 0.0
    private var demoOdometer = 18240.0
    private var demoRideKm = 0.0
    private var demoRideSeconds = 0L
    private var demoDirection = 1

    private fun resetDemo() {
        demoSpeed = 0.0
        demoOdometer = 18240.0
        demoRideKm = 0.0
        demoRideSeconds = 0L
        demoDirection = 1
    }

    @JvmStatic
    fun stepDemo(tick: Int) {
        if (!state.demoActive) return
        if (tick == 0) resetDemo()

        val step = 1.0
        demoSpeed += step * demoDirection
        if (demoSpeed >= 85.0) {
            demoSpeed = 85.0
            demoDirection = -1
        } else if (demoSpeed <= 0.0) {
            demoSpeed = 0.0
            demoDirection = 1
        }
        val speed = demoSpeed.toInt()

        demoOdometer += demoSpeed / 3600.0 * 0.04
        demoRideKm += demoSpeed / 3600.0 * 0.04
        if (tick % 25 == 0) demoRideSeconds++

        val battery = (78 - (demoRideKm * 0.4).toInt()).coerceIn(18, 100)
        val range = battery * 1.05
        val mode = if (speed >= 45) "POWER" else "ECO"

        state =
            state.copy(
                speed = speed,
                battery = battery,
                range = range,
                odometer = demoOdometer,
                tripA = demoRideKm,
                tripB = demoRideKm * 1.4,
                mode = mode,
                ignition = true,
                rideKm = demoRideKm,
                rideSeconds = demoRideSeconds,
                rideAverage = if (demoRideSeconds > 0) (demoRideKm / (demoRideSeconds / 3600.0)).coerceAtMost(99.0) else 0.0,
                rideTop = maxOf(state.rideTop, speed),
                ecoKm = if (mode == "ECO") state.ecoKm + 0.001 else state.ecoKm,
                powerKm = if (mode == "POWER") state.powerKm + 0.001 else state.powerKm,
            )
    }
    @JvmStatic
    fun applyFrame(
        frame: IqubeFrame,
        ride: RideSnapshot?,
        kmPerPercent: Double,
        projectedRangeKm: Double,
    ) {
        if (state.demoActive) return
        val current = state
        var next =
            when (frame.dataId) {
                IqubeFrame.DATA_SPEED -> {
                    current.copy(
                        speed = frame.speed,
                        odometer = frame.odometer,
                        mode = frame.mode,
                        ignition = frame.ignitionOn,
                    )
                }

                IqubeFrame.DATA_BATTERY -> {
                    current.copy(
                        battery = frame.battery,
                        range = frame.range,
                    )
                }

                IqubeFrame.DATA_TRIP -> {
                    current.copy(
                        tripA = frame.tripA,
                        tripB = frame.tripB,
                        tripSelected = frame.tripSelected,
                    )
                }

                IqubeFrame.DATA_SKU -> {
                    current.copy(
                        clusterSku = frame.sku,
                        clusterRevision = frame.partRevision,
                    )
                }

                IqubeFrame.DATA_VERSION -> {
                    current.copy(
                        clusterVersion = frame.version,
                    )
                }

                IqubeFrame.DATA_NAME -> {
                    current.copy(
                        clusterName = frame.deviceName,
                    )
                }

                else -> {
                    current
                }
            }

        if (ride != null) {
            next =
                next.copy(
                    rideKm = ride.distanceKm,
                    rideSeconds = ride.movingSeconds,
                    rideAverage = ride.averageSpeedKmh,
                    rideTop = ride.topSpeedKmh,
                    elapsedSeconds = ride.elapsedSeconds,
                    paused = ride.paused,
                    best0to30 = ride.best0to30Seconds,
                    best0to60 = ride.best0to60Seconds,
                    ecoKm = ride.ecoKm,
                    powerKm = ride.powerKm,
                    ecoSeconds = ride.ecoSeconds,
                    powerSeconds = ride.powerSeconds,
                )
        }

        if (!kmPerPercent.isNaN() || !projectedRangeKm.isNaN()) {
            next =
                next.copy(
                    kmPerPercent = if (kmPerPercent.isNaN()) next.kmPerPercent else kmPerPercent,
                    projectedRangeKm = if (projectedRangeKm.isNaN()) next.projectedRangeKm else projectedRangeKm,
                )
        }
        state = next
    }

    @JvmStatic
    fun applyRide(ride: RideSnapshot) {
        if (state.demoActive) return
        state =
            state.copy(
                rideKm = ride.distanceKm,
                rideSeconds = ride.movingSeconds,
                rideAverage = ride.averageSpeedKmh,
                rideTop = ride.topSpeedKmh,
                elapsedSeconds = ride.elapsedSeconds,
                paused = ride.paused,
                best0to30 = ride.best0to30Seconds,
                best0to60 = ride.best0to60Seconds,
                ecoKm = ride.ecoKm,
                powerKm = ride.powerKm,
                ecoSeconds = ride.ecoSeconds,
                powerSeconds = ride.powerSeconds,
            )
    }

    @JvmStatic
    fun addRaw(line: String) {
        if (!state.debugLogs) return
        val entry = RawLine(nextRawId++, line)
        state = state.copy(rawLines = (state.rawLines + entry).takeLast(MAX_RAW_LINES))
    }

    @JvmStatic
    fun clearRaw() {
        state = state.copy(rawLines = emptyList())
    }

    @JvmStatic
    fun setDebugLogs(enabled: Boolean) {
        state = state.copy(debugLogs = enabled)
    }

    @JvmStatic
    fun setAppVisible(visible: Boolean) {
        appVisible = visible
        if (!visible) {
            state = state.copy(message = null)
        } else if (pendingMessage != null) {
            val next = pendingMessage
            pendingMessage = null
            state = state.copy(message = next)
        }
    }

    /**
     * Shows a text-only message while an activity is on screen. If the activity is temporarily
     * paused (for example, while a system file picker is open), the latest message is buffered and
     * displayed as soon as the app returns to the foreground.
     */
    @JvmStatic
    fun showMessage(text: String) {
        if (text.isEmpty()) return
        val message = UiMessage(++nextMessageId, text)
        if (!appVisible) {
            pendingMessage = message
            return
        }
        state = state.copy(message = message)
    }

    @JvmStatic
    fun dismissMessage(id: Long) {
        if (state.message?.id == id) state = state.copy(message = null)
    }

    @JvmStatic
    fun setRides(rides: List<RideRecord>) {
        state = state.copy(rides = rides)
    }

    @JvmStatic
    fun setOverspeedLimit(kmh: Int) {
        state = state.copy(overspeedLimit = kmh)
    }

    @JvmStatic
    fun setServiceIntervalKm(km: Int) {
        state = state.copy(serviceIntervalKm = km)
    }

    @JvmStatic
    fun setServiceRemainingKm(km: Int) {
        state = state.copy(serviceRemainingKm = km)
    }

    @JvmStatic
    fun setLastEvent(event: String) {
        state = state.copy(lastEvent = event)
    }

    internal fun resetForTest() {
        state = DashUiState()
        preDemoState = null
        nextRawId = 0L
        nextMessageId = 0L
        appVisible = false
        pendingMessage = null
        resetDemo()
    }
}
