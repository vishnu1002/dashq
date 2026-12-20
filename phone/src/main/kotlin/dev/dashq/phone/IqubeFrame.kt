package dev.dashq.phone

import java.nio.charset.StandardCharsets
import java.util.Locale

/**
 * One 20-byte frame from the TVS iQube cluster.
 *
 * ```
 * [0]      start byte (0x5A normal, 0x9B also accepted)
 * [1]      data id
 * [2..17]  payload
 * [18]     checksum = 255 - (sum(bytes[0..17]) % 256)
 * [19]     0xFF end byte
 * ```
 *
 * Field offsets follow com.tvsm.ev.utils.UtilsDashboard and
 * com.tvs.ble.feature.datareceiver.IQubeClusterDataReceiver in TVS Connect.
 */
class IqubeFrame private constructor(
    @JvmField val raw: ByteArray,
    @JvmField val dataId: Int,
    @JvmField val checksumOk: Boolean,
) {
    // 0x10
    @JvmField var speed = 0

    @JvmField var odometer = 0.0

    @JvmField var mode = ""

    @JvmField var ignitionOn = false

    @JvmField var trip = 0.0

    @JvmField var tripMode = 0

    // 0x13
    @JvmField var battery = 0

    @JvmField var range = 0.0

    @JvmField var flag5 = 0

    // 0x19
    @JvmField var tripA = 0.0

    @JvmField var tripB = 0.0

    @JvmField var tripSelected = 0

    // 0x11
    @JvmField var dndState = 0

    @JvmField var callMuteState = 0

    @JvmField var lockState = 0

    @JvmField var trunkState = 0

    @JvmField var incomingCallState = 0

    @JvmField var b4 = 0

    // 0x7D
    @JvmField var deviceName = ""

    // 0xF2
    @JvmField var challengeHex = ""

    // 0x9D / 0x6D
    @JvmField var versionHex = ""

    @JvmField var version = ""

    @JvmField var sku = ""

    @JvmField var partRevision = 0

    fun summary(): String = when (dataId) {
        DATA_SPEED -> String.format(
            Locale.ROOT,
            "0x10 speed=%d km/h odo=%.1f km mode=%s IG=%s trip=%.1f km tripMode=%d",
            speed,
            odometer,
            mode,
            if (ignitionOn) "ON" else "OFF",
            trip,
            tripMode,
        )

        DATA_BATTERY -> String.format(Locale.ROOT, "0x13 battery=%d%% range=%.1f km flag5=%d", battery, range, flag5)

        DATA_TRIP -> String.format(Locale.ROOT, "0x19 tripA=%.1f km tripB=%.1f km", tripA, tripB)

        DATA_EXTRA -> String.format(
            Locale.ROOT,
            "0x11 b4=%d dnd=%d mute=%d lock=%d trunk=%d call=%d",
            b4,
            dndState,
            callMuteState,
            lockState,
            trunkState,
            incomingCallState,
        )

        DATA_SKU -> String.format(Locale.ROOT, "0x6D sku=%s partRev=%d", sku, partRevision)

        DATA_NAME -> "0x7D name=$deviceName"

        DATA_CHALLENGE -> "0xF2 challenge $challengeHex"

        DATA_VERSION -> "0x9D cluster version frame"

        else -> String.format(Locale.ROOT, "0x%02X", dataId)
    }

    companion object {
        const val DATA_SPEED = 0x10
        const val DATA_EXTRA = 0x11
        const val DATA_BATTERY = 0x13
        const val DATA_TRIP = 0x19
        const val DATA_SKU = 0x6D
        const val DATA_NAME = 0x7D
        const val DATA_CHALLENGE = 0xF2
        const val DATA_VERSION = 0x9D

        /** Returns null when the bytes are not a TVS frame. */
        @JvmStatic
        fun parse(b: ByteArray?): IqubeFrame? {
            if (b == null || b.size < 20) return null
            val start = b[0].toInt() and 0xFF
            if (start != 0x5A && start != 0x9B) return null
            if ((b[19].toInt() and 0xFF) != 0xFF) return null

            var sum = 0
            for (i in 0 until 18) sum += b[i].toInt() and 0xFF
            val checksumOk = ((b[18].toInt() and 0xFF) + (sum and 0xFF)) == 255

            val dataId = b[1].toInt() and 0xFF
            val f = IqubeFrame(b.copyOf(), dataId, checksumOk)

            when (dataId) {
                DATA_SPEED -> {
                    f.speed = b[2].toInt() and 0xFF
                    val odo = ((b[3].toInt() and 0xFF) shl 16) or
                        ((b[4].toInt() and 0xFF) shl 8) or (b[5].toInt() and 0xFF)
                    f.odometer = odo / 10.0

                    f.mode = when (b[11].toInt() and 0xFF) {
                        1 -> "ECO"
                        2 -> "POWER"
                        34 -> "POWER"
                        else -> "ECO"
                    }
                    f.ignitionOn = (b[12].toInt() and 0x80) != 0x80

                    val trip = ((b[14].toInt() and 0xFF) shl 16) or
                        ((b[15].toInt() and 0xFF) shl 8) or (b[16].toInt() and 0xFF)
                    f.trip = trip / 10.0
                    f.tripMode = b[18].toInt() and 0xFF
                }

                DATA_BATTERY -> {
                    f.battery = b[2].toInt() and 0xFF
                    val d2e = ((b[3].toInt() and 0xFF) shl 8) or (b[4].toInt() and 0xFF)
                    f.range = d2e / 10.0
                    f.flag5 = b[5].toInt() and 0xFF
                }

                DATA_TRIP -> {
                    f.tripA = (((b[3].toInt() and 0xFF) shl 8) or (b[4].toInt() and 0xFF)) / 10.0
                    f.tripB = (((b[9].toInt() and 0xFF) shl 8) or (b[10].toInt() and 0xFF)) / 10.0
                    f.tripSelected = b[2].toInt() and 0xFF
                }

                DATA_EXTRA -> {
                    f.dndState = b[2].toInt() and 0xFF
                    f.b4 = b[4].toInt() and 0xFF
                    f.callMuteState = b[6].toInt() and 0xFF
                    f.lockState = b[11].toInt() and 0xFF
                    f.trunkState = b[12].toInt() and 0xFF
                    f.incomingCallState = b[13].toInt() and 0xFF
                }

                DATA_NAME -> {
                    var end = 2
                    while (end < 18 && b[end].toInt() != 0) end++
                    f.deviceName = String(b, 2, end - 2, StandardCharsets.UTF_8)
                }

                DATA_CHALLENGE -> f.challengeHex = hex(b)

                DATA_VERSION -> {
                    f.versionHex = hex(b)
                    f.version = "${b[2].toInt() and 0xFF}.${b[3].toInt() and 0xFF}${b[4].toInt() and 0xFF}"
                }

                DATA_SKU -> {
                    f.sku = String(b, 2, 12, StandardCharsets.UTF_8).trim()
                    f.partRevision = ((b[15].toInt() and 0xFF) shl 8) or (b[16].toInt() and 0xFF)
                }
            }
            return f
        }

        @JvmStatic
        fun hex(b: ByteArray): String {
            val sb = StringBuilder(b.size * 2)
            for (x in b) sb.append(String.format(Locale.ROOT, "%02X", x.toInt() and 0xFF))
            return sb.toString()
        }
    }
}
