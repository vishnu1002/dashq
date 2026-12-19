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

    private var state by mutableStateOf(DashUiState())

    @JvmStatic
    fun setContent(activity: ComponentActivity, actions: DashActions) {
        activity.setContent {
            DashTheme {
                DashScreen(state, actions)
            }
        }
    }

    @JvmStatic
    fun setLink(text: String) {
        state = state.copy(link = text)
    }

    @JvmStatic
    fun applyFrame(frame: IqubeFrame) {
        val current = state
        state = when (frame.dataId) {
            IqubeFrame.DATA_SPEED -> current.copy(
                speed = frame.speed,
                odometer = frame.odometer,
                mode = frame.mode,
                ignition = frame.ignitionOn,
                trip = String.format(Locale.ROOT, "%.1f km (mode %d)", frame.trip, frame.tripMode),
            )
            IqubeFrame.DATA_BATTERY -> current.copy(
                battery = frame.battery,
                range = frame.range,
            )
            IqubeFrame.DATA_TRIP -> current.copy(
                trip = String.format(Locale.ROOT, "A %.1f / B %.1f km", frame.tripA, frame.tripB),
            )
            IqubeFrame.DATA_EXTRA -> current.copy(
                lock = frame.lockState,
                trunk = frame.trunkState,
            )
            IqubeFrame.DATA_SKU -> current.copy(
                clusterSku = frame.sku,
                clusterRevision = frame.partRevision,
            )
            IqubeFrame.DATA_VERSION -> current.copy(
                clusterVersion = frame.version,
            )
            IqubeFrame.DATA_NAME -> current.copy(
                clusterName = frame.deviceName,
            )
            else -> current
        }
    }

    @JvmStatic
    fun applyRide(ride: RideSnapshot) {
        state = state.copy(
            rideKm = ride.distanceKm,
            rideSeconds = ride.movingSeconds,
            rideAverage = ride.averageSpeedKmh,
            rideTop = ride.topSpeedKmh,
        )
    }

    @JvmStatic
    fun addRaw(line: String) {
        state = state.copy(rawLines = (state.rawLines + line).takeLast(MAX_RAW_LINES))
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
