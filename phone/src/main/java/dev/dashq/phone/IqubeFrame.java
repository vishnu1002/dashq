package dev.dashq.phone;

import java.nio.charset.StandardCharsets;

/**
 * One 20-byte frame from the TVS iQube cluster.
 *
 * <pre>
 * [0]      start byte (0x5A normal, 0x9B also accepted)
 * [1]      data id
 * [2..17]  payload
 * [18]     checksum = 255 - (sum(bytes[0..17]) % 256)
 * [19]     0xFF end byte
 * </pre>
 *
 * Field offsets follow com.tvsm.ev.utils.UtilsDashboard and
 * com.tvs.ble.feature.datareceiver.IQubeClusterDataReceiver in the TVS Connect app.
 */
public final class IqubeFrame {

    public static final int DATA_SPEED = 0x10;
    public static final int DATA_EXTRA = 0x11;
    public static final int DATA_BATTERY = 0x13;
    public static final int DATA_TRIP = 0x19;
    public static final int DATA_SKU = 0x6D;
    public static final int DATA_NAME = 0x7D;
    public static final int DATA_CHALLENGE = 0xF2;
    public static final int DATA_VERSION = 0x9D;

    public final int dataId;
    public final boolean checksumOk;
    public final byte[] raw;

    // 0x10
    public int speed;
    public double odometer;
    public String mode = "";
    public boolean ignitionOn;
    public double trip;
    public int tripMode;

    // 0x13
    public int battery;
    public double range;
    public int flag5;

    // 0x19
    public double tripA;
    public double tripB;

    // 0x11 - follows the U388SpeedometerFrameData layout
    public int dndState;
    public int callMuteState;
    public int lockState;
    public int trunkState;
    public int incomingCallState;
    public int b4;

    // 0x7D
    public String deviceName = "";

    // 0xF2
    public String challengeHex = "";

    // 0x9D / 0x6D
    public String versionHex = "";
    public String sku = "";
    public int partRevision;

    private IqubeFrame(byte[] raw, int dataId, boolean checksumOk) {
        this.raw = raw;
        this.dataId = dataId;
        this.checksumOk = checksumOk;
    }

    /** Returns null when the bytes are not a TVS frame. */
    public static IqubeFrame parse(byte[] b) {
        if (b == null || b.length < 20) return null;
        int start = b[0] & 0xFF;
        if (start != 0x5A && start != 0x9B) return null;
        if ((b[19] & 0xFF) != 0xFF) return null;

        int sum = 0;
        for (int i = 0; i < 18; i++) sum += b[i] & 0xFF;
        boolean checksumOk = ((b[18] & 0xFF) + (sum & 0xFF)) == 255;

        int dataId = b[1] & 0xFF;
        IqubeFrame f = new IqubeFrame(b.clone(), dataId, checksumOk);

        switch (dataId) {
            case DATA_SPEED: {
                f.speed = b[2] & 0xFF;
                int odo = ((b[3] & 0xFF) << 16) | ((b[4] & 0xFF) << 8) | (b[5] & 0xFF);
                f.odometer = odo / 10.0;
                int modeByte = b[11] & 0xFF;
                if (modeByte == 1) f.mode = "ECO";
                else if (modeByte == 2) f.mode = "POWER";
                else f.mode = (modeByte == 34) ? "POWER" : "ECO";
                f.ignitionOn = (b[12] & 0x80) != 0x80;
                int trip = ((b[14] & 0xFF) << 16) | ((b[15] & 0xFF) << 8) | (b[16] & 0xFF);
                f.trip = trip / 10.0;
                f.tripMode = b[18] & 0xFF;
                break;
            }
            case DATA_BATTERY: {
                f.battery = b[2] & 0xFF;
                int d2e = ((b[3] & 0xFF) << 8) | (b[4] & 0xFF);
                f.range = d2e / 10.0;
                f.flag5 = b[5] & 0xFF;
                break;
            }
            case DATA_TRIP: {
                f.tripA = (((b[3] & 0xFF) << 8) | (b[4] & 0xFF)) / 10.0;
                f.tripB = (((b[9] & 0xFF) << 8) | (b[10] & 0xFF)) / 10.0;
                break;
            }
            case DATA_EXTRA: {
                f.dndState = b[2] & 0xFF;
                f.b4 = b[4] & 0xFF;
                f.callMuteState = b[6] & 0xFF;
                f.lockState = b[11] & 0xFF;
                f.trunkState = b[12] & 0xFF;
                f.incomingCallState = b[13] & 0xFF;
                break;
            }
            case DATA_NAME: {
                int end = 2;
                while (end < 18 && b[end] != 0) end++;
                f.deviceName = new String(b, 2, end - 2, StandardCharsets.UTF_8);
                break;
            }
            case DATA_CHALLENGE: {
                f.challengeHex = hex(b);
                break;
            }
            case DATA_VERSION: {
                f.versionHex = hex(b);
                break;
            }
            case DATA_SKU: {
                f.sku = new String(b, 2, 12, StandardCharsets.UTF_8).trim();
                f.partRevision = ((b[15] & 0xFF) << 8) | (b[16] & 0xFF);
                break;
            }
            default:
                break;
        }
        return f;
    }

    public static String hex(byte[] b) {
        StringBuilder sb = new StringBuilder(b.length * 2);
        for (byte x : b) sb.append(String.format("%02X", x));
        return sb.toString();
    }

    /** Human readable one-line summary for the raw log. */
    public String summary() {
        switch (dataId) {
            case DATA_SPEED:
                return String.format("0x10 speed=%d km/h odo=%.1f km mode=%s IG=%s trip=%.1f km tripMode=%d",
                        speed, odometer, mode, ignitionOn ? "ON" : "OFF", trip, tripMode);
            case DATA_BATTERY:
                return String.format("0x13 battery=%d%% range=%.1f km flag5=%d", battery, range, flag5);
            case DATA_TRIP:
                return String.format("0x19 tripA=%.1f km tripB=%.1f km", tripA, tripB);
            case DATA_EXTRA:
                return String.format("0x11 b4=%d dnd=%d mute=%d lock=%d trunk=%d call=%d",
                        b4, dndState, callMuteState, lockState, trunkState, incomingCallState);
            case DATA_NAME:
                return "0x7D name=" + deviceName;
            case DATA_CHALLENGE:
                return "0xF2 challenge " + challengeHex;
            case DATA_SKU:
                return String.format("0x6D sku=%s partRev=%d", sku, partRevision);
            case DATA_VERSION:
                return "0x9D cluster version frame";
            default:
                return String.format("0x%02X", dataId);
        }
    }
}
