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
import kotlin.math.sin

/**
 * Bridge between the Java BLE activity and the Compose UI.
 *
 * The activity pushes state in through the static setters; the UI observes it.
 */
object DashCompose {
    private const val MAX_RAW_LINES = 200

    private var state by mutableStateOf(DashUiState())
    private var preDemoState: DashUiState? = null
    private var nextRawId = 0L
    private var nextMessageId = 0L
    private var appVisible = false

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
            state = state.copy(demoActive = true, link = "Demo running")
        } else {
            val previous = preDemoState
            preDemoState = null
            state = (previous ?: state).copy(demoActive = false, link = "Demo stopped")
        }
    }

    /**
     * One animation step for the demo. Produces plausible, moving values so the
     * dashboard and speedometer can be seen working without the scooter.
     */
    @JvmStatic
    fun stepDemo(tick: Int) {
        if (!state.demoActive) return
        val phase = tick * 0.12
        val speed = (((sin(phase) + 1.0) / 2.0) * 64).toInt()
        val battery = (72 + (sin(phase / 4.0) * 6)).toInt()
        val range = battery * 1.05
        val odometer = 18240.0 + tick * 0.02
        val rideSeconds = tick / 4L
        val rideKm = tick * 0.015

        state =
            state.copy(
                speed = speed,
                battery = battery,
                range = range,
                odometer = odometer,
                tripA = rideKm,
                tripB = rideKm * 1.4,
                tripSelected = if ((tick / 40) % 2 == 0) 1 else 2,
                mode = if ((tick / 25) % 2 == 0) "ECO" else "POWER",
                ignition = true,
                rideKm = rideKm,
                rideSeconds = rideSeconds,
                rideAverage = 24.0 + sin(phase / 2.0) * 3,
                rideTop = maxOf(state.rideTop, speed),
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
        if (!visible) state = state.copy(message = null)
    }

    /** Shows a text-only message while an activity is on screen; background events stay silent. */
    @JvmStatic
    fun showMessage(text: String) {
        if (!appVisible || text.isEmpty()) return
        state = state.copy(message = UiMessage(++nextMessageId, text))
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
}
