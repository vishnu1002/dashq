package dev.dashq.phone;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCallback;
import android.bluetooth.BluetoothGattCharacteristic;
import android.bluetooth.BluetoothGattDescriptor;
import android.bluetooth.BluetoothGattService;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanResult;
import android.bluetooth.le.ScanSettings;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelUuid;
import android.provider.Settings;
import android.text.InputType;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.math.BigInteger;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.UUID;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * A local-only dashboard for TVS vehicles.
 *
 * It talks directly to the vehicle's BLE cluster link, so it needs no TVS account,
 * no server and no internet permission.
 */
public class MainActivity extends Activity {

    private static final String TAG = "DashqBle";

    // From com.tvs.bike.core.bikes.IQubeBLEConnectionConfig
    private static final UUID SERVICE_UUID = UUID.fromString("5456534D-5647-5341-5342-454E544F5251");
    private static final UUID READ_UUID = UUID.fromString("00005354-0000-1000-8000-00805f9b34fb");
    private static final UUID WRITE_UUID = UUID.fromString("00005352-0000-1000-8000-00805f9b34fb");
    private static final UUID CCC_UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb");

    private static final int REQ_PERMS = 10;
    private static final long RECONNECT_DELAY_MS = 3000;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final StringBuilder rawLog = new StringBuilder();

    private BluetoothAdapter adapter;
    private BluetoothLeScanner scanner;
    private BluetoothGatt gatt;
    private BluetoothDevice pendingDevice;
    private BluetoothDevice lastDevice;
    private boolean scanning;
    private boolean userDisconnected = true;
    private int reconnectAttempts;
    private File logFile;

    private TextView statusView;
    private TextView speedView;
    private TextView batteryView;
    private TextView rangeView;
    private TextView odoView;
    private TextView tripView;
    private TextView modeView;
    private TextView ignitionView;
    private TextView lockView;
    private TextView trunkView;
    private TextView linkView;
    private TextView logView;
    private ScrollView logScroll;
    private Button connectButton;
    private Button disconnectButton;
    private BluetoothGattCharacteristic writeCharacteristic;
    private boolean statusLoopRunning;
    private EditText riderNameInput;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        initLogFile();
        buildUi();
        registerBondReceiver();
    }

    private void initLogFile() {
        File dir = new File(getExternalFilesDir(null), "logs");
        if (!dir.exists() && !dir.mkdirs()) {
            Log.w(TAG, "Could not create log directory " + dir);
            return;
        }
        String name = "dashq-" + new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(new Date()) + ".log";
        logFile = new File(dir, name);
        writeLogLine("session started");
        Log.i(TAG, "Logging frames to " + logFile);
    }

    private void writeLogLine(String line) {
        if (logFile == null) return;
        String stamp = new SimpleDateFormat("HH:mm:ss.SSS", Locale.ROOT).format(new Date());
        try (FileWriter writer = new FileWriter(logFile, true)) {
            writer.write(stamp);
            writer.write(' ');
            writer.write(line);
            writer.write('\n');
        } catch (IOException e) {
            Log.w(TAG, "Log write failed", e);
        }
    }

    // ------------------------------------------------------------------ UI

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(16);
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(this);
        title.setText("dashq");
        title.setTextSize(30);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        statusView = new TextView(this);
        statusView.setText("Idle");
        statusView.setTextSize(14);
        statusView.setPadding(0, dp(4), 0, dp(12));
        root.addView(statusView);

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);

        connectButton = new Button(this);
        connectButton.setText("Scan & connect");
        connectButton.setOnClickListener(v -> startScan());
        buttons.addView(connectButton);

        disconnectButton = new Button(this);
        disconnectButton.setText("Disconnect");
        disconnectButton.setEnabled(false);
        disconnectButton.setOnClickListener(v -> disconnect());
        buttons.addView(disconnectButton);

        root.addView(buttons);

        LinearLayout nameRow = new LinearLayout(this);
        nameRow.setOrientation(LinearLayout.HORIZONTAL);

        riderNameInput = new EditText(this);
        riderNameInput.setHint("Rider name");
        riderNameInput.setText("dashq");
        nameRow.addView(riderNameInput, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        Button nameButton = new Button(this);
        nameButton.setText("Send name");
        nameButton.setOnClickListener(v -> sendRiderName());
        nameRow.addView(nameButton);

        root.addView(nameRow);

        Button notificationButton = new Button(this);
        notificationButton.setText("Notification access");
        notificationButton.setOnClickListener(v ->
                startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        root.addView(notificationButton);

        LinearLayout logButtons = new LinearLayout(this);
        logButtons.setOrientation(LinearLayout.HORIZONTAL);

        Button clearButton = new Button(this);
        clearButton.setText("Clear log");
        clearButton.setOnClickListener(v -> {
            rawLog.setLength(0);
            logView.setText("");
            writeLogLine("--- log cleared ---");
        });
        logButtons.addView(clearButton);

        Button markButton = new Button(this);
        markButton.setText("Mark");
        markButton.setOnClickListener(v -> {
            String stamp = new SimpleDateFormat("HH:mm:ss.SSS", Locale.ROOT).format(new Date());
            appendRaw("MARK " + stamp);
            toast("Marked " + stamp);
        });
        logButtons.addView(markButton);

        root.addView(logButtons);

        speedView = addRow(root, "Speed");
        speedView.setTextSize(28);
        batteryView = addRow(root, "Battery");
        rangeView = addRow(root, "Range");
        odoView = addRow(root, "Odometer");
        tripView = addRow(root, "Trip");
        modeView = addRow(root, "Mode");
        ignitionView = addRow(root, "IG (cluster)");
        lockView = addRow(root, "b11 (lock?)");
        trunkView = addRow(root, "b12 (trunk?)");
        linkView = addRow(root, "Link");

        TextView rawTitle = new TextView(this);
        rawTitle.setText("Raw frames");
        rawTitle.setTypeface(Typeface.DEFAULT_BOLD);
        rawTitle.setPadding(0, dp(16), 0, dp(4));
        root.addView(rawTitle);

        logView = new TextView(this);
        logView.setTextSize(9);
        logView.setTypeface(Typeface.MONOSPACE);
        logView.setTextIsSelectable(true);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(logView);
        logScroll = scroll;
        root.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
    }

    private TextView addRow(LinearLayout parent, String label) {
        TextView tv = new TextView(this);
        tv.setText(label + ": --");
        tv.setTextSize(16);
        tv.setPadding(0, dp(6), 0, dp(6));
        parent.addView(tv);
        return tv;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void setStatus(String text) {
        runOnUiThread(() -> statusView.setText(text));
        Log.i(TAG, text);
    }

    private void toast(String text) {
        runOnUiThread(() -> Toast.makeText(this, text, Toast.LENGTH_SHORT).show());
    }

    // --------------------------------------------------------- permissions

    private String[] requiredPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return new String[]{
                    Manifest.permission.BLUETOOTH_SCAN,
                    Manifest.permission.BLUETOOTH_CONNECT,
            };
        }
        return new String[]{Manifest.permission.ACCESS_FINE_LOCATION};
    }

    private boolean hasPermissions() {
        for (String p : requiredPermissions()) {
            if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) return false;
        }
        return true;
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode != REQ_PERMS) return;
        if (hasPermissions()) startScan();
        else toast("Bluetooth permissions are required");
    }

    // ------------------------------------------------------------ scanning

    private void startScan() {
        if (!hasPermissions()) {
            requestPermissions(requiredPermissions(), REQ_PERMS);
            return;
        }

        BluetoothManager manager = (BluetoothManager) getSystemService(BLUETOOTH_SERVICE);
        adapter = manager != null ? manager.getAdapter() : null;
        if (adapter == null || !adapter.isEnabled()) {
            toast("Turn Bluetooth on first");
            return;
        }

        // The scooter is usually already paired and connected to TVS Connect,
        // so it does not advertise. Use the bonded device first.
        BluetoothDevice bonded = findBondedIqube();
        if (bonded != null) {
            String name = bonded.getName();
            connect(bonded, name);
            return;
        }

        scanner = adapter.getBluetoothLeScanner();
        if (scanner == null) {
            toast("Bluetooth LE is not available");
            return;
        }
        if (scanning) return;

        scanning = true;
        setStatus("Scanning for TVS iQube...");
        ScanSettings settings = new ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                .build();
        try {
            scanner.startScan(null, settings, scanCallback);
        } catch (SecurityException e) {
            scanning = false;
            toast("Bluetooth permission missing");
            return;
        }
        handler.postDelayed(() -> {
            if (scanning) {
                stopScan();
                setStatus("No iQube found - tap Scan & connect again");
            }
        }, 20000);
    }

    private void stopScan() {
        scanning = false;
        try {
            if (scanner != null) scanner.stopScan(scanCallback);
        } catch (SecurityException ignored) {
        }
    }

    private BluetoothDevice findBondedIqube() {
        try {
            for (BluetoothDevice device : adapter.getBondedDevices()) {
                String name = device.getName();
                if (name != null && name.toUpperCase(Locale.ROOT).startsWith("TVSIQUBE")) {
                    return device;
                }
            }
        } catch (SecurityException ignored) {
        }
        return null;
    }

    private final ScanCallback scanCallback = new ScanCallback() {
        @Override
        public void onScanResult(int callbackType, ScanResult result) {
            handleScanResult(result);
        }

        @Override
        public void onBatchScanResults(List<ScanResult> results) {
            for (ScanResult result : results) handleScanResult(result);
        }

        @Override
        public void onScanFailed(int errorCode) {
            scanning = false;
            setStatus("Scan failed: " + errorCode);
        }
    };

    private void handleScanResult(ScanResult result) {
        BluetoothDevice device = result.getDevice();
        if (device == null) return;

        String name = null;
        try {
            name = device.getName();
        } catch (SecurityException ignored) {
        }

        boolean match = name != null && name.toUpperCase(Locale.ROOT).startsWith("TVSIQUBE");
        if (!match && result.getScanRecord() != null) {
            List<ParcelUuid> uuids = result.getScanRecord().getServiceUuids();
            if (uuids != null) {
                for (ParcelUuid uuid : uuids) {
                    if (SERVICE_UUID.equals(uuid.getUuid())) {
                        match = true;
                        break;
                    }
                }
            }
        }
        if (!match) return;

        stopScan();
        connect(device, name);
    }

    // ----------------------------------------------------------- connecting

    private void connect(BluetoothDevice device, String name) {
        pendingDevice = device;
        lastDevice = device;
        userDisconnected = false;
        reconnectAttempts = 0;
        handler.removeCallbacks(reconnectRunnable);
        String label = (name == null || name.isEmpty()) ? device.getAddress() : name;

        if (device.getBondState() != BluetoothDevice.BOND_BONDED) {
            setStatus("Pairing with " + label + " - confirm the dialog");
            try {
                device.createBond();
            } catch (SecurityException e) {
                toast("Bluetooth permission missing");
            }
            return;
        }
        openGatt(device);
    }

    private void openGatt(BluetoothDevice device) {
        openGatt(device, false);
    }

    private void openGatt(BluetoothDevice device, boolean autoConnect) {
        setStatus((autoConnect ? "Waiting for " : "Connecting to ") + device.getAddress() + "...");
        if (gatt != null) {
            try {
                gatt.close();
            } catch (Exception ignored) {
            }
            gatt = null;
        }
        try {
            gatt = device.connectGatt(this, autoConnect, gattCallback, BluetoothDevice.TRANSPORT_LE);
        } catch (SecurityException e) {
            toast("Bluetooth permission missing");
            return;
        }
        connectButton.setEnabled(false);
        disconnectButton.setEnabled(true);
    }

    private final Runnable reconnectRunnable = new Runnable() {
        @Override
        public void run() {
            if (userDisconnected || lastDevice == null) return;
            // Let the Bluetooth stack wait for the scooter instead of retrying by hand.
            openGatt(lastDevice, true);
        }
    };

    private void scheduleReconnect() {
        if (userDisconnected || lastDevice == null) return;
        handler.removeCallbacks(reconnectRunnable);
        handler.postDelayed(reconnectRunnable, 3000);
    }

    private void disconnect() {
        userDisconnected = true;
        pendingDevice = null;
        BleLink.setWriter(null);
        stopStatusLoop();
        handler.removeCallbacks(reconnectRunnable);
        if (gatt != null) {
            try {
                gatt.disconnect();
                gatt.close();
            } catch (Exception ignored) {
            }
            gatt = null;
        }
        connectButton.setEnabled(true);
        disconnectButton.setEnabled(false);
        setStatus("Disconnected");
    }

    private final BroadcastReceiver bondReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            BluetoothDevice device = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
            int state = intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.ERROR);
            if (device == null || pendingDevice == null) return;
            if (!device.getAddress().equals(pendingDevice.getAddress())) return;

            if (state == BluetoothDevice.BOND_BONDED) {
                openGatt(device);
            } else if (state == BluetoothDevice.BOND_NONE) {
                setStatus("Pairing cancelled");
            }
        }
    };

    private void registerBondReceiver() {
        IntentFilter filter = new IntentFilter(BluetoothDevice.ACTION_BOND_STATE_CHANGED);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(bondReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(bondReceiver, filter);
        }
    }

    // -------------------------------------------------------------- GATT

    private final BluetoothGattCallback gattCallback = new BluetoothGattCallback() {
        @Override
        public void onConnectionStateChange(BluetoothGatt g, int status, int newState) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                reconnectAttempts = 0;
                handler.removeCallbacks(reconnectRunnable);
                setStatus("Connected - discovering services");
                setLink("connected");                try {
                    g.discoverServices();
                } catch (SecurityException ignored) {
                }
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                setStatus("Disconnected (status " + status + ")");
                setLink("disconnected");
                stopStatusLoop();
                if (gatt != null) {
                    try {
                        gatt.close();
                    } catch (Exception ignored) {
                    }
                    gatt = null;
                }
                scheduleReconnect();
            }
        }

        @Override
        public void onServicesDiscovered(BluetoothGatt g, int status) {
            BluetoothGattService service = g.getService(SERVICE_UUID);
            if (service == null) {
                setStatus("TVS service not found");
                return;
            }
            BluetoothGattCharacteristic read = service.getCharacteristic(READ_UUID);
            if (read == null) {
                setStatus("Read characteristic not found");
                return;
            }
            writeCharacteristic = service.getCharacteristic(WRITE_UUID);
            try {
                g.setCharacteristicNotification(read, true);
            } catch (SecurityException ignored) {
            }
            BluetoothGattDescriptor ccc = read.getDescriptor(CCC_UUID);
            if (ccc == null) {
                setStatus("CCC descriptor not found");
                return;
            }
            ccc.setValue(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE);
            try {
                g.writeDescriptor(ccc);
            } catch (SecurityException ignored) {
            }
        }

        @Override
        public void onDescriptorWrite(BluetoothGatt g, BluetoothGattDescriptor descriptor, int status) {
            if (CCC_UUID.equals(descriptor.getUuid())) {
                setStatus("Connected - waiting for data");
                setLink("ready");
                BleLink.setWriter(MainActivity.this::writeToScooter);
                startStatusLoop();
            }
        }

        @Override
        public void onCharacteristicWrite(BluetoothGatt g, BluetoothGattCharacteristic characteristic, int status) {
            Log.i(TAG, "write " + characteristic.getUuid() + " status=" + status);
        }

        @Override
        public void onCharacteristicChanged(BluetoothGatt g, BluetoothGattCharacteristic characteristic) {
            handleBytes(characteristic.getValue());
        }

        @Override
        public void onCharacteristicChanged(BluetoothGatt g, BluetoothGattCharacteristic characteristic, byte[] value) {
            handleBytes(value);
        }
    };

    // -------------------------------------------------------------- frames

    private void handleBytes(byte[] value) {
        if (value == null || value.length == 0) return;
        String hex = IqubeFrame.hex(value);
        Log.i(TAG, "RX " + hex);
        IqubeFrame frame = IqubeFrame.parse(value);
        String time = new SimpleDateFormat("HH:mm:ss", Locale.ROOT).format(new Date());
        runOnUiThread(() -> {
            setLink("awake - last frame " + time);
            appendRaw(hex + (frame != null ? "  -> " + frame.summary() : "  (not a TVS frame)"));
            if (frame != null) {
                apply(frame);
            }
        });
    }

    private void setLink(String text) {
        if (linkView != null) linkView.setText("Link: " + text);
    }

    private void apply(IqubeFrame f) {
        switch (f.dataId) {
            case IqubeFrame.DATA_SPEED:
                speedView.setText("Speed: " + f.speed + " km/h");
                odoView.setText(String.format(Locale.ROOT, "Odometer: %.1f km", f.odometer));
                modeView.setText("Mode: " + f.mode);
                ignitionView.setText("IG (cluster): " + (f.ignitionOn ? "ON" : "OFF"));
                tripView.setText(String.format(Locale.ROOT, "Trip: %.1f km (mode %d)", f.trip, f.tripMode));
                break;
            case IqubeFrame.DATA_BATTERY:
                batteryView.setText("Battery: " + f.battery + "%");
                rangeView.setText(String.format(Locale.ROOT, "Range: %.1f km", f.range));
                break;
            case IqubeFrame.DATA_TRIP:
                tripView.setText(String.format(Locale.ROOT, "Trip: A %.1f km / B %.1f km", f.tripA, f.tripB));
                break;
            case IqubeFrame.DATA_EXTRA:
                lockView.setText("b11 (lock?): " + f.lockState);
                trunkView.setText("b12 (trunk?): " + f.trunkState);
                break;
            case IqubeFrame.DATA_SKU:
                modeView.setText("SKU: " + f.sku + " rev " + f.partRevision);
                break;
            default:
                break;
        }
    }

    private void startStatusLoop() {
        if (statusLoopRunning) return;
        statusLoopRunning = true;
        handler.post(statusPacketRunnable);
    }

    private void stopStatusLoop() {
        statusLoopRunning = false;
        handler.removeCallbacks(statusPacketRunnable);
    }

    private final Runnable statusPacketRunnable = new Runnable() {
        @Override
        public void run() {
            if (!statusLoopRunning) return;
            sendStatusPacket();
            handler.postDelayed(this, 5000);
        }
    };

    /**
     * The periodic phone-status packet the TVS app writes to the cluster:
     * 5B 4A | battery/network | 78 | temperature+127 | 02 | hh mm ss ampm |
     * missed calls | network type | padding | call state | FF
     */
    private void sendStatusPacket() {
        BluetoothGattCharacteristic characteristic = writeCharacteristic;
        if (gatt == null || characteristic == null) return;
        if ((characteristic.getProperties() & BluetoothGattCharacteristic.PROPERTY_WRITE) == 0) {
            setStatus("Write characteristic is not writable");
            return;
        }
        byte[] packet = buildStatusPacket();
        writeToScooter(packet, "phone status");
    }

    private void sendRiderName() {
        String name = riderNameInput.getText().toString().trim();
        if (name.isEmpty()) {
            toast("Enter a rider name");
            return;
        }
        byte[] nameBytes = name.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        if (nameBytes.length > 17) {
            nameBytes = java.util.Arrays.copyOf(nameBytes, 17);
        }
        byte[] packet = new byte[20];
        packet[0] = 0x5B;
        packet[1] = 0x52;
        System.arraycopy(nameBytes, 0, packet, 2, nameBytes.length);
        packet[19] = (byte) 0xFF;
        writeToScooter(packet, "rider name");
    }

    private void writeToScooter(byte[] packet, String label) {
        BluetoothGattCharacteristic characteristic = writeCharacteristic;
        if (gatt == null || characteristic == null) {
            toast("Not connected");
            return;
        }
        if ((characteristic.getProperties() & BluetoothGattCharacteristic.PROPERTY_WRITE) == 0) {
            setStatus("Write characteristic is not writable");
            return;
        }
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                gatt.writeCharacteristic(characteristic, packet, BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT);
            } else {
                characteristic.setWriteType(BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT);
                characteristic.setValue(packet);
                gatt.writeCharacteristic(characteristic);
            }
            appendRaw("TX " + IqubeFrame.hex(packet) + "  (" + label + ")");
        } catch (SecurityException ignored) {
        }
    }

    private byte[] buildStatusPacket() {
        byte[] packet = new byte[20];
        packet[0] = 0x5B;
        packet[1] = 0x4A;

        int battery = 0;
        BatteryManager manager = (BatteryManager) getSystemService(BATTERY_SERVICE);
        if (manager != null) {
            battery = manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
        }
        int batteryLevel = Math.max(1, Math.min(9, battery / 11));
        int network = 4;
        packet[2] = (byte) Integer.parseInt("" + network + batteryLevel, 16);
        packet[3] = 0x78;
        packet[4] = (byte) (25 + 127);
        packet[5] = 0x02;

        Calendar now = Calendar.getInstance();
        packet[6] = (byte) now.get(Calendar.HOUR);
        packet[7] = (byte) now.get(Calendar.MINUTE);
        packet[8] = (byte) now.get(Calendar.SECOND);
        packet[9] = (byte) (now.get(Calendar.AM_PM) == 0 ? 0 : 1);
        packet[10] = 0; // missed calls
        packet[11] = 0; // network type
        packet[18] = 0; // call state
        packet[19] = (byte) 0xFF;
        return packet;
    }

    private void appendRaw(String line) {
        writeLogLine(line);
        rawLog.append(line).append('\n');
        String[] lines = rawLog.toString().split("\n");
        if (lines.length > 300) {
            rawLog.setLength(0);
            for (int i = lines.length - 300; i < lines.length; i++) {
                rawLog.append(lines[i]).append('\n');
            }
        }
        logView.setText(rawLog.toString());
        if (logScroll != null) {
            logScroll.post(() -> logScroll.fullScroll(View.FOCUS_DOWN));
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        userDisconnected = true;
        BleLink.setWriter(null);
        stopStatusLoop();
        handler.removeCallbacks(reconnectRunnable);
        stopScan();
        try {
            unregisterReceiver(bondReceiver);
        } catch (IllegalArgumentException ignored) {
        }
        if (gatt != null) {
            try {
                gatt.disconnect();
                gatt.close();
            } catch (Exception ignored) {
            }
            gatt = null;
        }
    }
}
