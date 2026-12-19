package dev.dashq.phone;

import android.content.SharedPreferences;
import android.graphics.drawable.Icon;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

/**
 * Quick Settings tile: tap to connect in the background, tap again to disconnect.
 *
 * All the work happens in [DashService]; the tile never opens the app.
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

        SharedPreferences prefs = getSharedPreferences(BleController.PREFS, MODE_PRIVATE);
        boolean connected = prefs.getBoolean(BleController.PREF_CONNECTED, false);

        if (connected) {
            DashService.startDisconnect(this);
            prefs.edit().putBoolean(BleController.PREF_CONNECTED, false).apply();
        } else {
            DashService.startConnect(this);
        }
        updateTile();
    }

    private void updateTile() {
        Tile tile = getQsTile();
        if (tile == null) return;
        boolean connected = getSharedPreferences(BleController.PREFS, MODE_PRIVATE)
                .getBoolean(BleController.PREF_CONNECTED, false);
        tile.setState(connected ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        tile.setLabel("dashq");
        tile.setIcon(Icon.createWithResource(this, R.drawable.ic_tile));
        tile.updateTile();
    }
}
