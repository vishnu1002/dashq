package dev.dashq.phone;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Real and synthetic frames captured from a TVS iQube over BLE.
 *
 * Offsets are 0-based indexes into the 20-byte frame.
 */
public class IqubeFrameTest {

    private static byte[] bytes(String hex) {
        byte[] out = new byte[hex.length() / 2];
        for (int i = 0; i < out.length; i++) {
            out[i] = (byte) Integer.parseInt(hex.substring(i * 2, i * 2 + 2), 16);
        }
        return out;
    }

    @Test
    public void speedFrameDecodes() {
        IqubeFrame f = IqubeFrame.parse(bytes("5A100002C60E00000000000000000000000000FF"));
        assertNotNull(f);
        assertEquals(IqubeFrame.DATA_SPEED, f.dataId);
        assertEquals(0, f.speed);
        assertEquals(18177.4, f.odometer, 0.001);
        assertEquals(0, f.trip, 0.001);
        assertEquals("ECO", f.mode);
        assertTrue(f.ignitionOn);
    }

    @Test
    public void speedFrameWithMotion() {
        IqubeFrame f = IqubeFrame.parse(bytes("5A101402C60E00000000000100000000000000FF"));
        assertNotNull(f);
        assertEquals(20, f.speed);
        assertEquals(18177.4, f.odometer, 0.001);
    }

    @Test
    public void speedFrameIgnitionOffBit() {
        IqubeFrame f = IqubeFrame.parse(bytes("5A100002C60E00000000000080000000000000FF"));
        assertNotNull(f);
        assertFalse(f.ignitionOn);
    }

    @Test
    public void speedFrameModeMapping() {
        assertEquals("ECO", modeOf(1));
        assertEquals("POWER", modeOf(2));
        assertEquals("ECO", modeOf(33));
        assertEquals("POWER", modeOf(34));
        assertEquals("ECO", modeOf(0));
        assertEquals("ECO", modeOf(7));
    }

    private static String modeOf(int modeByte) {
        byte[] frame = bytes("5A100002C60E00000000000000000000000000FF");
        frame[11] = (byte) modeByte;
        IqubeFrame f = IqubeFrame.parse(frame);
        assertNotNull(f);
        return f.mode;
    }

    @Test
    public void batteryFrameDecodes() {
        IqubeFrame f = IqubeFrame.parse(bytes("5A136103FC0600000000000000000000000000FF"));
        assertNotNull(f);
        assertEquals(IqubeFrame.DATA_BATTERY, f.dataId);
        assertEquals(97, f.battery);
        assertEquals(102.0, f.range, 0.001);
        assertEquals(6, f.flag5);
    }

    @Test
    public void batteryFrameZeroRange() {
        byte[] frame = new byte[20];
        frame[0] = 0x5A;
        frame[1] = 0x13;
        frame[19] = (byte) 0xFF;

        IqubeFrame f = IqubeFrame.parse(frame);
        assertNotNull(f);
        assertEquals(0, f.battery);
        assertEquals(0.0, f.range, 0.001);
    }

    @Test
    public void tripFrameDecodes() {
        byte[] frame = new byte[20];
        frame[0] = 0x5A;
        frame[1] = 0x19;
        frame[3] = 0x01;
        frame[4] = 0x23; // 291 -> 29.1 km
        frame[9] = 0x04;
        frame[10] = 0x56; // 1110 -> 111.0 km
        frame[19] = (byte) 0xFF;

        IqubeFrame f = IqubeFrame.parse(frame);
        assertNotNull(f);
        assertEquals(29.1, f.tripA, 0.001);
        assertEquals(111.0, f.tripB, 0.001);
    }

    @Test
    public void identityFrameDecodes() {
        IqubeFrame f = IqubeFrame.parse(bytes("5A7D5456536951554245424135323900000000FF"));
        assertNotNull(f);
        assertEquals(IqubeFrame.DATA_NAME, f.dataId);
        assertEquals("TVSiQUBEBA529", f.deviceName);
    }

    @Test
    public void extraFrameDecodes() {
        IqubeFrame f = IqubeFrame.parse(bytes("5A11000004006200000A000000000000000300FF"));
        assertNotNull(f);
        assertEquals(IqubeFrame.DATA_EXTRA, f.dataId);
        assertEquals(4, f.b4);
        assertEquals(0x62, f.callMuteState);
        assertEquals(0, f.lockState);
        assertEquals(0, f.trunkState);
    }

    @Test
    public void skuFrameDecodes() {
        byte[] frame = new byte[20];
        frame[0] = 0x5A;
        frame[1] = 0x6D;
        byte[] sku = "IQUBE-XYZ123".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        System.arraycopy(sku, 0, frame, 2, sku.length);
        frame[15] = 0x01;
        frame[16] = 0x2C; // 300
        frame[19] = (byte) 0xFF;

        IqubeFrame f = IqubeFrame.parse(frame);
        assertNotNull(f);
        assertEquals("IQUBE-XYZ123", f.sku);
        assertEquals(300, f.partRevision);
    }

    @Test
    public void challengeFrameIsRecognized() {
        byte[] frame = new byte[20];
        frame[0] = 0x5A;
        frame[1] = (byte) 0xF2;
        for (int i = 2; i < 18; i++) frame[i] = (byte) i;
        frame[19] = (byte) 0xFF;

        IqubeFrame f = IqubeFrame.parse(frame);
        assertNotNull(f);
        assertEquals(IqubeFrame.DATA_CHALLENGE, f.dataId);
        assertEquals("5AF202030405060708090A0B0C0D0E0F101100FF", f.challengeHex);
    }

    @Test
    public void unknownDataIdStillParses() {
        byte[] frame = bytes("5A120000000000000000000000000000000000FF");
        IqubeFrame f = IqubeFrame.parse(frame);
        assertNotNull(f);
        assertEquals(0x12, f.dataId);
    }

    @Test
    public void rejectsNonTvsFrame() {
        assertNull(IqubeFrame.parse(bytes("0011223344556677889900112233445566778899")));
        assertNull(IqubeFrame.parse(new byte[]{0x5A}));
        assertNull(IqubeFrame.parse(null));
    }

    @Test
    public void rejectsBadEndByte() {
        byte[] frame = bytes("5A100002C60E00000000000000000000000000FE");
        assertNull(IqubeFrame.parse(frame));
    }

    @Test
    public void acceptsAlternativeStartByte() {
        byte[] frame = bytes("9B136103FC0600000000000000000000000000FF");
        IqubeFrame f = IqubeFrame.parse(frame);
        assertNotNull(f);
        assertEquals(97, f.battery);
    }

    @Test
    public void checksumIsFlaggedNotEnforced() {
        // Captured cluster frames often fail the checksum but are still valid data.
        IqubeFrame f = IqubeFrame.parse(bytes("5A100002C60E00000000000000000000000000FF"));
        assertNotNull(f);
        assertFalse(f.checksumOk);
    }

    @Test
    public void validChecksumIsAccepted() {
        byte[] frame = bytes("5A100102030405060708090A0B0C0D0E0F1000FF");
        int sum = 0;
        for (int i = 0; i < 18; i++) sum += frame[i] & 0xFF;
        frame[18] = (byte) (255 - (sum % 256));

        IqubeFrame f = IqubeFrame.parse(frame);
        assertNotNull(f);
        assertTrue(f.checksumOk);
    }

    @Test
    public void versionFrameDecodes() {
        byte[] frame = new byte[20];
        frame[0] = 0x5A;
        frame[1] = (byte) 0x9D;
        frame[2] = 2;
        frame[3] = 1;
        frame[4] = 4;
        frame[19] = (byte) 0xFF;

        IqubeFrame f = IqubeFrame.parse(frame);
        assertNotNull(f);
        assertEquals("2.14", f.version);
    }

    @Test
    public void hexHelper() {
        assertEquals("5A10", IqubeFrame.hex(new byte[]{0x5A, 0x10}));
        assertEquals("", IqubeFrame.hex(new byte[0]));
    }
}
