package dev.dashq.phone;

import android.app.PendingIntent;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

/**
 * Quick Settings tile: tap to open dashq and connect, tap again to disconnect.
 *
 * The BLE link belongs to MainActivity, so the tile can only disconnect when the
 * activity is alive; a foreground service (M1) would remove that limitation.
 */
public class DashTileService extends TileService {

    @Override
    public void onStartListening() {
        super.onStartListening();
        updateTile();
    }

    @Override
    public void onClick() {
        super.onClick();

        SharedPreferences prefs = getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE);
        boolean connected = prefs.getBoolean(MainActivity.PREF_CONNECTED, false);

        if (connected) {
            MainActivity activity = MainActivity.getCurrent();
            if (activity != null) {
                activity.disconnect();
            }
            prefs.edit().putBoolean(MainActivity.PREF_CONNECTED, false).apply();
            updateTile();
            return;
        }

        Intent intent = new Intent(this, MainActivity.class)
                .putExtra(MainActivity.EXTRA_CONNECT, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (Build.VERSION.SDK_INT >= 34) {
            PendingIntent pending = PendingIntent.getActivity(
                    this, 0, intent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            startActivityAndCollapse(pending);
        } else {
            startActivityAndCollapse(intent);
        }
    }

    private void updateTile() {
        Tile tile = getQsTile();
        if (tile == null) return;
        boolean connected = getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE)
                .getBoolean(MainActivity.PREF_CONNECTED, false);
        tile.setState(connected ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        tile.setLabel("dashq");
        tile.setIcon(Icon.createWithResource(this, R.drawable.ic_tile));
        tile.updateTile();
    }
}
