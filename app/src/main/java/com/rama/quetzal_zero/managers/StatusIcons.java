package com.rama.quetzal_zero.managers;

import android.app.AlarmManager;
import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.ContentObserver;
import android.media.AudioManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.widget.TextView;

/**
 * The status icons of the system bar, drawn on the LCD: airplane mode, Bluetooth, Wi-Fi and mobile
 * data (the active network), ringer mode, do-not-disturb and a pending alarm. Battery and clock
 * have their own managers.
 */
public class StatusIcons {
    private static final String KEY_BLUETOOTH = "bluetooth_on";
    private static final String KEY_WIFI = "wifi_on";
    private static final String KEY_MOBILE_DATA = "mobile_data";
    private static final String[] RADIO_KEYS = {KEY_BLUETOOTH, KEY_WIFI, KEY_MOBILE_DATA};

    private final Context context;
    private final TextView view;
    private boolean registered = false;
    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context ctx, Intent intent) {
            update();
        }
    };

    private final ContentObserver observer = new ContentObserver(new Handler(Looper.getMainLooper())) {
        @Override
        public void onChange(boolean selfChange) {
            update();
        }
    };

    public StatusIcons(Context context, TextView view) {
        this.context = context.getApplicationContext();
        this.view = view;
    }

    public void register() {
        if (!registered) {
            IntentFilter filter = new IntentFilter();
            filter.addAction(AudioManager.RINGER_MODE_CHANGED_ACTION);
            filter.addAction(Intent.ACTION_AIRPLANE_MODE_CHANGED);
            filter.addAction(ConnectivityManager.CONNECTIVITY_ACTION);
            filter.addAction(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED);
            if (Build.VERSION.SDK_INT >= 23) {
                filter.addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED);
            }
            context.registerReceiver(receiver, filter);
            for (String key : RADIO_KEYS) {
                context.getContentResolver().registerContentObserver(Settings.Global.getUriFor(key), false, observer);
            }
            registered = true;
        }
        update();
    }

    public void unregister() {
        if (!registered) return;
        context.unregisterReceiver(receiver);
        context.getContentResolver().unregisterContentObserver(observer);
        registered = false;
    }

    private void update() {
        StringBuilder icons = new StringBuilder();
        if (isAirplaneMode()) add(icons, "AIR");
        if (isGlobalOn(KEY_BLUETOOTH)) add(icons, "BT");
        if (isWifiUp()) add(icons, "WF");
        if (isCellularUp()) add(icons, "CEL");
        AudioManager audio = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        if (audio != null) {
            int ringer = audio.getRingerMode();
            if (ringer == AudioManager.RINGER_MODE_SILENT) add(icons, "SIL");
            else if (ringer == AudioManager.RINGER_MODE_VIBRATE) add(icons, "VIB");
        }
        if (isDoNotDisturb()) add(icons, "DND");
        if (hasAlarm()) add(icons, "ALM");
        view.setText(icons.toString());
    }

    private static void add(StringBuilder sb, String icon) {
        if (sb.length() > 0) sb.append(' ');
        sb.append(icon);
    }

    private boolean isAirplaneMode() {
        try {
            return android.provider.Settings.Global.getInt(context.getContentResolver(),
                    android.provider.Settings.Global.AIRPLANE_MODE_ON, 0) == 1;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private NetworkCapabilities activeCapabilities() {
        if (Build.VERSION.SDK_INT < 23) return null;
        try {
            ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            Network network = cm == null ? null : cm.getActiveNetwork();
            return network == null ? null : cm.getNetworkCapabilities(network);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** Wi-Fi shows while the active network is Wi-Fi. */
    private boolean isWifiUp() {
        NetworkCapabilities caps = activeCapabilities();
        if (caps != null) return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
        return Build.VERSION.SDK_INT < 23 && isGlobalOn(KEY_WIFI);
    }

    /** CEL shows while mobile data is on and the active network is cellular. */
    private boolean isCellularUp() {
        NetworkCapabilities caps = activeCapabilities();
        if (caps != null) return caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR);
        return Build.VERSION.SDK_INT < 23 && isGlobalOn(KEY_MOBILE_DATA);
    }

    private boolean isGlobalOn(String key) {
        try {
            return Settings.Global.getInt(context.getContentResolver(), key, 0) != 0;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private boolean isDoNotDisturb() {
        if (Build.VERSION.SDK_INT < 23) return false;
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return false;
        int filter = nm.getCurrentInterruptionFilter();
        return filter != NotificationManager.INTERRUPTION_FILTER_ALL
                && filter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN;
    }

    private boolean hasAlarm() {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        return am != null && am.getNextAlarmClock() != null;
    }
}
