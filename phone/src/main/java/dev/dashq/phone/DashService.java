package dev.dashq.phone;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

/**
 * Foreground service that owns the BLE link.
 *
 * The Quick Settings tile and the app UI both drive it with CONNECT/DISCONNECT,
 * so the connection survives the app being in the background.
 */
public class DashService extends Service {

    public static final String ACTION_CONNECT = "dev.dashq.phone.action.CONNECT";
    public static final String ACTION_DISCONNECT = "dev.dashq.phone.action.DISCONNECT";

    private static final String CHANNEL = "dashq_service";
    private static final int NOTIFICATION_ID = 42;

    public static void startConnect(Context context) {
        start(context, ACTION_CONNECT);
    }

    public static void startDisconnect(Context context) {
        start(context, ACTION_DISCONNECT);
    }

    private static void start(Context context, String action) {
        Intent intent = new Intent(context, DashService.class).setAction(action);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent);
        } else {
            context.startService(intent);
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null ? intent.getAction() : ACTION_CONNECT;
        android.util.Log.i(BleController.TAG, "DashService onStartCommand: " + action);

        if (!startInForeground()) {
            stopSelf();
            return START_NOT_STICKY;
        }

        BleController controller = BleController.get(this);

        if (ACTION_DISCONNECT.equals(action)) {
            controller.disconnect();
            stopForeground(STOP_FOREGROUND_REMOVE);
            stopSelf();
            return START_NOT_STICKY;
        } else {
            controller.connect();
        }
        return START_STICKY;
    }

    private boolean startInForeground() {
        NotificationManager manager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (manager.getNotificationChannel(CHANNEL) == null) {
            manager.createNotificationChannel(new NotificationChannel(
                    CHANNEL, "dashq connection", NotificationManager.IMPORTANCE_LOW));
        }
        Notification notification = new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_tile)
                .setContentTitle("dashq")
                .setContentText("Connected to your scooter")
                .setOngoing(true)
                .build();
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIFICATION_ID, notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE);
            } else {
                startForeground(NOTIFICATION_ID, notification);
            }
            return true;
        } catch (SecurityException e) {
            android.util.Log.w(BleController.TAG, "startForeground failed", e);
            return false;
        }
    }

    @Override
    public void onDestroy() {
        BleController.get(this).disconnect();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
