package dev.dashq.phone;

import android.Manifest;
import androidx.activity.ComponentActivity;
import dev.dashq.phone.ui.DashActions;
import dev.dashq.phone.ui.DashCompose;
import dev.dashq.phone.core.RideSnapshot;
import dev.dashq.phone.core.RideStateMachine;
import dev.dashq.phone.core.SafeText;
import dev.dashq.phone.data.RideHistoryStore;
import dev.dashq.phone.data.RideRecord;
import android.app.AlertDialog;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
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
import android.content.SharedPreferences;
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
import android.view.WindowManager;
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
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * A local-only dashboard for TVS vehicles.
 *
 * It talks directly to the vehicle's BLE cluster link, so it needs no TVS account,
 * no server and no internet permission.
 */
public class MainActivity extends ComponentActivity implements DashActions {

    private static final String TAG = "DashqBle";

    // From com.tvs.bike.core.bikes.IQubeBLEConnectionConfig
    private static final UUID SERVICE_UUID = UUID.fromString("5456534D-5647-5341-5342-454E544F5251");
    private static final UUID READ_UUID = UUID.fromString("00005354-0000-1000-8000-00805f9b34fb");
    private static final UUID WRITE_UUID = UUID.fromString("00005352-0000-1000-8000-00805f9b34fb");
    private static final UUID CCC_UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb");

    private static final int REQ_PERMS = 10;
    private static final int REQ_NOTIFY = 11;
    private static final long RECONNECT_DELAY_MS = 3000;
    public static final String PREFS = "dashq";
    public static final String PREF_DEBUG_LOGS = "debug_logs";
    public static final String PREF_CONNECTED = "ble_connected";
    public static final String EXTRA_CONNECT = "connect";
    private static final String PREF_OVERSPEED = "overspeed_kmh";
    private static final String PREF_SERVICE_INTERVAL = "service_interval_km";
    private static final String PREF_SERVICE_ODO = "service_odo";
    private static final String ALERT_CHANNEL = "dashq_alerts";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private static MainActivity current;
    private final RideStateMachine rideMachine = new RideStateMachine();
    private final ArrayDeque<WriteRequest> writeQueue = new ArrayDeque<>();
    private final ExecutorService logExecutor = Executors.newSingleThreadExecutor();
    private boolean writeInFlight;

    private RideHistoryStore rideStore;
    private RideSnapshot lastRide;
    private boolean wasRiding;
    private int rideStartBattery = -1;
    private int lastBatteryPct = -1;
    private int overspeedLimit;
    private boolean overspeedActive;
    private int serviceIntervalKm;
    private int serviceOdo;
    private double lastOdometer = -1;
    private double lastTripA = -1;
    private double lastTripB = -1;

    private BluetoothAdapter adapter;
    private BluetoothLeScanner scanner;
    private BluetoothGatt gatt;
    private BluetoothDevice pendingDevice;
    private BluetoothDevice lastDevice;
    private boolean scanning;
    private boolean userDisconnected = true;
    private int reconnectAttempts;
    private File logFile;

    private BluetoothGattCharacteristic writeCharacteristic;
    private boolean statusLoopRunning;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        current = this;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        initLogFile();
        buildUi();
        registerBondReceiver();

        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        DashCompose.setDebugLogs(prefs.getBoolean(PREF_DEBUG_LOGS, false));

        overspeedLimit = prefs.getInt(PREF_OVERSPEED, 0);
        serviceIntervalKm = prefs.getInt(PREF_SERVICE_INTERVAL, 6000);
        serviceOdo = prefs.getInt(PREF_SERVICE_ODO, 0);
        DashCompose.setOverspeedLimit(overspeedLimit);
        DashCompose.setServiceIntervalKm(serviceIntervalKm);

        rideStore = new RideHistoryStore(new File(getFilesDir(), "rides.tsv"));
        DashCompose.setRides(rideStore.load());

        if (getIntent().getBooleanExtra(EXTRA_CONNECT, false)) {
            handler.post(this::startScan);
        }
    }

    public static MainActivity getCurrent() {
        return current;
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent != null && intent.getBooleanExtra(EXTRA_CONNECT, false)) {
            startScan();
        }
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
        File file = logFile;
        logExecutor.execute(() -> {
            try (FileWriter writer = new FileWriter(file, true)) {
                writer.write(stamp);
                writer.write(' ');
                writer.write(line);
                writer.write('\n');
            } catch (IOException e) {
                Log.w(TAG, "Log write failed", e);
            }
        });
    }

    // ------------------------------------------------------------------ UI

    private void buildUi() {
        DashCompose.setContent(this, this);
    }

    private void setStatus(String text) {
        DashCompose.setLink(text);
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

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIFY);
        }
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
        if (requestCode == REQ_NOTIFY) return;
        if (requestCode != REQ_PERMS) return;
        if (hasPermissions()) {
            startScan();
            requestNotificationPermissionIfNeeded();
        } else {
            toast("Bluetooth permissions are required");
        }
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
        handler.postDelayed(scanTimeoutRunnable, 20000);
    }

    private final Runnable scanTimeoutRunnable = () -> {
        if (scanning) {
            stopScan();
            setStatus("No iQube found - tap Connect again");
        }
    };

    private void stopScan() {
        scanning = false;
        handler.removeCallbacks(scanTimeoutRunnable);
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

    @Override
    public void disconnect() {
        userDisconnected = true;
        finalizeRide();
        pendingDevice = null;
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putBoolean(PREF_CONNECTED, false).apply();
        BleLink.setWriter(null);
        stopStatusLoop();
        handler.removeCallbacks(reconnectRunnable);
        writeQueue.clear();
        writeInFlight = false;
        if (gatt != null) {
            try {
                gatt.disconnect();
                gatt.close();
            } catch (Exception ignored) {
            }
            gatt = null;
        }
        setStatus("Disconnected");
    }

    @Override
    public void connect() {
        startScan();
    }

    @Override
    public void clearLog() {
        DashCompose.clearRaw();
        writeLogLine("--- log cleared ---");
    }

    @Override
    public void mark() {
        String stamp = new SimpleDateFormat("HH:mm:ss.SSS", Locale.ROOT).format(new Date());
        appendRaw("MARK " + stamp);
        toast("Marked " + stamp);
    }

    @Override
    public void openNotificationAccess() {
        startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
    }

    @Override
    public void setDebugLogs(boolean enabled) {
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putBoolean(PREF_DEBUG_LOGS, enabled).apply();
        DashCompose.setDebugLogs(enabled);
    }

    @Override
    public void setOverspeedLimit(int kmh) {
        overspeedLimit = Math.max(0, kmh);
        overspeedActive = false;
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putInt(PREF_OVERSPEED, overspeedLimit).apply();
        DashCompose.setOverspeedLimit(overspeedLimit);
    }

    @Override
    public void setServiceInterval(int km) {
        if (km <= 0) return;
        serviceIntervalKm = km;
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putInt(PREF_SERVICE_INTERVAL, km).apply();
        DashCompose.setServiceIntervalKm(km);
        if (lastOdometer >= 0) updateService(lastOdometer);
    }

    @Override
    public void resetService() {
        if (lastOdometer < 0) {
            toast("No odometer yet");
            return;
        }
        serviceOdo = (int) Math.round(lastOdometer);
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putInt(PREF_SERVICE_ODO, serviceOdo).apply();
        updateService(lastOdometer);
        event("Service reset at " + serviceOdo + " km");
    }

    @Override
    public void setDemoActive(boolean active) {
        DashCompose.setDemoActive(active);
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
            if (gatt != null && g != gatt) {
                try {
                    g.close();
                } catch (Exception ignored) {
                }
                return;
            }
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
                getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                        .putBoolean(PREF_CONNECTED, false).apply();
                stopStatusLoop();
                if (g == gatt) {
                    writeQueue.clear();
                    writeInFlight = false;
                    gatt = null;
                    scheduleReconnect();
                }
                try {
                    g.close();
                } catch (Exception ignored) {
                }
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
                getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                        .putBoolean(PREF_CONNECTED, true).apply();
                BleLink.setWriter(MainActivity.this::writeToScooter);
                startStatusLoop();
            }
        }

        @Override
        public void onCharacteristicWrite(BluetoothGatt g, BluetoothGattCharacteristic characteristic, int status) {
            handler.post(() -> {
                Log.i(TAG, "write " + characteristic.getUuid() + " status=" + status);
                writeInFlight = false;
                drainWriteQueue();
            });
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
                DashCompose.applyFrame(frame);
                if (frame.dataId == IqubeFrame.DATA_BATTERY) {
                    lastBatteryPct = frame.battery;
                }
                if (frame.dataId == IqubeFrame.DATA_SPEED) {
                    lastOdometer = frame.odometer;
                    checkOverspeed(frame.speed);
                    updateService(frame.odometer);

                    RideSnapshot ride = rideMachine.onFrame(
                            frame.speed, frame.odometer, frame.mode, frame.ignitionOn,
                            System.currentTimeMillis());
                    DashCompose.applyRide(ride);
                    if (!wasRiding && ride.getActive()) {
                        rideStartBattery = lastBatteryPct;
                    } else if (wasRiding && !ride.getActive()) {
                        saveRide(ride);
                        rideMachine.reset();
                        DashCompose.applyRide(new RideSnapshot());
                        rideStartBattery = -1;
                    }
                    lastRide = ride;
                    wasRiding = ride.getActive();
                }
                if (frame.dataId == IqubeFrame.DATA_TRIP) {
                    if (lastTripA > 0.5 && frame.tripA < lastTripA - 0.5) {
                        event(String.format(Locale.ROOT, "TRIP A reset (was %.1f km)", lastTripA));
                    }
                    if (lastTripB > 0.5 && frame.tripB < lastTripB - 0.5) {
                        event(String.format(Locale.ROOT, "TRIP B reset (was %.1f km)", lastTripB));
                    }
                    lastTripA = frame.tripA;
                    lastTripB = frame.tripB;
                }
            }
        });
    }

    private void setLink(String text) {
        DashCompose.setLink(text);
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

    @Override
    public void sendRiderName(String name) {
        if (name == null) return;
        name = name.trim();
        if (name.isEmpty()) {
            toast("Enter a rider name");
            return;
        }
        byte[] nameBytes = SafeText.truncateUtf8(name, 17)
                .getBytes(java.nio.charset.StandardCharsets.UTF_8);
        byte[] packet = new byte[20];
        packet[0] = 0x5B;
        packet[1] = 0x52;
        System.arraycopy(nameBytes, 0, packet, 2, nameBytes.length);
        packet[19] = (byte) 0xFF;
        writeToScooter(packet, "rider name");
    }

    private void writeToScooter(byte[] packet, String label) {
        handler.post(() -> {
            writeQueue.addLast(new WriteRequest(packet, label));
            drainWriteQueue();
        });
    }

    /**
     * Sends one write at a time. BluetoothGatt accepts a single outstanding
     * operation, so a second write while one is in flight would be dropped.
     */
    private void drainWriteQueue() {
        if (writeInFlight || writeQueue.isEmpty()) return;

        BluetoothGattCharacteristic characteristic = writeCharacteristic;
        if (gatt == null || characteristic == null) {
            writeQueue.clear();
            return;
        }
        if ((characteristic.getProperties() & BluetoothGattCharacteristic.PROPERTY_WRITE) == 0) {
            writeQueue.clear();
            setStatus("Write characteristic is not writable");
            return;
        }

        WriteRequest request = writeQueue.pollFirst();
        if (request == null) return;

        boolean started;
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                int result = gatt.writeCharacteristic(characteristic, request.data,
                        BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT);
                started = result == android.bluetooth.BluetoothStatusCodes.SUCCESS;
            } else {
                characteristic.setWriteType(BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT);
                characteristic.setValue(request.data);
                started = gatt.writeCharacteristic(characteristic);
            }
        } catch (SecurityException e) {
            started = false;
        }

        if (!started) {
            writeQueue.addFirst(request);
            handler.postDelayed(this::drainWriteQueue, 250);
            return;
        }
        writeInFlight = true;
        appendRaw("TX " + IqubeFrame.hex(request.data) + "  (" + request.label + ")");
    }

    private static final class WriteRequest {
        final byte[] data;
        final String label;

        WriteRequest(byte[] data, String label) {
            this.data = data;
            this.label = label;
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

    private void saveRide(RideSnapshot ride) {
        if (ride.getDistanceKm() <= 0) return;
        RideRecord record = new RideRecord(
                ride.getStartedAtMs(),
                ride.getLastTimestampMs(),
                ride.getDistanceKm(),
                ride.getMovingSeconds(),
                ride.getAverageSpeedKmh(),
                ride.getTopSpeedKmh(),
                ride.getEcoKm(),
                ride.getPowerKm(),
                rideStartBattery,
                lastBatteryPct);
        rideStore.append(record);
        DashCompose.setRides(rideStore.load());
        appendRaw(String.format(Locale.ROOT, "RIDE saved %.2f km in %d s",
                ride.getDistanceKm(), ride.getMovingSeconds()));
    }

    private void finalizeRide() {
        if (!wasRiding || lastRide == null) return;
        saveRide(lastRide);
        rideMachine.reset();
        wasRiding = false;
        lastRide = null;
        rideStartBattery = -1;
        DashCompose.applyRide(new RideSnapshot());
    }

    private void checkOverspeed(int speedKmh) {
        if (overspeedLimit <= 0) return;
        boolean over = speedKmh > overspeedLimit;
        if (over && !overspeedActive) {
            String message = "Overspeed: " + speedKmh + " km/h (limit " + overspeedLimit + ")";
            event(message);
            notifyAlert(message);
        }
        overspeedActive = over;
    }

    private void updateService(double odometerKm) {
        if (serviceOdo <= 0) {
            DashCompose.setServiceRemainingKm(-1);
            return;
        }
        int remaining = (int) Math.round(serviceIntervalKm - (odometerKm - serviceOdo));
        DashCompose.setServiceRemainingKm(remaining);
    }

    private void event(String text) {
        appendRaw(text);
        DashCompose.setLastEvent(text);
    }

    private void notifyAlert(String text) {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager == null) return;
        if (manager.getNotificationChannel(ALERT_CHANNEL) == null) {
            manager.createNotificationChannel(new NotificationChannel(
                    ALERT_CHANNEL, "dashq alerts", NotificationManager.IMPORTANCE_DEFAULT));
        }
        Notification notification = new Notification.Builder(this, ALERT_CHANNEL)
                .setSmallIcon(android.R.drawable.ic_dialog_alert)
                .setContentTitle("dashq")
                .setContentText(text)
                .setAutoCancel(true)
                .build();
        manager.notify((int) (System.currentTimeMillis() & 0x7FFFFFFF), notification);
    }

    private void appendRaw(String line) {
        writeLogLine(line);
        DashCompose.addRaw(line);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (current == this) current = null;
        userDisconnected = true;
        finalizeRide();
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
        logExecutor.shutdown();
    }
}
