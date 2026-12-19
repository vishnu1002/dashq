package dev.dashq.phone;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Real frames captured from a TVS iQube over BLE.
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
    }

    @Test
    public void speedFrameWithMotion() {
        IqubeFrame f = IqubeFrame.parse(bytes("5A101402C60E00000000000100000000000000FF"));
        assertNotNull(f);
        assertEquals(20, f.speed);
        assertEquals(18177.4, f.odometer, 0.001);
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
    public void rejectsNonTvsFrame() {
        assertNull(IqubeFrame.parse(bytes("0011223344556677889900112233445566778899")));
        assertNull(IqubeFrame.parse(new byte[]{0x5A}));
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
    public void hexHelper() {
        assertEquals("5A10", IqubeFrame.hex(new byte[]{0x5A, 0x10}));
    }
}
