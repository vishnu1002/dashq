package dev.dashq.phone.core

import java.nio.charset.StandardCharsets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CallerPacketTest {

    @Test
    fun selectDisplayTextPrefersNameOverNumber() {
        assertEquals("Alice", CallerPacket.selectDisplayText("Alice", "+919876543210"))
    }

    @Test
    fun selectDisplayTextFallsBackToNumberWhenNameBlank() {
        assertEquals("+919876543210", CallerPacket.selectDisplayText("   ", "+919876543210"))
        assertEquals("+919876543210", CallerPacket.selectDisplayText(null, " +919876543210 "))
    }

    @Test
    fun selectDisplayTextReturnsNullWhenBothEmpty() {
        assertNull(CallerPacket.selectDisplayText("", "  "))
        assertNull(CallerPacket.selectDisplayText(null, null))
    }

    @Test
    fun buildEncodesHeaderPayloadPaddingAndTerminator() {
        val packet = CallerPacket.build("Mom")
        assertEquals(20, packet.size)
        assertEquals(0x5B.toByte(), packet[0])
        assertEquals(0x43.toByte(), packet[1])
        assertEquals("Mom", String(packet, 2, 3, StandardCharsets.UTF_8))
        for (i in 5..18) {
            assertEquals(0.toByte(), packet[i])
        }
        assertEquals(0xFF.toByte(), packet[19])
    }

    @Test
    fun buildTruncatesTo17Utf8BytesWithoutSplittingCodePoint() {
        // Each 'é' is 2 bytes in UTF-8; 9 of them = 18 bytes, so it must truncate to 8 (16 bytes).
        val packet = CallerPacket.build("ééééééééé")
        assertEquals(20, packet.size)
        assertEquals(0x5B.toByte(), packet[0])
        assertEquals(0x43.toByte(), packet[1])
        val text = String(packet, 2, 16, StandardCharsets.UTF_8)
        assertEquals("éééééééé", text)
        assertEquals(0.toByte(), packet[18])
        assertEquals(0xFF.toByte(), packet[19])
    }
}
