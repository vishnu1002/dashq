package dev.dashq.phone.core

import java.nio.charset.StandardCharsets

/**
 * Builds the 20-byte TVS iQube caller display packet (`5B 43 <utf8> <pad> FF`).
 *
 * Pure Kotlin so it can be unit tested without Android APIs.
 */
object CallerPacket {
    const val DATA_ID_CALLER: Byte = 0x43
    private const val PACKET_SIZE = 20
    private const val MAX_TEXT_BYTES = 17
    private const val START_BYTE: Byte = 0x5B
    private const val END_BYTE: Byte = 0xFF.toByte()

    /** Picks the caller text to show on the cluster: contact name when present, else number. */
    @JvmStatic
    fun selectDisplayText(name: String?, number: String?): String? {
        val cleanName = name?.trim().orEmpty()
        if (cleanName.isNotEmpty()) return cleanName
        val cleanNumber = number?.trim().orEmpty()
        return cleanNumber.ifEmpty { null }
    }

    /** Encodes `5B 43 <utf8 caller text, max 17 bytes> <zero padding> FF`. */
    @JvmStatic
    fun build(text: String): ByteArray {
        val bytes = SafeText.truncateUtf8(text, MAX_TEXT_BYTES).toByteArray(StandardCharsets.UTF_8)
        val packet = ByteArray(PACKET_SIZE)
        packet[0] = START_BYTE
        packet[1] = DATA_ID_CALLER
        System.arraycopy(bytes, 0, packet, 2, bytes.size)
        packet[PACKET_SIZE - 1] = END_BYTE
        return packet
    }
}
