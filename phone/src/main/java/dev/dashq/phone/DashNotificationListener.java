package dev.dashq.phone;

import android.app.Notification;
import android.content.ComponentName;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.text.TextUtils;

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

    private final Handler handler = new Handler(Looper.getMainLooper());

    private String callKey;
    private Runnable callRepeat;
    private byte[] lastCallName;
    private byte[] lastCallNumber;

    private String navKey;
    private Runnable navRepeat;
    private int navDistanceNext;
    private int navMinutes;
    private int navDistanceLeft;
    private int navPictogram;
    private String navInstruction;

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
        if (sbn.getKey().equals(callKey)) {
            stopCallRepeat();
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

        lastCallName = TextUtils.isEmpty(name) ? null : contactPacket(name, (byte) 2);
        lastCallNumber = TextUtils.isEmpty(number) ? null : contactPacket(number, (byte) 1);
        callKey = sbn.getKey();
        startCallRepeat();
    }

    private void startCallRepeat() {
        if (callRepeat != null) return;
        callRepeat = new Runnable() {
            @Override
            public void run() {
                if (lastCallName != null) BleLink.write(lastCallName, "caller name");
                if (lastCallNumber != null) BleLink.write(lastCallNumber, "caller number");
                handler.postDelayed(this, 2000);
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
        lastCallName = null;
        lastCallNumber = null;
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
        android.util.Log.i("DashqNotify", "Gmaps nav: title='" + title + "' text='" + text
                + "' sub='" + subtext + "' big='" + bigText + "' lines='" + textLines + "'");
        for (String key : extras.keySet()) {
            Object value = extras.get(key);
            String dump = String.valueOf(value);
            if (dump.length() > 120) dump = dump.substring(0, 120) + "...";
            android.util.Log.i("DashqNotify", "  extra " + key + " = " + dump);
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
        startNavRepeat();
    }

    private void startNavRepeat() {
        if (navRepeat != null) return;
        navRepeat = new Runnable() {
            @Override
            public void run() {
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

    /** 5B 43 <category> <utf8 text> padding FF */
    private static byte[] contactPacket(String text, byte category) {
        byte[] bytes = text.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        if (bytes.length > 16) bytes = Arrays.copyOf(bytes, 16);
        byte[] packet = new byte[20];
        packet[0] = 0x5B;
        packet[1] = DATA_ID_CALLER;
        packet[2] = category;
        System.arraycopy(bytes, 0, packet, 3, bytes.length);
        packet[19] = (byte) 0xFF;
        return packet;
    }

    @Override
    public void onListenerConnected() {
        super.onListenerConnected();
        ComponentName component = new ComponentName(this, DashNotificationListener.class);
        android.util.Log.i("DashqNotify", "Notification listener connected: " + component.flattenToShortString());
    }
}
