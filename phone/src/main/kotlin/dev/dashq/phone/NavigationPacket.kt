package dev.dashq.phone

import java.nio.charset.StandardCharsets

/**
 * Packets for the TVS cluster navigation screen.
 *
 * Reconstructed from `BleNavigationSendData.byteArrayForNavigation` in TVS Connect:
 * ```
 * control: 5A 4E <dist to next:2> <minutes left:2> <distance left:3> <pictogram>
 *          <string count> <nav on/off> 00 00 00 00 00 00 00 FF
 * text:    5B 4F <instruction utf8, max 17> <padding> FF
 * ```
 */
object NavigationPacket {

    private const val START: Byte = 0x5A
    private const val DATA_ID_NAVIGATION_CONTROL: Byte = 0x4E
    private const val START_TEXT: Byte = 0x5B
    private const val DATA_ID_NAVIGATION_TEXT: Byte = 0x4F

    @JvmStatic
    fun control(
        distanceToNextMeters: Int,
        minutesLeft: Int,
        distanceLeftMeters: Int,
        pictogram: Int,
        stringCount: Int,
    ): ByteArray {
        val distanceNext = distanceToNextMeters.coerceIn(0, 0xFFFF)
        val minutes = minutesLeft.coerceIn(0, 0xFFFF)
        val distanceLeft = distanceLeftMeters.coerceIn(0, 0xFFFFFF)

        val packet = ByteArray(20)
        packet[0] = START
        packet[1] = DATA_ID_NAVIGATION_CONTROL

        // 2-byte distance to next instruction.
        packet[2] = ((distanceNext ushr 8) and 0xFF).toByte()
        packet[3] = (distanceNext and 0xFF).toByte()

        // 2-byte remaining time in minutes.
        packet[4] = ((minutes ushr 8) and 0xFF).toByte()
        packet[5] = (minutes and 0xFF).toByte()

        // 3-byte remaining distance.
        packet[6] = ((distanceLeft ushr 16) and 0xFF).toByte()
        packet[7] = ((distanceLeft ushr 8) and 0xFF).toByte()
        packet[8] = (distanceLeft and 0xFF).toByte()

        packet[9] = pictogram.toByte()
        packet[10] = stringCount.toByte()
        packet[11] = 0 // nav on/off for iQube
        packet[19] = 0xFF.toByte()
        return packet
    }

    @JvmStatic
    fun text(instruction: String): ByteArray {
        val packet = ByteArray(20)
        packet[0] = START_TEXT
        packet[1] = DATA_ID_NAVIGATION_TEXT

        var offset = 2
        var i = 0
        while (i < instruction.length && offset < 19) {
            val codePoint = instruction.codePointAt(i)
            val bytes = String(Character.toChars(codePoint)).toByteArray(StandardCharsets.UTF_8)
            if (offset + bytes.size > 19) break
            System.arraycopy(bytes, 0, packet, offset, bytes.size)
            offset += bytes.size
            i += Character.charCount(codePoint)
        }
        packet[19] = 0xFF.toByte()
        return packet
    }
}
