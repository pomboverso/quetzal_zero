package com.rama.quetzal_zero.managers;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.widget.TextView;

/** Battery readout for the corner of the LCD: "85%", or "85%+" while plugged in. */
public class BatteryStatusManager {
    private final Context context;
    private final TextView view;
    private boolean registered = false;
    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context ctx, Intent intent) {
            update(intent);
        }
    };

    public BatteryStatusManager(Context context, TextView view) {
        this.context = context.getApplicationContext();
        this.view = view;
    }

    private void update(Intent intent) {
        if (intent == null) return;
        int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
        if (level < 0 || scale <= 0) return;
        int levelPct = Math.round(level * 100f / scale);
        boolean plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
        view.setText(levelPct + "%" + (plugged ? "+" : ""));
    }

    public void register() {
        if (registered) return;
        Intent sticky = context.registerReceiver(receiver, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        registered = true;
        update(sticky);
    }

    public void unregister() {
        if (!registered) return;
        context.unregisterReceiver(receiver);
        registered = false;
    }
}
