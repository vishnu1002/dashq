package dev.dashq.phone.ui

import android.net.Uri
import dev.dashq.phone.data.RideRecord

/** One raw log line with a stable id for LazyColumn keys. */
data class RawLine(val id: Long, val text: String)

/** A short, text-only app message. The id lets the same text show again. */
data class UiMessage(val id: Long, val text: String)

/** Immutable snapshot rendered by the Compose dashboard. */
data class DashUiState(
    val link: String = "Idle",
    val speed: Int = -1,
    val battery: Int = -1,
    val range: Double = -1.0,
    val odometer: Double = -1.0,
    val tripA: Double = 0.0,
    val tripB: Double = 0.0,
    val tripSelected: Int = 1,
    val mode: String = "--",
    val ignition: Boolean? = null,
    val rideKm: Double = 0.0,
    val rideSeconds: Long = 0,
    val rideAverage: Double = 0.0,
    val rideTop: Int = 0,
    val elapsedSeconds: Long = 0,
    val paused: Boolean = false,
    val best0to30: Double? = null,
    val best0to60: Double? = null,
    val ecoKm: Double = 0.0,
    val powerKm: Double = 0.0,
    val ecoSeconds: Long = 0,
    val powerSeconds: Long = 0,
    val kmPerPercent: Double = -1.0,
    val projectedRangeKm: Double = -1.0,
    val debugLogs: Boolean = false,
    val demoActive: Boolean = false,
    val message: UiMessage? = null,
    val rides: List<RideRecord> = emptyList(),
    val clusterName: String = "--",
    val clusterSku: String = "--",
    val clusterVersion: String = "--",
    val clusterRevision: Int = -1,
    val overspeedLimit: Int = 0,
    val serviceIntervalKm: Int = 6000,
    val serviceRemainingKm: Int = -1,
    val lastEvent: String = "",
    val rawLines: List<RawLine> = emptyList(),
)

/** Callbacks from the Compose UI into the BLE activity. */
interface DashActions {
    fun connect()

    fun disconnect()

    fun clearLog()

    fun mark()

    fun sendRiderName(name: String)

    fun openNotificationAccess()

    fun setDebugLogs(enabled: Boolean)

    fun dismissMessage(id: Long)

    fun setOverspeedLimit(kmh: Int)

    fun setServiceInterval(km: Int)

    fun resetService()

    fun setDemoActive(active: Boolean)
    fun resetTrip(trip: Int)

    fun deleteRide(startedAt: Long)

    fun exportRides(uri: Uri)

    fun importRides(uri: Uri)
}
