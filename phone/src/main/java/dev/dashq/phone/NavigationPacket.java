package dev.dashq.phone;

/**
 * Packets for the TVS cluster navigation screen.
 *
 * Reconstructed from BleNavigationSendData.byteArrayForNavigation in TVS Connect:
 *
 * control: 5A 4E <dist to next:2> <minutes left:2> <distance left:3> <pictogram>
 *          <string count> <nav on/off> 00 00 00 00 00 00 00 FF
 * text:    5B 4F <instruction utf8, max 17> <padding> FF
 */
public final class NavigationPacket {

    private static final byte START = 0x5A;
    private static final byte DATA_ID_NAVIGATION_CONTROL = 0x4E;
    private static final byte START_TEXT = 0x5B;
    private static final byte DATA_ID_NAVIGATION_TEXT = 0x4F;

    private NavigationPacket() {
    }

    public static byte[] control(int distanceToNextMeters, int minutesLeft,
                                 int distanceLeftMeters, int pictogram, int stringCount) {
        byte[] packet = new byte[20];
        packet[0] = START;
        packet[1] = DATA_ID_NAVIGATION_CONTROL;

        // 2-byte distance to next instruction.
        packet[2] = (byte) ((distanceToNextMeters >> 8) & 0xFF);
        packet[3] = (byte) (distanceToNextMeters & 0xFF);

        // 2-byte remaining time in minutes.
        packet[4] = (byte) ((minutesLeft >> 8) & 0xFF);
        packet[5] = (byte) (minutesLeft & 0xFF);

        // 3-byte remaining distance.
        packet[6] = (byte) ((distanceLeftMeters >> 16) & 0xFF);
        packet[7] = (byte) ((distanceLeftMeters >> 8) & 0xFF);
        packet[8] = (byte) (distanceLeftMeters & 0xFF);

        packet[9] = (byte) pictogram;
        packet[10] = (byte) stringCount;
        packet[11] = 0; // nav on/off for iQube
        packet[12] = 0;
        packet[13] = 0;
        packet[14] = 0;
        packet[15] = 0;
        packet[16] = 0;
        packet[17] = 0;
        packet[18] = 0;
        packet[19] = (byte) 0xFF;
        return packet;
    }

    public static byte[] text(String instruction) {
        byte[] bytes = instruction.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        if (bytes.length > 17) {
            bytes = java.util.Arrays.copyOf(bytes, 17);
        }
        byte[] packet = new byte[20];
        packet[0] = START_TEXT;
        packet[1] = DATA_ID_NAVIGATION_TEXT;
        System.arraycopy(bytes, 0, packet, 2, bytes.length);
        packet[19] = (byte) 0xFF;
        return packet;
    }
}
