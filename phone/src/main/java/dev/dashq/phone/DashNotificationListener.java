package dev.dashq.phone;

import android.app.Notification;
import android.content.ComponentName;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.text.TextUtils;

import dev.dashq.phone.core.SafeText;

import java.util.Arrays;
import java.util.Locale;

/**
 * Forwards call and Google Maps navigation information to the TVS cluster.
 *
 * The cluster pops the information briefly, so packets are repeated while the
 * notification is active: every 2s for a ringing call, every 3s for navigation.
 *
 * Requires notification access (the "Notification access" button in dashq).
 */
public class DashNotificationListener extends NotificationListenerService {

    private static final byte DATA_ID_CALLER = 0x43;
    private static final String GOOGLE_MAPS = "com.google.android.apps.maps";
    private static final long CALL_STALE_MS = 3 * 60 * 1000L;
    private static final long NAV_STALE_MS = 5 * 60 * 1000L;

    private final Handler handler = new Handler(Looper.getMainLooper());

    private String callKey;
    private Runnable callRepeat;
    private byte[] lastCallInfo;
    private long callUpdatedAt;

    private String navKey;
    private Runnable navRepeat;
    private int navDistanceNext;
    private int navMinutes;
    private int navDistanceLeft;
    private int navPictogram;
    private String navInstruction;
    private long navUpdatedAt;
    private String lastNavDump = "";

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        Notification notification = sbn.getNotification();
        if (notification == null) return;
        Bundle extras = notification.extras;
        if (extras == null) return;

        handleCall(sbn, notification, extras);
        handleNavigation(sbn, notification, extras);
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn) {
        if (sbn == null) return;
        if (sbn.getKey().equals(callKey) && callRepeat != null) {
            // Keep sending briefly; ringing/ongoing reposts refresh callUpdatedAt.
            callUpdatedAt = System.currentTimeMillis() - (CALL_STALE_MS - 10_000L);
        }
        if (sbn.getKey().equals(navKey)) {
            stopNavRepeat();
        }
    }

    // ----------------------------------------------------------------- call

    private void handleCall(StatusBarNotification sbn, Notification notification, Bundle extras) {
        if (!Notification.CATEGORY_CALL.equals(notification.category)) return;

        String name = string(extras.getCharSequence(Notification.EXTRA_TITLE));
        String number = string(extras.getCharSequence(Notification.EXTRA_TEXT));
        if (TextUtils.isEmpty(name) && TextUtils.isEmpty(number)) return;

        // TVS sends one 5B 43 packet with no category byte, every 500 ms.
        String info = TextUtils.isEmpty(name) ? number : name;
        lastCallInfo = iqubeCallerPacket(info);
        callKey = sbn.getKey();
        callUpdatedAt = System.currentTimeMillis();
        startCallRepeat();
    }

    private void startCallRepeat() {
        if (callRepeat != null) return;
        callRepeat = new Runnable() {
            @Override
            public void run() {
                if (System.currentTimeMillis() - callUpdatedAt > CALL_STALE_MS) {
                    stopCallRepeat();
                    return;
                }
                if (lastCallInfo != null) BleLink.write(lastCallInfo, "caller info");
                handler.postDelayed(this, 500);
            }
        };
        handler.post(callRepeat);
    }

    private void stopCallRepeat() {
        if (callRepeat != null) {
            handler.removeCallbacks(callRepeat);
            callRepeat = null;
        }
        callKey = null;
        lastCallInfo = null;
    }

    // ------------------------------------------------------------------ nav

    private void handleNavigation(StatusBarNotification sbn, Notification notification, Bundle extras) {
        if (!GOOGLE_MAPS.equals(sbn.getPackageName())) return;
        if (!Notification.CATEGORY_NAVIGATION.equals(notification.category)) return;

        String title = string(extras.getCharSequence(Notification.EXTRA_TITLE));
        String text = string(extras.getCharSequence(Notification.EXTRA_TEXT));
        String subtext = string(extras.getCharSequence(Notification.EXTRA_SUB_TEXT));
        String bigText = string(extras.getCharSequence(Notification.EXTRA_BIG_TEXT));
        CharSequence[] lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
        String textLines = lines == null ? "" : TextUtils.join(" ", lines);

        String all = title + " " + text + " " + subtext + " " + bigText + " " + textLines;
        String dump = "Gmaps nav: title='" + title + "' text='" + text
                + "' sub='" + subtext + "' big='" + bigText + "' lines='" + textLines + "'";
        if (!dump.equals(lastNavDump)) {
            lastNavDump = dump;
            android.util.Log.d("DashqNotify", dump);
        }

        int distanceNext = 0;
        int distanceLeft = 0;
        for (double d : NavText.distances(all)) {
            if (distanceNext == 0) distanceNext = (int) Math.round(d);
            distanceLeft = Math.max(distanceLeft, (int) Math.round(d));
        }
        int minutes = NavText.minutes(all);
        if (minutes == 0) minutes = NavText.arrivalMinutes(subtext, System.currentTimeMillis());
        String instruction = NavText.cleanInstruction(pickInstruction(title, text, subtext, bigText, textLines));

        if (!sbn.getKey().equals(navKey)) {
            navDistanceLeft = 0;
        }
        navDistanceNext = distanceNext;
        navMinutes = minutes;
        navDistanceLeft = Math.max(distanceLeft, navDistanceNext);
        navPictogram = NavText.pictogram(instruction);
        navInstruction = instruction;
        navKey = sbn.getKey();
        navUpdatedAt = System.currentTimeMillis();
        startNavRepeat();
    }

    private void startNavRepeat() {
        if (navRepeat != null) return;
        navRepeat = new Runnable() {
            @Override
            public void run() {
                if (System.currentTimeMillis() - navUpdatedAt > NAV_STALE_MS) {
                    stopNavRepeat();
                    return;
                }
                int count = navInstruction.length() > 17 ? 2 : 1;
                BleLink.write(NavigationPacket.control(
                        navDistanceNext, navMinutes, navDistanceLeft, navPictogram, count), "nav control");
                if (!TextUtils.isEmpty(navInstruction)) {
                    BleLink.write(NavigationPacket.text(navInstruction), "nav text");
                }
                handler.postDelayed(this, 1000);
            }
        };
        handler.post(navRepeat);
    }

    private void stopNavRepeat() {
        if (navRepeat != null) {
            handler.removeCallbacks(navRepeat);
            navRepeat = null;
        }
        navKey = null;
        navDistanceLeft = 0;
        navInstruction = null;
    }

    // ---------------------------------------------------------------- utils

    private static String string(CharSequence value) {
        return value == null ? "" : value.toString();
    }

    private static String pickInstruction(String title, String text, String subtext, String bigText, String textLines) {
        for (String candidate : new String[]{text, title, bigText, textLines, subtext}) {
            if (candidate == null || candidate.isEmpty()) continue;
            if (candidate.matches("(?i)^\\s*\\d+(?:\\.\\d+)?\\s*(km|m|mi|ft)\\s*$")) continue;
            String lower = candidate.toLowerCase(Locale.ROOT);
            if (lower.contains("turn") || lower.contains("head") || lower.contains("continue")
                    || lower.contains("roundabout") || lower.contains("merge")
                    || lower.contains("exit") || lower.contains("destination")
                    || lower.contains("onto") || lower.contains("keep")) {
                return candidate;
            }
        }
        return text.isEmpty() ? title : text;
    }

    /** 5B 43 <utf8 caller text> padding FF - the iQube caller packet, no category byte. */
    private static byte[] iqubeCallerPacket(String text) {
        byte[] bytes = SafeText.truncateUtf8(text, 17)
                .getBytes(java.nio.charset.StandardCharsets.UTF_8);
        byte[] packet = new byte[20];
        packet[0] = 0x5B;
        packet[1] = DATA_ID_CALLER;
        System.arraycopy(bytes, 0, packet, 2, bytes.length);
        packet[19] = (byte) 0xFF;
        return packet;
    }

    @Override
    public void onListenerDisconnected() {
        super.onListenerDisconnected();
        stopCallRepeat();
        stopNavRepeat();
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        stopCallRepeat();
        stopNavRepeat();
    }

    @Override
    public void onListenerConnected() {
        super.onListenerConnected();
        ComponentName component = new ComponentName(this, DashNotificationListener.class);
        android.util.Log.i("DashqNotify", "Notification listener connected: " + component.flattenToShortString());
    }
}
