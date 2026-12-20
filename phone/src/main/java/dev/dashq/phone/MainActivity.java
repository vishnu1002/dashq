package dev.dashq.phone;

import android.Manifest;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.WindowManager;
import androidx.activity.ComponentActivity;
import dev.dashq.phone.ui.DashActions;
import dev.dashq.phone.ui.DashCompose;

/**
 * The dashq UI. The BLE link itself belongs to [DashService], so the Quick Settings tile and
 * background operation work without this activity.
 */
public class MainActivity extends ComponentActivity implements DashActions {

  private static final int REQ_PERMS = 10;
  private static final int REQ_NOTIFY = 11;
  private static final String PREF_DEBUG_LOGS = "debug_logs";
  private static final String PREF_FLOATING_NAV = "floating_nav";

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    DashCompose.setContent(this, this);

    SharedPreferences prefs = getSharedPreferences(BleController.PREFS, MODE_PRIVATE);
    DashCompose.setDebugLogs(prefs.getBoolean(PREF_DEBUG_LOGS, false));
    DashCompose.setFloatingNav(prefs.getBoolean(PREF_FLOATING_NAV, false));
  }

  // ------------------------------------------------------------ permissions

  private String[] requiredPermissions() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      return new String[] {
        Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT,
      };
    }
    return new String[] {Manifest.permission.ACCESS_FINE_LOCATION};
  }

  private boolean hasPermissions() {
    for (String p : requiredPermissions()) {
      if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) return false;
    }
    return true;
  }

  private void requestNotificationPermissionIfNeeded() {
    if (Build.VERSION.SDK_INT >= 33
        && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED) {
      requestPermissions(new String[] {Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIFY);
    }
  }

  @Override
  public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
    super.onRequestPermissionsResult(requestCode, permissions, results);
    if (requestCode == REQ_NOTIFY) return;
    if (requestCode != REQ_PERMS) return;
    if (hasPermissions()) {
      DashService.startConnect(this);
      requestNotificationPermissionIfNeeded();
    } else {
      android.widget.Toast.makeText(
              this, "Bluetooth permissions are required", android.widget.Toast.LENGTH_SHORT)
          .show();
    }
  }

  // ---------------------------------------------------------------- actions

  @Override
  public void connect() {
    if (!hasPermissions()) {
      requestPermissions(requiredPermissions(), REQ_PERMS);
      return;
    }
    requestNotificationPermissionIfNeeded();
    DashService.startConnect(this);
  }

  @Override
  public void disconnect() {
    DashService.startDisconnect(this);
  }

  @Override
  public void clearLog() {
    BleController.get(this).clearLog();
  }

  @Override
  public void mark() {
    BleController.get(this).mark();
  }

  @Override
  public void sendRiderName(String name) {
    BleController.get(this).sendRiderName(name);
  }

  @Override
  public void openNotificationAccess() {
    startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
  }

  @Override
  public void setDebugLogs(boolean enabled) {
    getSharedPreferences(BleController.PREFS, MODE_PRIVATE)
        .edit()
        .putBoolean(PREF_DEBUG_LOGS, enabled)
        .apply();
    DashCompose.setDebugLogs(enabled);
  }

  @Override
  public void setFloatingNav(boolean enabled) {
    getSharedPreferences(BleController.PREFS, MODE_PRIVATE)
        .edit()
        .putBoolean(PREF_FLOATING_NAV, enabled)
        .apply();
    DashCompose.setFloatingNav(enabled);
  }

  @Override
  public void setOverspeedLimit(int kmh) {
    BleController.get(this).setOverspeedLimit(kmh);
  }

  @Override
  public void setServiceInterval(int km) {
    BleController.get(this).setServiceInterval(km);
  }

  @Override
  public void resetService() {
    BleController.get(this).resetService();
  }

  @Override
  public void setDemoActive(boolean active) {
    DashCompose.setDemoActive(active);
  }

  @Override
  public void resetTrip(int trip) {
    BleController.get(this).resetTrip(trip);
  }

  @Override
  public void deleteRide(long startedAt) {
    BleController.get(this).deleteRide(startedAt);
  }

  @Override
  public void clearRides() {
    BleController.get(this).clearRides();
  }

  @Override
  public void exportRides(Uri uri) {
    BleController.get(this).exportRides(uri);
  }

  @Override
  public void importRides(Uri uri) {
    BleController.get(this).importRides(uri);
  }
}
