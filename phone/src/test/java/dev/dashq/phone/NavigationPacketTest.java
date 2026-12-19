package dev.dashq.phone;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.nio.charset.StandardCharsets;

public class NavigationPacketTest {

    @Test
    public void controlPacketLayout() {
        byte[] p = NavigationPacket.control(300, 5, 1200, 8, 1);

        assertEquals(20, p.length);
        assertEquals(0x5A, p[0] & 0xFF);
        assertEquals(0x4E, p[1] & 0xFF);
        assertEquals(300, ((p[2] & 0xFF) << 8) | (p[3] & 0xFF));
        assertEquals(5, ((p[4] & 0xFF) << 8) | (p[5] & 0xFF));
        assertEquals(1200, ((p[6] & 0xFF) << 16) | ((p[7] & 0xFF) << 8) | (p[8] & 0xFF));
        assertEquals(8, p[9] & 0xFF);
        assertEquals(1, p[10] & 0xFF);
        assertEquals(0xFF, p[19] & 0xFF);
    }

    @Test
    public void controlPacketLargeValues() {
        byte[] p = NavigationPacket.control(70000, 300, 0x123456, 7, 2);

        // distance is a 16-bit field, so it clamps.
        assertEquals(0xFFFF, ((p[2] & 0xFF) << 8) | (p[3] & 0xFF));
        assertEquals(300, ((p[4] & 0xFF) << 8) | (p[5] & 0xFF));
        assertEquals(0x123456, ((p[6] & 0xFF) << 16) | ((p[7] & 0xFF) << 8) | (p[8] & 0xFF));
    }

    @Test
    public void controlPacketZeroValues() {
        byte[] p = NavigationPacket.control(0, 0, 0, 0, 0);
        assertEquals(0, p[2]);
        assertEquals(0, p[3]);
        assertEquals(0xFF, p[19] & 0xFF);
    }

    @Test
    public void textPacketHeaderAndEnd() {
        byte[] p = NavigationPacket.text("Turn right");

        assertEquals(20, p.length);
        assertEquals(0x5B, p[0] & 0xFF);
        assertEquals(0x4F, p[1] & 0xFF);
        assertEquals(0xFF, p[19] & 0xFF);
        assertEquals('T', p[2]);
    }

    @Test
    public void textPacketIsTruncatedToSeventeenBytes() {
        byte[] p = NavigationPacket.text("0123456789ABCDEFGHIJ");

        assertEquals(20, p.length);
        assertEquals('0', p[2]);
        assertEquals('G', p[18]);
        assertEquals(0xFF, p[19] & 0xFF);
    }

    @Test
    public void textPacketNeverSplitsUtf8Characters() {
        // 10 x 'e with acute' = 20 bytes; only 8 fit in the 17-byte payload.
        byte[] p = NavigationPacket.text("éééééééééé");
        String decoded = new String(p, 2, 17, StandardCharsets.UTF_8).replace("\u0000", "");

        assertEquals("éééééééé", decoded);
        assertTrue(decoded.indexOf('\uFFFD') < 0);
    }

    @Test
    public void textPacketWithEmojiStaysValidUtf8() {
        byte[] p = NavigationPacket.text("Go 🚀 now 🚀 and 🚀");
        String decoded = new String(p, 2, 17, StandardCharsets.UTF_8);

        assertTrue(decoded.indexOf('\uFFFD') < 0);
    }
}
