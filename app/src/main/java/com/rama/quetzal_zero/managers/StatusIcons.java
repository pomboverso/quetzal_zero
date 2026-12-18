package com.rama.quetzal_zero.managers;

import android.app.AlarmManager;
import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioManager;
import android.os.Build;
import android.widget.TextView;

/**
 * The status icons of the system bar, drawn on the LCD. Only things that can be read without any
 * permission (this app deliberately declares none): airplane mode, ringer mode, do-not-disturb
 * and a pending alarm. Battery and clock have their own managers.
 */
public class StatusIcons {
    private final Context context;
    private final TextView view;
    private boolean registered = false;
    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context ctx, Intent intent) {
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
            filter.addAction(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED);
            if (Build.VERSION.SDK_INT >= 23) {
                filter.addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED);
            }
            context.registerReceiver(receiver, filter);
            registered = true;
        }
        update();
    }

    public void unregister() {
        if (!registered) return;
        context.unregisterReceiver(receiver);
        registered = false;
    }

    private void update() {
        StringBuilder icons = new StringBuilder();
        if (isAirplaneMode()) add(icons, "AIR");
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
