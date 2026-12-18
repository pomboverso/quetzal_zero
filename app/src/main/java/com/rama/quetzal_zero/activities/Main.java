package com.rama.quetzal_zero.activities;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.database.DataSetObserver;
import android.os.Build;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import com.rama.quetzal_zero.R;
import com.rama.quetzal_zero.adapters.AppListAdapter;
import com.rama.quetzal_zero.helpers.Haptics;
import com.rama.quetzal_zero.helpers.SystemBars;
import com.rama.quetzal_zero.managers.AppLabelManager;
import com.rama.quetzal_zero.managers.AppsProvider;
import com.rama.quetzal_zero.managers.BatteryStatusManager;
import com.rama.quetzal_zero.managers.ClockManager;
import com.rama.quetzal_zero.managers.DeviceThemeManager;
import com.rama.quetzal_zero.managers.FontManager;
import com.rama.quetzal_zero.managers.PrefsManager;
import com.rama.quetzal_zero.managers.ThemeManager;
import com.rama.quetzal_zero.widgets.Keyboard;

public class Main extends BaseActivity implements AppListAdapter.Listener, Keyboard.Listener {
    private static final String CURSOR = "_";

    private ClockManager clockManager;
    private BatteryStatusManager batteryStatusManager;
    private AppLabelManager labels;
    private AppsProvider appsProvider;
    private AppListAdapter adapter;
    private View lockArea;
    private ImageView lockIcon;
    private boolean profileReceiverRegistered = false;
    private final BroadcastReceiver profileStateReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            adapter.refresh();
            updateLockButton();
        }
    };
    private enum Mode {HOME, APPS, RENAME}

    private Mode mode = Mode.HOME;
    private View homeView;
    private View appsView;
    private View renameView;
    private TextView queryView;
    private TextView emptyText;
    private TextView renameInput;
    private TextView softLeft;
    private TextView softCenter;
    private TextView softRight;
    private ListView appList;
    /** App being renamed while in {@link Mode#RENAME}. */
    private AppsProvider.AppEntry renameTarget;
    private final StringBuilder renameText = new StringBuilder();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        applyRotationLock();
        setContentView(R.layout.activity_main);
        SystemBars.applyInsets(findViewById(R.id.root));
        FontManager.apply(findViewById(R.id.root), FontManager.getJersey25(this));
        homeView = findViewById(R.id.home_view);
        appsView = findViewById(R.id.apps_view);
        renameView = findViewById(R.id.rename_view);
        renameInput = findViewById(R.id.rename_input);
        softLeft = findViewById(R.id.soft_left);
        softCenter = findViewById(R.id.soft_center);
        softRight = findViewById(R.id.soft_right);
        queryView = findViewById(R.id.query_view);
        emptyText = findViewById(R.id.empty_text);
        appList = findViewById(R.id.app_list);
        lockArea = findViewById(R.id.lock_area);
        lockIcon = findViewById(R.id.lock_icon);
        lockArea.setOnClickListener(Haptics.onClick(v -> togglePrivateSpace()));
        clockManager = new ClockManager(findViewById(R.id.time), findViewById(R.id.date));
        batteryStatusManager = new BatteryStatusManager(this, findViewById(R.id.battery));
        labels = new AppLabelManager(this);
        appsProvider = new AppsProvider(this);
        adapter = new AppListAdapter(this, appsProvider, labels);
        adapter.setListener(this);
        adapter.registerDataSetObserver(new DataSetObserver() {
            @Override
            public void onChanged() {
                updateQueryViews();
            }
        });
        appList.setAdapter(adapter);
        appList.setOnItemClickListener((parent, view, position, id) -> adapter.performRowAction(position));

        // Soft keys: the keypad buttons and the labels on the screen do the same thing.
        softLeft.setOnClickListener(Haptics.onClick(v -> onOptionA()));
        softCenter.setOnClickListener(Haptics.onClick(v -> onOptionC()));
        softRight.setOnClickListener(Haptics.onClick(v -> onOptionB()));
        ((Keyboard) findViewById(R.id.keyboard)).setListener(this);

        showHome();
    }

    @Override
    protected void onResume() {
        super.onResume();
        ThemeManager.rollIfRandom(this);
        clockManager.start();
        batteryStatusManager.register();
        registerProfileReceiver();
        adapter.refresh();
        updateLockButton();
        // Home screen uses the phone (device) theme; Catppuccin is only for settings/about/dialogs.
        DeviceThemeManager.apply(this, findViewById(R.id.root));
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        // Home button / coming back from Settings: start from the home view with a clean query.
        renameTarget = null;
        adapter.setQuery("");
        showHome();
    }

    @Override
    protected void onPause() {
        super.onPause();
        clockManager.stop();
        batteryStatusManager.unregister();
        unregisterProfileReceiver();
    }

    @Override
    public void onBackPressed() {
        switch (mode) {
            case RENAME:
                closeRename();
                break;
            case APPS:
                adapter.setQuery("");
                showHome();
                break;
            default:
                // On the home view a launcher ignores back.
        }
    }

    // ---- views ---------------------------------------------------------------------------

    private void showHome() {
        mode = Mode.HOME;
        updateViews();
    }

    private void showApps() {
        mode = Mode.APPS;
        updateViews();
    }

    private void showRename(AppsProvider.AppEntry app) {
        renameTarget = app;
        renameText.setLength(0);
        renameText.append(labels.getAppLabel(app));
        mode = Mode.RENAME;
        updateRenameInput();
        updateViews();
    }

    /** Leaves the rename view and goes back to the app list (query is kept). */
    private void closeRename() {
        renameTarget = null;
        adapter.refresh();
        showApps();
    }

    /** One view visible at a time + the soft key labels that go with it. */
    private void updateViews() {
        homeView.setVisibility(mode == Mode.HOME ? View.VISIBLE : View.GONE);
        appsView.setVisibility(mode == Mode.APPS ? View.VISIBLE : View.GONE);
        renameView.setVisibility(mode == Mode.RENAME ? View.VISIBLE : View.GONE);
        softLeft.setText(mode == Mode.HOME ? R.string.softkey_apps : R.string.softkey_back);
        softCenter.setVisibility(mode == Mode.RENAME ? View.VISIBLE : View.INVISIBLE);
        softRight.setText(mode == Mode.RENAME ? R.string.softkey_save : R.string.softkey_settings);
    }

    private void scrollToStart() {
        adapter.clearHighlight();
        appList.setSelection(0);
    }

    /** Query box (shown only while there is a query) + "no matches" label. */
    private void updateQueryViews() {
        boolean hasQuery = adapter.hasQuery();
        queryView.setVisibility(hasQuery ? View.VISIBLE : View.GONE);
        queryView.setText(adapter.getQuery() + CURSOR);
        emptyText.setVisibility(hasQuery && adapter.getCount() == 0 ? View.VISIBLE : View.GONE);
    }

    private void updateRenameInput() {
        renameInput.setText(renameText.toString() + CURSOR);
    }

    // ---- rename --------------------------------------------------------------------------

    private void saveRename() {
        if (renameTarget == null) return;
        String label = renameText.toString().trim();
        if (label.isEmpty()) {
            labels.resetAppLabel(renameTarget.key); // an empty name would hide the app
        } else {
            labels.renameApp(renameTarget.key, label);
        }
        closeRename();
    }

    private void resetRename() {
        if (renameTarget == null) return;
        labels.resetAppLabel(renameTarget.key);
        closeRename();
    }

    @Override
    public void onAppLongPressed(AppsProvider.AppEntry app) {
        showRename(app);
    }

    // ---- keyboard ------------------------------------------------------------------------

    @Override
    public void onChar(char c) {
        if (mode == Mode.RENAME) {
            renameText.append(c);
            updateRenameInput();
        } else {
            appendToQuery(String.valueOf(c));
        }
    }

    @Override
    public void onSpace() {
        if (mode == Mode.RENAME) {
            if (renameText.length() == 0 || renameText.charAt(renameText.length() - 1) == ' ') return;
            renameText.append(' ');
            updateRenameInput();
            return;
        }
        // A leading space or a double space would never filter anything useful.
        String query = adapter.getQuery();
        if (query.isEmpty() || query.endsWith(" ")) return;
        appendToQuery(" ");
    }

    private void appendToQuery(String text) {
        showApps();
        adapter.setQuery(adapter.getQuery() + text);
        appList.setSelection(0);
    }

    @Override
    public void onDelete() {
        if (mode == Mode.RENAME) {
            if (renameText.length() > 0) renameText.setLength(renameText.length() - 1);
            updateRenameInput();
            return;
        }
        String query = adapter.getQuery();
        if (query.isEmpty()) return;
        adapter.setQuery(query.substring(0, query.length() - 1));
        appList.setSelection(0);
    }

    @Override
    public void onClear() {
        if (mode == Mode.RENAME) {
            renameText.setLength(0);
            updateRenameInput();
            return;
        }
        adapter.setQuery("");
        appList.setSelection(0);
    }

    @Override
    public void onEnter() {
        switch (mode) {
            case RENAME:
                saveRename();
                break;
            case APPS:
                adapter.launchHighlighted();
                break;
            default:
                showApps();
        }
    }

    @Override
    public void onArrow(int direction) {
        if (mode == Mode.RENAME) {
            // up / down = option_c (reset), left = back, right = save
            switch (direction) {
                case Keyboard.LEFT:
                    closeRename();
                    break;
                case Keyboard.RIGHT:
                    saveRename();
                    break;
                default:
                    onOptionC();
            }
            return;
        }
        switch (direction) {
            case Keyboard.LEFT:
                onBackPressed();
                return;
            case Keyboard.RIGHT:
                onEnter();
                return;
            default:
                if (mode != Mode.APPS) showApps();
                int position = adapter.moveHighlight(direction == Keyboard.UP ? -1 : 1);
                if (position != AppListAdapter.NO_HIGHLIGHT) appList.smoothScrollToPosition(position);
        }
    }

    /** Left soft key: "Apps" on the home view, "Back" everywhere else. */
    @Override
    public void onOptionA() {
        switch (mode) {
            case HOME:
                adapter.setQuery("");
                showApps();
                scrollToStart();
                break;
            default:
                onBackPressed();
        }
    }

    /** Right soft key: "Save" while renaming, otherwise Settings (the only way in). */
    @Override
    public void onOptionB() {
        if (mode == Mode.RENAME) {
            saveRename();
        } else {
            startActivity(new Intent(Main.this, Settings.class));
        }
    }

    /** Middle soft key (arrow up/down on the pad): "Reset" while renaming. */
    private void onOptionC() {
        if (mode == Mode.RENAME) resetRename();
    }

    // ---- private space -------------------------------------------------------------------

    private void updateLockButton() {
        if (!appsProvider.hasPrivateSpace()) {
            lockArea.setVisibility(View.GONE);
            return;
        }
        lockArea.setVisibility(View.VISIBLE);
        lockIcon.setImageResource(appsProvider.isPrivateSpaceLocked() ? R.drawable.px_lock : R.drawable.px_lock_open);
    }

    private void togglePrivateSpace() {
        if (!appsProvider.hasPrivateSpace()) return;
        appsProvider.setPrivateSpaceLocked(!appsProvider.isPrivateSpaceLocked());
    }

    private void registerProfileReceiver() {
        if (profileReceiverRegistered || Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return;
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_PROFILE_AVAILABLE);
        filter.addAction(Intent.ACTION_PROFILE_UNAVAILABLE);
        registerReceiver(profileStateReceiver, filter);
        profileReceiverRegistered = true;
    }

    private void unregisterProfileReceiver() {
        if (!profileReceiverRegistered) return;
        unregisterReceiver(profileStateReceiver);
        profileReceiverRegistered = false;
    }

    // ---- adapter callbacks ---------------------------------------------------------------

    @Override
    public void onAppLaunchFailed() {
        Toast.makeText(this, R.string.toast_unable_to_launch_app, Toast.LENGTH_SHORT).show();
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        if (adapter != null) {
            adapter.onTouch(event.getAction(), event.getEventTime());
        }
        return super.dispatchTouchEvent(event);
    }

    private void applyRotationLock() {
        boolean prevent = PrefsManager.getInstance(this).getBoolean(PrefsManager.PREVENT_ROTATION, false);
        if (!prevent) {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
            return;
        }
        int orientation = getResources().getConfiguration().orientation;
        if (orientation == Configuration.ORIENTATION_LANDSCAPE) {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
        } else {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        }
    }
}
