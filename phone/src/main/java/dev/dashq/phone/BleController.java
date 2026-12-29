package dev.dashq.phone;

import android.Manifest;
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
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelUuid;
import android.service.quicksettings.TileService;
import android.util.Log;
import dev.dashq.phone.core.RangeAnalytics;
import dev.dashq.phone.core.RangeInsight;
import dev.dashq.phone.core.RideSnapshot;
import dev.dashq.phone.core.RideStateMachine;
import dev.dashq.phone.core.SafeText;
import dev.dashq.phone.core.WriteQueue;
import dev.dashq.phone.data.RideHistoryStore;
import dev.dashq.phone.data.RideRecord;
import dev.dashq.phone.ui.DashCompose;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Owns the BLE link to the TVS cluster, independent of any activity.
 *
 * <p>It lives in the app process and is driven by [DashService] (foreground) so a Quick Settings
 * tile can connect and disconnect in the background.
 */
public final class BleController {

  public static final String TAG = "DashqBle";

  public static final String PREFS = "dashq";
  public static final String PREF_CONNECTED = "ble_connected";
  public static final String PREF_OVERSPEED = "overspeed_kmh";
  public static final String PREF_SERVICE_INTERVAL = "service_interval_km";
  public static final String PREF_SERVICE_ODO = "service_odo";
  public static final String ALERT_CHANNEL = "dashq_alerts";

  private static final UUID SERVICE_UUID = UUID.fromString("5456534D-5647-5341-5342-454E544F5251");
  private static final UUID READ_UUID = UUID.fromString("00005354-0000-1000-8000-00805f9b34fb");
  private static final UUID WRITE_UUID = UUID.fromString("00005352-0000-1000-8000-00805f9b34fb");
  private static final UUID CCC_UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb");

  private static BleController instance;

  public static synchronized BleController get(Context context) {
    if (instance == null) {
      instance = new BleController(context.getApplicationContext());
    }
    return instance;
  }

  private final Context context;
  private final Handler handler = new Handler(Looper.getMainLooper());
  private final RideStateMachine rideMachine = new RideStateMachine();
  private final RangeAnalytics rangeAnalytics = new RangeAnalytics();
  private final WriteQueue writeQueue = new WriteQueue();
  private final ExecutorService logExecutor = Executors.newSingleThreadExecutor();

  private RideHistoryStore rideStore;
  private RideSnapshot lastRide;
  private boolean wasRiding;
  private int rideStartBattery = -1;
  private int lastBatteryPct = -1;
  private double lastDte = -1;
  private int lastSpeed = -1;
  private String lastLink = "Idle";
  private long lastWidgetUpdateAt;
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
  private boolean writeInFlight;
  private boolean bondReceiverRegistered;

  private BleController(Context context) {
    this.context = context;
    loadSettings();
    initLogFile();
    registerBondReceiver();
  }

  // --------------------------------------------------------------- settings

  private void loadSettings() {
    SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    overspeedLimit = prefs.getInt(PREF_OVERSPEED, 0);
    serviceIntervalKm = prefs.getInt(PREF_SERVICE_INTERVAL, 6000);
    serviceOdo = prefs.getInt(PREF_SERVICE_ODO, 0);
    DashCompose.setOverspeedLimit(overspeedLimit);
    DashCompose.setServiceIntervalKm(serviceIntervalKm);

    rideStore = new RideHistoryStore(new File(context.getFilesDir(), "rides.tsv"));
    DashCompose.setRides(rideStore.load());
  }

  public void setOverspeedLimit(int kmh) {
    overspeedLimit = Math.max(0, kmh);
    overspeedActive = false;
    prefs().edit().putInt(PREF_OVERSPEED, overspeedLimit).apply();
    DashCompose.setOverspeedLimit(overspeedLimit);
  }

  public void setServiceInterval(int km) {
    if (km <= 0) return;
    serviceIntervalKm = km;
    prefs().edit().putInt(PREF_SERVICE_INTERVAL, km).apply();
    DashCompose.setServiceIntervalKm(km);
    if (lastOdometer >= 0) updateService(lastOdometer);
  }

  public void resetService() {
    if (lastOdometer < 0) {
      toast("No odometer yet");
      return;
    }
    serviceOdo = (int) Math.round(lastOdometer);
    prefs().edit().putInt(PREF_SERVICE_ODO, serviceOdo).apply();
    updateService(lastOdometer);
    event("Service reset at " + serviceOdo + " km");
  }

  private SharedPreferences prefs() {
    return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
  }

  // ------------------------------------------------------------------ logging

  private void initLogFile() {
    File dir = new File(context.getExternalFilesDir(null), "logs");
    if (!dir.exists() && !dir.mkdirs()) {
      Log.w(TAG, "Could not create log directory " + dir);
      return;
    }
    String name =
        "dashq-" + new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(new Date()) + ".log";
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

  private void appendRaw(String line) {
    writeLogLine(line);
    DashCompose.addRaw(line);
  }

  // ------------------------------------------------------------------ status

  private void setStatus(String text) {
    lastLink = text;
    DashCompose.setLink(text);
    Log.i(TAG, text);
    maybeUpdateWidget();
  }

  /** Keeps the home-screen widget in sync, at most once every 5 seconds. */
  private void maybeUpdateWidget() {
    long now = System.currentTimeMillis();
    if (now - lastWidgetUpdateAt < 5000) return;
    lastWidgetUpdateAt = now;

    context
        .getSharedPreferences(DashWidgetProvider.PREFS, Context.MODE_PRIVATE)
        .edit()
        .putString("speed", lastSpeed >= 0 ? lastSpeed + " km/h" : "-- km/h")
        .putString(
            "battery", lastBatteryPct >= 0 ? "Battery " + lastBatteryPct + "%" : "Battery --")
        .putString(
            "range",
            lastDte >= 0 ? String.format(Locale.ROOT, "Range %.1f km", lastDte) : "Range --")
        .putString("link", lastLink)
        .apply();
    DashWidgetProvider.refresh(context);
  }

  private void setLink(String text) {
    lastLink = text;
    DashCompose.setLink(text);
  }

  private void setConnectedPref(boolean connected) {
    prefs().edit().putBoolean(PREF_CONNECTED, connected).apply();
    try {
      TileService.requestListeningState(
          context, new ComponentName(context, DashTileService.class));
    } catch (Exception ignored) {
    }
  }

  private void toast(String text) {
    handler.post(() -> DashCompose.showMessage(text));
  }

  // -------------------------------------------------------------- permissions

  public boolean hasPermissions() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      return context.checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN)
              == PackageManager.PERMISSION_GRANTED
          && context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)
              == PackageManager.PERMISSION_GRANTED;
    }
    return context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
        == PackageManager.PERMISSION_GRANTED;
  }

  // ------------------------------------------------------------------ scanning

  public void connect() {
    Log.i(TAG, "connect requested");
    if (!hasPermissions()) {
      setStatus("Grant Bluetooth permissions in dashq");
      return;
    }
    startScan();
  }

  private void startScan() {
    BluetoothManager manager =
        (BluetoothManager) context.getSystemService(Context.BLUETOOTH_SERVICE);
    adapter = manager != null ? manager.getAdapter() : null;
    if (adapter == null || !adapter.isEnabled()) {
      toast("Turn Bluetooth on first");
      return;
    }

    BluetoothDevice bonded = findBondedIqube();
    if (bonded != null) {
      connectDevice(bonded, bonded.getName());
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
    ScanSettings settings =
        new ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build();
    try {
      scanner.startScan(null, settings, scanCallback);
    } catch (SecurityException e) {
      scanning = false;
      toast("Bluetooth permission missing");
      return;
    }
    handler.postDelayed(scanTimeoutRunnable, 20000);
  }

  private final Runnable scanTimeoutRunnable =
      () -> {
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

  private final ScanCallback scanCallback =
      new ScanCallback() {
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
    connectDevice(device, name);
  }

  // -------------------------------------------------------------- connecting

  private void connectDevice(BluetoothDevice device, String name) {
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
      gatt = device.connectGatt(context, autoConnect, gattCallback, BluetoothDevice.TRANSPORT_LE);
    } catch (SecurityException e) {
      toast("Bluetooth permission missing");
    }
  }

  private final Runnable reconnectRunnable =
      new Runnable() {
        @Override
        public void run() {
          if (userDisconnected || lastDevice == null) return;
          openGatt(lastDevice, true);
        }
      };

  private void scheduleReconnect() {
    if (userDisconnected || lastDevice == null) return;
    handler.removeCallbacks(reconnectRunnable);
    handler.postDelayed(reconnectRunnable, 3000);
  }

  public void disconnect() {
    userDisconnected = true;
    finalizeRide();
    pendingDevice = null;
    setConnectedPref(false);
    BleLink.setWriter(null);
    writeCharacteristic = null;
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

  public void clearLog() {
    DashCompose.clearRaw();
    writeLogLine("--- log cleared ---");
  }

  public void mark() {
    String stamp = new SimpleDateFormat("HH:mm:ss.SSS", Locale.ROOT).format(new Date());
    appendRaw("MARK " + stamp);
    toast("Marked " + stamp);
  }

  /**
   * Resets Trip A (1) or Trip B (2) on the cluster.
   *
   * <p>Mirrors BluetoothUtil.createVehicleDataArray(tripValue, isReset = true) from the TVS app: 5A
   * F1 00 FF 00 02 00 00 00 dd mm yy trip 00 01 00 00 00 00 FF.
   */
  public void resetTrip(int trip) {
    if (gatt == null || writeCharacteristic == null) {
      toast("Not connected to scooter");
      return;
    }
    Calendar calendar = Calendar.getInstance();
    byte day = (byte) calendar.get(Calendar.DAY_OF_MONTH);
    byte month = (byte) (calendar.get(Calendar.MONTH) + 1);
    byte year = (byte) Integer.parseInt(String.valueOf(calendar.get(Calendar.YEAR)).substring(2));
    byte value = (byte) trip;

    byte[] packet =
        new byte[] {
          (byte) 0x5A,
          (byte) 0xF1,
          0x00,
          (byte) 0xFF,
          0x00,
          0x02,
          0x00,
          0x00,
          0x00,
          day,
          month,
          year,
          value,
          0x00,
          0x01,
          0x00,
          0x00,
          0x00,
          0x00,
          (byte) 0xFF
        };
    writeToScooter(packet, "reset trip " + (trip == 2 ? "B" : "A"));
  }

  public void deleteRide(long startedAt) {
    logExecutor.execute(() -> {
      rideStore.delete(startedAt);
      List<RideRecord> rides = rideStore.load();
      handler.post(() -> DashCompose.setRides(rides));
    });
  }

  public void exportRides(Uri uri) {
    logExecutor.execute(() -> {
      List<RideRecord> rides = rideStore.load();
      try (OutputStream out = context.getContentResolver().openOutputStream(uri, "wt");
          BufferedWriter writer =
              out == null
                  ? null
                  : new BufferedWriter(new OutputStreamWriter(out, StandardCharsets.UTF_8))) {
        if (writer == null) {
          toast("Export failed: could not open file");
          return;
        }
        writer.write(RideRecord.csvHeader());
        writer.newLine();
        for (RideRecord ride : rides) {
          writer.write(ride.toCsvLine());
          writer.newLine();
        }
        toast("Exported " + rides.size() + " rides");
      } catch (IOException e) {
        toast("Export failed: " + e.getMessage());
      }
    });
  }

  public void importRides(Uri uri) {
    logExecutor.execute(() -> {
      try (InputStream in = context.getContentResolver().openInputStream(uri);
          BufferedReader reader =
              in == null
                  ? null
                  : new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
        if (reader == null) {
          toast("Import failed: could not open file");
          return;
        }
        List<RideRecord> records = new java.util.ArrayList<>();
        String line;
        while ((line = reader.readLine()) != null) {
          RideRecord record = RideRecord.parseCsv(line);
          if (record != null) records.add(record);
        }
        int added = rideStore.importRides(records);
        List<RideRecord> rides = rideStore.load();
        handler.post(() -> DashCompose.setRides(rides));
        toast("Imported " + added + " rides");
      } catch (IOException e) {
        toast("Import failed: " + e.getMessage());
      }
    });
  }

  // ------------------------------------------------------------------ bonding

  private final BroadcastReceiver bondReceiver =
      new BroadcastReceiver() {
        @Override
        public void onReceive(Context ctx, Intent intent) {
          BluetoothDevice device =
              Build.VERSION.SDK_INT >= 33
                  ? intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice.class)
                  : intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
          int state = intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.ERROR);
          if (device == null || pendingDevice == null) return;
          if (!device.getAddress().equals(pendingDevice.getAddress())) return;

          if (state == BluetoothDevice.BOND_BONDED) {
            openGatt(device, false);
          } else if (state == BluetoothDevice.BOND_NONE) {
            pendingDevice = null;
            setStatus("Pairing cancelled");
          }
        }
      };

  private void registerBondReceiver() {
    if (bondReceiverRegistered) return;
    IntentFilter filter = new IntentFilter(BluetoothDevice.ACTION_BOND_STATE_CHANGED);
    if (Build.VERSION.SDK_INT >= 33) {
      context.registerReceiver(bondReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
    } else {
      context.registerReceiver(bondReceiver, filter);
    }
    bondReceiverRegistered = true;
  }

  // -------------------------------------------------------------------- GATT

  private final BluetoothGattCallback gattCallback =
      new BluetoothGattCallback() {
        @Override
        public void onConnectionStateChange(BluetoothGatt g, int status, int newState) {
          handler.post(() -> {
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
              setLink("connected");
              try {
                g.discoverServices();
              } catch (SecurityException ignored) {
              }
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
              setStatus("Disconnected (status " + status + ")");
              setLink("disconnected");
              setConnectedPref(false);
              stopStatusLoop();
              if (g == gatt) {
                finalizeRide();
                BleLink.setWriter(null);
                writeCharacteristic = null;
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
          });
        }

        @Override
        public void onServicesDiscovered(BluetoothGatt g, int status) {
          handler.post(() -> {
            if (g != gatt) return;
            if (status != BluetoothGatt.GATT_SUCCESS) {
              setStatus("Service discovery failed (status " + status + ")");
              return;
            }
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
          });
        }

        @Override
        public void onDescriptorWrite(
            BluetoothGatt g, BluetoothGattDescriptor descriptor, int status) {
          handler.post(() -> {
            if (g != gatt) return;
            if (!CCC_UUID.equals(descriptor.getUuid())) return;
            if (status != BluetoothGatt.GATT_SUCCESS) {
              setStatus("Notification subscribe failed (status " + status + ")");
              return;
            }
            setStatus("Connected - waiting for data");
            setLink("ready");
            setConnectedPref(true);
            BleLink.setWriter(BleController.this::writeToScooter);
            startStatusLoop();
          });
        }

        @Override
        public void onCharacteristicWrite(
            BluetoothGatt g, BluetoothGattCharacteristic characteristic, int status) {
          handler.post(() -> {
            if (g != gatt) return;
            Log.i(TAG, "write " + characteristic.getUuid() + " status=" + status);
            writeInFlight = false;
            drainWriteQueue();
          });
        }

        @Override
        public void onCharacteristicChanged(
            BluetoothGatt g, BluetoothGattCharacteristic characteristic) {
          handleBytes(characteristic.getValue());
        }

        @Override
        public void onCharacteristicChanged(
            BluetoothGatt g, BluetoothGattCharacteristic characteristic, byte[] value) {
          handleBytes(value);
        }
      };

  // ------------------------------------------------------------------ frames

  private void handleBytes(byte[] value) {
    if (value == null || value.length == 0) return;
    String hex = IqubeFrame.hex(value);
    Log.i(TAG, "RX " + hex);
    IqubeFrame frame = IqubeFrame.parse(value);
    String time = new SimpleDateFormat("HH:mm:ss", Locale.ROOT).format(new Date());
    handler.post(() -> {
      setLink("awake - last frame " + time);
      appendRaw(hex + (frame != null ? "  -> " + frame.summary() : "  (not a TVS frame)"));
      if (frame == null) return;

      RideSnapshot rideToShow = null;
      double kmPerPercent = Double.NaN;
      double projectedRange = Double.NaN;

      if (frame.dataId == IqubeFrame.DATA_BATTERY) {
        lastBatteryPct = frame.battery;
        lastDte = frame.range;
        if (lastOdometer >= 0) {
          RangeInsight insight = rangeAnalytics.onFrame(lastOdometer, frame.battery, frame.range);
          kmPerPercent = insight.getKmPerPercent();
          projectedRange = insight.getProjectedRangeKm();
        }
      }
      if (frame.dataId == IqubeFrame.DATA_SPEED) {
        lastOdometer = frame.odometer;
        lastSpeed = frame.speed;
        checkOverspeed(frame.speed);
        updateService(frame.odometer);

        RideSnapshot ride =
            rideMachine.onFrame(
                frame.speed,
                frame.odometer,
                frame.mode,
                frame.ignitionOn,
                System.currentTimeMillis());
        rideToShow = ride;
        if (!wasRiding && ride.getActive()) {
          rideStartBattery = lastBatteryPct;
          rangeAnalytics.reset(frame.odometer, lastBatteryPct);
        } else if (wasRiding && !ride.getActive()) {
          saveRide(ride);
          rideMachine.reset();
          rideToShow = new RideSnapshot();
          rideStartBattery = -1;
        }
        lastRide = ride;
        wasRiding = ride.getActive();

        RangeInsight insight = rangeAnalytics.onFrame(frame.odometer, lastBatteryPct, lastDte);
        kmPerPercent = insight.getKmPerPercent();
        projectedRange = insight.getProjectedRangeKm();
      }
      DashCompose.applyFrame(frame, rideToShow, kmPerPercent, projectedRange);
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
      maybeUpdateWidget();
    });
  }

  // --------------------------------------------------------------- status loop

  private void startStatusLoop() {
    if (statusLoopRunning) return;
    statusLoopRunning = true;
    handler.post(statusPacketRunnable);
  }

  private void stopStatusLoop() {
    statusLoopRunning = false;
    handler.removeCallbacks(statusPacketRunnable);
  }

  private final Runnable statusPacketRunnable =
      new Runnable() {
        @Override
        public void run() {
          if (!statusLoopRunning) return;
          sendStatusPacket();
          handler.postDelayed(this, 5000);
        }
      };

  private void sendStatusPacket() {
    if (gatt == null || writeCharacteristic == null) return;
    writeToScooter(buildStatusPacket(), "phone status");
  }

  public void sendRiderName(String name) {
    if (name == null) return;
    name = name.trim();
    if (name.isEmpty()) {
      toast("Enter a rider name");
      return;
    }
    if (gatt == null || writeCharacteristic == null) {
      toast("Not connected to scooter");
      return;
    }
    byte[] nameBytes =
        SafeText.truncateUtf8(name, 17).getBytes(java.nio.charset.StandardCharsets.UTF_8);
    byte[] packet = new byte[20];
    packet[0] = 0x5B;
    packet[1] = 0x52;
    System.arraycopy(nameBytes, 0, packet, 2, nameBytes.length);
    packet[19] = (byte) 0xFF;
    writeToScooter(packet, "rider name");
  }

  private void writeToScooter(byte[] packet, String label) {
    handler.post(() -> {
      writeQueue.enqueue(packet, label);
      drainWriteQueue();
    });
  }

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

    WriteQueue.Request request = writeQueue.poll();
    if (request == null) return;

    boolean started;
    try {
      if (Build.VERSION.SDK_INT >= 33) {
        int result =
            gatt.writeCharacteristic(
                characteristic,
                request.getData(),
                BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT);
        started = result == android.bluetooth.BluetoothStatusCodes.SUCCESS;
      } else {
        characteristic.setWriteType(BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT);
        characteristic.setValue(request.getData());
        started = gatt.writeCharacteristic(characteristic);
      }
    } catch (SecurityException e) {
      started = false;
    }

    if (!started) {
      if (writeQueue.requeueForRetry(request)) {
        handler.postDelayed(this::drainWriteQueue, 250);
      } else {
        Log.w(TAG, "Dropped write after max retries: " + request.getLabel());
        handler.post(this::drainWriteQueue);
      }
      return;
    }
    writeInFlight = true;
    appendRaw("TX " + IqubeFrame.hex(request.getData()) + "  (" + request.getLabel() + ")");
  }

  private byte[] buildStatusPacket() {
    byte[] packet = new byte[20];
    packet[0] = 0x5B;
    packet[1] = 0x4A;

    int battery = 0;
    BatteryManager manager = (BatteryManager) context.getSystemService(Context.BATTERY_SERVICE);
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
    packet[10] = 0;
    packet[11] = 0;
    packet[18] = 0;
    packet[19] = (byte) 0xFF;
    return packet;
  }

  // --------------------------------------------------------------- ride data

  private void saveRide(RideSnapshot ride) {
    if (ride.getDistanceKm() <= 0) return;
    RideRecord record =
        new RideRecord(
            ride.getStartedAtMs(),
            ride.getLastTimestampMs(),
            ride.getDistanceKm(),
            ride.getMovingSeconds(),
            ride.getAverageSpeedKmh(),
            ride.getTopSpeedKmh(),
            ride.getEcoKm(),
            ride.getPowerKm(),
            rideStartBattery,
            lastBatteryPct,
            ride.getSpeedSamples());
    logExecutor.execute(() -> {
      rideStore.append(record);
      List<RideRecord> rides = rideStore.load();
      handler.post(() -> DashCompose.setRides(rides));
    });
    appendRaw(
        String.format(
            Locale.ROOT,
            "RIDE saved %.2f km in %d s",
            ride.getDistanceKm(),
            ride.getMovingSeconds()));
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

  // ------------------------------------------------------------------ alerts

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
        && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED) {
      return;
    }
    NotificationManager manager =
        (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
    if (manager == null) return;
    if (manager.getNotificationChannel(ALERT_CHANNEL) == null) {
      manager.createNotificationChannel(
          new NotificationChannel(
              ALERT_CHANNEL, "dashq alerts", NotificationManager.IMPORTANCE_DEFAULT));
    }
    Notification notification =
        new Notification.Builder(context, ALERT_CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("dashq")
            .setContentText(text)
            .setAutoCancel(true)
            .build();
    manager.notify((int) (System.currentTimeMillis() & 0x7FFFFFFF), notification);
  }

  // ------------------------------------------------------------------ cleanup
  // singleton lives for process lifetime; service/activity call disconnect() when needed
}
