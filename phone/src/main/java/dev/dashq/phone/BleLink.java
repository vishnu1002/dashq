package dev.dashq.phone;

/**
 * Bridge between the notification listener and the active BLE connection.
 * The writer is set by MainActivity while the scooter is connected.
 */
public final class BleLink {

    public interface Writer {
        void write(byte[] data, String label);
    }

    private static volatile Writer writer;

    private BleLink() {
    }

    public static void setWriter(Writer newWriter) {
        writer = newWriter;
    }

    public static boolean write(byte[] data, String label) {
        Writer current = writer;
        if (current == null) return false;
        current.write(data, label);
        return true;
    }
}
