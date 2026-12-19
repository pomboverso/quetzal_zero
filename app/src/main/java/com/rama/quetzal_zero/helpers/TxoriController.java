package com.rama.quetzal_zero.helpers;

import android.app.Activity;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.View;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import com.rama.quetzal_zero.R;
import com.rama.quetzal_zero.adapters.TxoriRowAdapter;
import com.rama.quetzal_zero.managers.DeviceThemeManager;
import com.rama.quetzal_zero.managers.NotifyManager;
import com.rama.quetzal_zero.managers.PrefsManager;
import com.rama.quetzal_zero.managers.SoundManager;
import com.rama.quetzal_zero.managers.TimerService;
import com.rama.quetzal_zero.managers.ZoomManager;
import com.rama.quetzal_zero.widgets.Keyboard;

import java.util.ArrayList;
import java.util.List;

/**
 * Txori on the LCD: a stopwatch and a timer. Left / right change page, enter / up / down start or pause,
 * the right soft key resets (stopwatch) or opens the timer options. Both clocks keep running in
 * the background through {@link TimerService}, which shows an ongoing notification.
 */
public class TxoriController {
    public interface Listener {
        /** Soft key labels or the visible page changed. */
        void onTxoriChanged();
    }

    private static final int TAB_WATCH = 0, TAB_TIMER = 1, TAB_COUNT = 2;
    private static final int[] TAB_NAMES = {R.string.txori_tab_stopwatch, R.string.txori_tab_timer};
    private static final int OVERLAY_NONE = 0, OVERLAY_ACTIONS = 1, OVERLAY_FORM = 2;

    private final Activity activity;
    private final Listener listener;
    private final PrefsManager prefs;
    private final Handler handler = new Handler();

    private final TextView tabs, big, sub, input;
    private final ListView listView;
    private final TxoriRowAdapter rows;

    /** False while the constructor renders: Main does not hold the controller yet. */
    private boolean ready;
    private int tab = TAB_WATCH;
    private int overlay = OVERLAY_NONE;

    // stopwatch
    private boolean watchRunning;
    private long watchStart;
    private long watchPaused;
    private final Runnable watchTicker = new Runnable() {
        @Override
        public void run() {
            if (!watchRunning) return;
            if (tab == TAB_WATCH && overlay == OVERLAY_NONE) big.setText(Hms.stopwatch(watchElapsed()));
            handler.postDelayed(this, 100);
        }
    };

    // timer
    private long timerInitialMs;
    private final Countdown timerCountdown = new Countdown(new Countdown.Listener() {
        @Override
        public void onTick(long leftMs) {
            if (tab == TAB_TIMER && overlay == OVERLAY_NONE) big.setText(Hms.clockMs(leftMs));
        }

        @Override
        public void onFinish() {
            TimerService.setTimer(activity, false, 0);
            NotifyManager.finish(activity, flash);
            if (tab == TAB_TIMER && overlay == OVERLAY_NONE) render();
        }
    });

    // overlays
    private final List<String> actionLabels = new ArrayList<>();
    private final List<Runnable> actionRuns = new ArrayList<>();
    private final StringBuilder formTime = new StringBuilder();

    /** Alpha of the flash layer: 0xB3 is 70% opacity. */
    private static final int FLASH_ALPHA = 0xB3000000;

    /** Paints a layer in the theme's highlight color (its ink) over the whole LCD a few times. */
    private final Runnable flash = new Runnable() {
        @Override
        public void run() {
            final View lcd = activity.findViewById(R.id.screen);
            if (Build.VERSION.SDK_INT < 23) return;
            final ColorDrawable yellow = new ColorDrawable((DeviceThemeManager.current(activity).ink & 0x00FFFFFF) | FLASH_ALPHA);
            for (int i = 0; i < 6; i++) {
                final boolean on = i % 2 == 0;
                handler.postDelayed(() -> lcd.setForeground(on ? yellow : null), i * 150L);
            }
        }
    };

    public TxoriController(Activity activity, Listener listener) {
        this.activity = activity;
        this.listener = listener;
        prefs = PrefsManager.getInstance(activity);
        SoundManager.init();

        tabs = activity.findViewById(R.id.txori_tabs);
        input = activity.findViewById(R.id.txori_input);
        big = activity.findViewById(R.id.txori_big);
        sub = activity.findViewById(R.id.txori_sub);
        listView = activity.findViewById(R.id.txori_list);
        rows = new TxoriRowAdapter(activity);
        listView.setAdapter(rows);
        // Tapping the clock starts or pauses it.
        View.OnClickListener tap = Haptics.onClick(v -> {
            if (overlay == OVERLAY_NONE) onEnter();
        });
        big.setOnClickListener(tap);
        sub.setOnClickListener(tap);

        timerInitialMs = Hms.toMs(Hms.normalize(prefs.getAppTimer()));
        timerCountdown.set(timerInitialMs);
        render();
        ready = true;
    }

    // ---- soft keys -----------------------------------------------------------------------

    public int leftLabel() {
        return overlay == OVERLAY_NONE ? R.string.softkey_back : R.string.softkey_cancel;
    }

    public int rightLabel() {
        if (overlay == OVERLAY_ACTIONS) return R.string.softkey_select;
        if (overlay == OVERLAY_FORM) return R.string.softkey_save;
        return tab == TAB_WATCH ? R.string.softkey_reset : R.string.softkey_options;
    }

    /** Back / left soft key. Returns false when txori has nothing to close and the launcher should leave it. */
    public boolean onBack() {
        if (overlay == OVERLAY_NONE) return false;
        overlay = OVERLAY_NONE;
        render();
        return true;
    }

    public void onOptionB() {
        if (overlay == OVERLAY_ACTIONS) runAction();
        else if (overlay == OVERLAY_FORM) saveTime();
        else if (tab == TAB_WATCH) resetWatch();
        else openActions();
    }

    // ---- keys ----------------------------------------------------------------------------

    public void onArrow(int direction) {
        if (overlay == OVERLAY_ACTIONS) {
            if (direction == Keyboard.UP || direction == Keyboard.DOWN) {
                int position = rows.move(direction == Keyboard.UP ? -1 : 1);
                if (position >= 0) listView.smoothScrollToPosition(position);
            }
            return;
        }
        if (overlay == OVERLAY_FORM) return;
        if (direction == Keyboard.UP || direction == Keyboard.DOWN) {
            onEnter(); // up / down start and pause too, so the numpad can drive it
            return;
        }
        if (direction == Keyboard.LEFT || direction == Keyboard.RIGHT) {
            tab = (tab + (direction == Keyboard.LEFT ? -1 : 1) + TAB_COUNT) % TAB_COUNT;
            render();
        }
    }

    public void onEnter() {
        if (overlay == OVERLAY_ACTIONS) {
            runAction();
        } else if (overlay == OVERLAY_FORM) {
            saveTime();
        } else if (tab == TAB_WATCH) {
            if (watchRunning) pauseWatch();
            else startWatch();
        } else {
            toggleTimer();
        }
    }

    public void onChar(char c) {
        if (overlay != OVERLAY_FORM || c < '0' || c > '9') return;
        formTime.append(c);
        if (formTime.length() > 6) formTime.deleteCharAt(0);
        renderForm();
    }

    public void onSpace() {
    }

    public void onDelete() {
        if (overlay == OVERLAY_FORM && formTime.length() > 0) {
            formTime.deleteCharAt(formTime.length() - 1);
            renderForm();
        }
    }

    public void onClear() {
        if (overlay == OVERLAY_FORM) {
            formTime.setLength(0);
            renderForm();
        }
    }

    /** Leaving the launcher for good: stop the clocks and their notification. */
    public void destroy() {
        handler.removeCallbacksAndMessages(null);
        timerCountdown.stop();
        TimerService.setTimer(activity, false, 0);
        TimerService.setStopwatch(activity, false, 0);
        SoundManager.release();
    }

    public void onShow() {
        if (overlay == OVERLAY_NONE) render();
    }

    public void refreshTheme() {
        rows.notifyDataSetChanged();
        render();
    }

    // ---- rendering -----------------------------------------------------------------------

    private void render() {
        if (overlay == OVERLAY_FORM) {
            renderForm();
            return;
        }
        if (overlay == OVERLAY_ACTIONS) {
            renderActions();
            return;
        }
        input.setVisibility(View.GONE);
        tabs.setText("<  " + activity.getString(TAB_NAMES[tab]) + "  >");
        if (tab == TAB_WATCH) {
            setBig(Hms.stopwatch(watchElapsed()));
            setSub(activity.getString(watchRunning ? R.string.txori_running
                    : watchElapsed() > 0 ? R.string.txori_paused : R.string.txori_press_enter));
        } else {
            long left = timerCountdown.getRemainingMs();
            setBig(Hms.clockMs(left));
            setSub(activity.getString(timerCountdown.isRunning() ? R.string.txori_running
                    : left < timerInitialMs && left > 0 ? R.string.txori_paused : R.string.txori_press_enter));
        }
        showList(new ArrayList<>());
        notifyChanged();
    }

    private void renderActions() {
        input.setVisibility(View.GONE);
        tabs.setText(activity.getString(R.string.softkey_options));
        big.setVisibility(View.GONE);
        sub.setVisibility(View.GONE);
        List<TxoriRowAdapter.Row> out = new ArrayList<>();
        for (String label : actionLabels) out.add(new TxoriRowAdapter.Row("", label, "", false));
        showList(out);
        rows.setHighlighted(0);
        notifyChanged();
    }

    /** The time input: the same outlined edit box as the queries in tui and mako. */
    private void renderForm() {
        tabs.setText(activity.getString(R.string.txori_form_set_time));
        listView.setVisibility(View.GONE);
        big.setVisibility(View.GONE);
        input.setText(Hms.display(formTime.toString()) + "_");
        input.setVisibility(View.VISIBLE);
        setSub(activity.getString(R.string.txori_form_time_hint));
        notifyChanged();
    }

    private void setSub(String text) {
        sub.setText(text);
        sub.setVisibility(View.VISIBLE);
    }

    private void setBig(String text) {
        float base = activity.getResources().getDimension(R.dimen.h1);
        big.setTag(R.id.zoom_base_text_size, base);
        big.setTextSize(TypedValue.COMPLEX_UNIT_PX, base * ZoomManager.getPercent(activity) / 100f);
        big.setText(text);
        big.setVisibility(View.VISIBLE);
    }

    private void showList(List<TxoriRowAdapter.Row> out) {
        rows.setRows(out);
        listView.setVisibility(out.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void notifyChanged() {
        if (ready) listener.onTxoriChanged();
    }

    // ---- options -------------------------------------------------------------------------

    private void openActions() {
        actionLabels.clear();
        actionRuns.clear();
        actionLabels.add(activity.getString(R.string.txori_action_reset));
        actionRuns.add(this::resetTimer);
        actionLabels.add(activity.getString(R.string.txori_action_set_time));
        actionRuns.add(() -> {
            formTime.setLength(0);
            formTime.append(Hms.normalize(prefs.getAppTimer()).replaceFirst("^0+", ""));
            overlay = OVERLAY_FORM;
            renderForm();
        });
        overlay = OVERLAY_ACTIONS;
        renderActions();
    }

    private void runAction() {
        int p = rows.getHighlighted();
        if (p < 0 || p >= actionRuns.size()) return;
        Runnable run = actionRuns.get(p);
        overlay = OVERLAY_NONE;
        run.run();
        if (overlay == OVERLAY_NONE) render();
    }

    private void saveTime() {
        String digits = Hms.normalize(formTime.toString());
        timerCountdown.stop();
        TimerService.setTimer(activity, false, 0);
        timerInitialMs = Hms.toMs(digits);
        timerCountdown.set(timerInitialMs);
        prefs.setAppTimer(digits);
        Toast.makeText(activity, R.string.txori_toast_timer_saved, Toast.LENGTH_SHORT).show();
        overlay = OVERLAY_NONE;
        render();
    }

    // ---- stopwatch -----------------------------------------------------------------------

    /** The ongoing notification needs the notification permission; ask the first time a clock starts. */
    private void ensureNotifications() {
        if (!MusicPermissions.notificationsGranted(activity)) MusicPermissions.requestNotifications(activity);
    }

    private long watchElapsed() {
        return watchRunning ? SystemClock.elapsedRealtime() - watchStart : watchPaused;
    }

    private void startWatch() {
        ensureNotifications();
        watchStart = SystemClock.elapsedRealtime() - watchPaused;
        watchRunning = true;
        handler.removeCallbacks(watchTicker);
        handler.post(watchTicker);
        TimerService.setStopwatch(activity, true, watchPaused);
        render();
    }

    private void pauseWatch() {
        watchPaused = SystemClock.elapsedRealtime() - watchStart;
        watchRunning = false;
        handler.removeCallbacks(watchTicker);
        TimerService.setStopwatch(activity, false, 0);
        render();
    }

    private void resetWatch() {
        handler.removeCallbacks(watchTicker);
        watchRunning = false;
        watchPaused = 0;
        TimerService.setStopwatch(activity, false, 0);
        render();
    }

    // ---- timer ---------------------------------------------------------------------------

    private void toggleTimer() {
        if (timerInitialMs <= 0) return;
        if (timerCountdown.isRunning()) {
            timerCountdown.pause();
            TimerService.setTimer(activity, false, 0);
        } else if (timerCountdown.getRemainingMs() <= 0) {
            resetTimer();
            return;
        } else {
            ensureNotifications();
            timerCountdown.start();
            TimerService.setTimer(activity, true, timerCountdown.getRemainingMs());
        }
        render();
    }

    private void resetTimer() {
        timerCountdown.set(timerInitialMs);
        TimerService.setTimer(activity, false, 0);
        if (timerInitialMs > 0) {
            ensureNotifications();
            timerCountdown.start();
            TimerService.setTimer(activity, true, timerInitialMs);
        }
        render();
    }
}
