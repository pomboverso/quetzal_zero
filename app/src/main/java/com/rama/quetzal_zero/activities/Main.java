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
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.graphics.PorterDuff;
import android.graphics.drawable.Drawable;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayDeque;
import java.util.Deque;

import com.rama.quetzal_zero.R;
import com.rama.quetzal_zero.adapters.AppListAdapter;
import com.rama.quetzal_zero.adapters.MenuAdapter;
import com.rama.quetzal_zero.helpers.AppSettings;
import com.rama.quetzal_zero.helpers.Haptics;
import com.rama.quetzal_zero.helpers.SettingsMenus;
import com.rama.quetzal_zero.objects.DeviceThemes;
import com.rama.quetzal_zero.helpers.SystemBars;
import com.rama.quetzal_zero.managers.AppLabelManager;
import com.rama.quetzal_zero.managers.AppsProvider;
import com.rama.quetzal_zero.managers.BatteryStatusManager;
import com.rama.quetzal_zero.managers.ClockManager;
import com.rama.quetzal_zero.managers.DeviceThemeManager;
import com.rama.quetzal_zero.helpers.Calls;
import com.rama.quetzal_zero.managers.FontManager;
import com.rama.quetzal_zero.managers.PrefsManager;
import com.rama.quetzal_zero.managers.StatusIcons;
import com.rama.quetzal_zero.managers.ZoomManager;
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
    private enum Mode {HOME, APPS, OPTIONS, RENAME, MENU, DIAL}

    private Mode mode = Mode.HOME;
    private View homeView;
    private View appsView;
    private View optionsView;
    private TextView optionRename;
    private TextView optionAppSettings;
    private TextView optionsTitle;
    private View renameView;
    private TextView queryView;
    private TextView emptyText;
    private TextView renameInput;
    private TextView softLeft;
    private TextView softCenter;
    private TextView softRight;
    private ListView appList;
    private StatusIcons statusIcons;
    private View dialView;
    private TextView dialInput;
    private Keyboard keyboard;
    private String pendingCall;
    private final StringBuilder dialText = new StringBuilder();
    private View menuView;
    private TextView menuTitle;
    private ListView menuList;
    private MenuAdapter menuAdapter;
    private final Deque<SettingsMenus.Menu> menuStack = new ArrayDeque<>();
    private final Deque<Integer> menuIndexStack = new ArrayDeque<>();
    /** App whose options (rename / app settings) are shown in {@link Mode#OPTIONS}. */
    private AppsProvider.AppEntry optionsTarget;
    /** 0 = rename, 1 = open app settings. */
    private int optionsIndex = 0;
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
        dialView = findViewById(R.id.dial_view);
        dialInput = findViewById(R.id.dial_input);
        menuView = findViewById(R.id.menu_view);
        menuTitle = findViewById(R.id.menu_title);
        menuList = findViewById(R.id.menu_list);
        menuAdapter = new MenuAdapter(this);
        menuAdapter.setListener(position -> {
            menuAdapter.moveHighlight(position - menuAdapter.getHighlighted());
            menuActivate(0);
        });
        menuList.setAdapter(menuAdapter);
        optionsView = findViewById(R.id.options_view);
        optionsTitle = findViewById(R.id.options_title);
        optionRename = findViewById(R.id.option_rename);
        optionAppSettings = findViewById(R.id.option_app_settings);
        optionRename.setOnClickListener(Haptics.onClick(v -> activateOption(0)));
        optionAppSettings.setOnClickListener(Haptics.onClick(v -> activateOption(1)));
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
        batteryStatusManager = new BatteryStatusManager(this, findViewById(R.id.status_battery));
        clockManager.setWeekdayView(findViewById(R.id.status_day));
        statusIcons = new StatusIcons(this, findViewById(R.id.status_icons));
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
        keyboard = findViewById(R.id.keyboard);
        keyboard.setListener(this);
        // Long press anywhere on the LCD (that is not an app row or a soft key) switches keyboard layout.
        findViewById(R.id.screen).setOnLongClickListener(v -> {
            keyboard.toggleLayout();
            return true;
        });

        showHome();
    }

    @Override
    protected void onResume() {
        super.onResume();
        clockManager.start();
        batteryStatusManager.register();
        statusIcons.register();
        registerProfileReceiver();
        adapter.refresh();
        updateLockButton();
        // Home screen uses the phone (device) theme; Catppuccin is only for settings/about/dialogs.
        DeviceThemeManager.apply(this, findViewById(R.id.root));
        updateOptionsHighlight();
        SystemBars.setHidden(this, PrefsManager.getInstance(this).isSystemBarHidden());
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        // Immersive mode is dropped after dialogs / the transient swipe: put it back.
        if (hasFocus) SystemBars.setHidden(this, PrefsManager.getInstance(this).isSystemBarHidden());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        // Home button / coming back from Settings: start from the home view with a clean query.
        renameTarget = null;
        optionsTarget = null;
        menuStack.clear();
        menuIndexStack.clear();
        dialText.setLength(0);
        adapter.setQuery("");
        showHome();
    }

    @Override
    protected void onPause() {
        super.onPause();
        clockManager.stop();
        batteryStatusManager.unregister();
        statusIcons.unregister();
        unregisterProfileReceiver();
    }

    @Override
    public void onBackPressed() {
        switch (mode) {
            case RENAME:
                closeRename();
                break;
            case OPTIONS:
                closeOptions();
                break;
            case MENU:
                menuBack();
                break;
            case DIAL:
                dialText.setLength(0);
                showHome();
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
        // Arriving from home / dial: start on the first row, highlighted.
        if (mode == Mode.HOME || mode == Mode.DIAL) {
            adapter.clearHighlight();
            appList.setSelection(0);
        }
        mode = Mode.APPS;
        updateViews();
    }

    private void showOptions(AppsProvider.AppEntry app) {
        optionsTarget = app;
        optionsIndex = 0;
        optionsTitle.setText(labels.getDisplayLabel(app));
        mode = Mode.OPTIONS;
        updateViews();
        updateOptionsHighlight();
    }

    private void closeOptions() {
        optionsTarget = null;
        showApps();
    }

    /** Highlighted option is drawn inverted, like the list highlight. */
    private void updateOptionsHighlight() {
        DeviceThemes.Palette p = DeviceThemeManager.current(this);
        TextView[] rows = {optionRename, optionAppSettings};
        for (int i = 0; i < rows.length; i++) {
            boolean on = i == optionsIndex;
            rows[i].setBackgroundColor(on ? p.ink : android.graphics.Color.TRANSPARENT);
            rows[i].setTextColor(on ? p.screen : p.ink);
        }
    }

    private void activateOption(int index) {
        AppsProvider.AppEntry app = optionsTarget;
        if (app == null) return;
        optionsIndex = index;
        updateOptionsHighlight();
        if (index == 0) {
            showRename(app);
        } else {
            closeOptions();
            openAppDetails(app);
        }
    }

    private void openAppDetails(AppsProvider.AppEntry app) {
        if (appsProvider.openAppDetails(app)) return;
        try {
            startActivity(AppSettings.appDetails(app.packageName));
        } catch (Exception e) {
            Toast.makeText(this, R.string.toast_unable_open_settings, Toast.LENGTH_SHORT).show();
        }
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
        optionsView.setVisibility(mode == Mode.OPTIONS ? View.VISIBLE : View.GONE);
        menuView.setVisibility(mode == Mode.MENU ? View.VISIBLE : View.GONE);
        dialView.setVisibility(mode == Mode.DIAL ? View.VISIBLE : View.GONE);
        renameView.setVisibility(mode == Mode.RENAME ? View.VISIBLE : View.GONE);
        softLeft.setText(mode == Mode.HOME ? R.string.softkey_apps : R.string.softkey_back);
        softCenter.setVisibility(mode == Mode.RENAME ? View.VISIBLE : View.INVISIBLE);
        int right = R.string.softkey_settings;
        if (mode == Mode.APPS && adapter.getCount() > 0) right = R.string.softkey_open;
        else if (mode == Mode.RENAME) right = R.string.softkey_save;
        else if (mode == Mode.OPTIONS || mode == Mode.MENU) right = R.string.softkey_select;
        else if (mode == Mode.DIAL) right = R.string.softkey_call;
        softRight.setText(right);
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
        if (mode == Mode.APPS) updateViews();
    }

    private void updateRenameInput() {
        renameInput.setText(renameText.toString() + CURSOR);
    }

    // ---- settings / about menus ----------------------------------------------------------

    private final SettingsMenus.Host menuHost = new SettingsMenus.Host() {
        @Override
        public android.app.Activity activity() {
            return Main.this;
        }

        @Override
        public void push(SettingsMenus.Menu menu) {
            menuIndexStack.push(menuAdapter.getHighlighted());
            menuStack.push(menu);
            renderMenu(0);
        }

        @Override
        public void refresh() {
            renderMenu(menuAdapter.getHighlighted());
        }

        @Override
        public void onDeviceThemeChanged() {
            DeviceThemeManager.apply(Main.this, findViewById(R.id.root));
            updateOptionsHighlight();
            adapter.refresh();
            renderMenu(menuAdapter.getHighlighted());
        }

        @Override
        public void onZoomChanged() {
            ZoomManager.apply(Main.this, findViewById(R.id.root));
            adapter.refresh();
        }

        @Override
        public void onSystemBarChanged() {
            SystemBars.setHidden(Main.this, PrefsManager.getInstance(Main.this).isSystemBarHidden());
        }

        @Override
        public void onRotationChanged() {
            applyRotationLock();
        }

        @Override
        public void restartLauncher() {
            Intent intent = new Intent(Main.this, Main.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
        }
    };

    private void openSettings() {
        menuStack.clear();
        menuIndexStack.clear();
        menuStack.push(SettingsMenus.root(menuHost));
        mode = Mode.MENU;
        updateViews();
        renderMenu(0);
    }

    private void renderMenu(int highlight) {
        SettingsMenus.Menu menu = menuStack.peek();
        if (menu == null) return;
        menuTitle.setText(menu.title);
        menuTitle.setVisibility(menu.showsLogo ? View.GONE : View.VISIBLE);
        findViewById(R.id.menu_logo_holder).setVisibility(menu.showsLogo ? View.VISIBLE : View.GONE);
        if (menu.showsLogo) paintMenuLogo();
        menuAdapter.setItems(menu.items(), highlight);
    }

    /** Pixel circle in ink colour, monochrome app logo in the LCD colour on top. */
    @SuppressWarnings("deprecation")
    private void paintMenuLogo() {
        DeviceThemes.Palette p = DeviceThemeManager.current(this);
        Drawable circle = getResources().getDrawable(R.drawable.px_circle).mutate();
        circle.setColorFilter(p.ink, PorterDuff.Mode.SRC_IN);
        findViewById(R.id.menu_logo_circle).setBackground(circle);
        Drawable icon = getResources().getDrawable(R.drawable.ic_launcher_monochrome).mutate();
        icon.setColorFilter(p.screen, PorterDuff.Mode.SRC_IN);
        ((ImageView) findViewById(R.id.menu_logo)).setImageDrawable(icon);
    }

    private void menuBack() {
        if (menuStack.size() > 1) {
            menuStack.pop();
            int index = menuIndexStack.isEmpty() ? 0 : menuIndexStack.pop();
            renderMenu(index);
        } else {
            menuStack.clear();
            menuIndexStack.clear();
            showHome();
        }
    }

    /** @param stepDirection for STEPPER rows: -1 / +1, or 0 = next value (wraps). Ignored otherwise. */
    private void menuActivate(int stepDirection) {
        SettingsMenus.Item item = menuAdapter.getHighlightedItem();
        if (item == null) return;
        if (item.type == SettingsMenus.Item.Type.STEPPER) {
            item.stepper.step(stepDirection);
        } else if (item.onActivate != null) {
            item.onActivate.run();
            // Rows that change a value re-render themselves via host.refresh(); submenus push.
        }
    }

    private void menuMove(int delta) {
        int before = menuAdapter.getHighlighted();
        int position = menuAdapter.moveHighlight(delta);
        if (position < 0) return;
        // A wrap-around jumps across the whole list: no point animating that.
        if (Math.abs(position - before) > 1) menuList.setSelection(position);
        else menuList.smoothScrollToPosition(position);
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
        showOptions(app);
    }

    // ---- dialing -------------------------------------------------------------------------

    private void updateDialInput() {
        dialInput.setText(dialText.toString() + CURSOR);
    }

    private static boolean isDialChar(char c) {
        return (c >= '0' && c <= '9') || c == '*' || c == '#' || c == '+';
    }

    private void appendDial(char c) {
        dialText.append(c);
        updateDialInput();
        mode = Mode.DIAL;
        updateViews();
    }

    /**
     * Places the call straight away (asks for the phone permissions the first time; if they are
     * refused the system dialer opens with the number filled in instead).
     */
    private void placeCall() {
        if (dialText.length() == 0) return;
        String number = dialText.toString();
        dialText.setLength(0);
        showHome();
        if (!Calls.canCall(this) && Build.VERSION.SDK_INT >= 23) {
            pendingCall = number;
            requestPermissions(Calls.permissions(), Calls.REQUEST_CODE);
            return;
        }
        dial(number);
    }

    private void dial(String number) {
        try {
            Calls.place(this, number);
        } catch (Exception e) {
            Toast.makeText(this, R.string.toast_unable_to_call, Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != Calls.REQUEST_CODE || pendingCall == null) return;
        String number = pendingCall;
        pendingCall = null;
        dial(number); // ACTION_CALL when granted, otherwise the system dialer
        statusIcons.register();
    }

    @Override
    public void onDialKey(char c) {
        switch (mode) {
            case RENAME:
                renameText.append(c);
                updateRenameInput();
                break;
            case HOME:
            case APPS:
            case DIAL:
                appendDial(c);
                break;
            default:
                // Menus and the options screen do not take typing.
        }
    }

    @Override
    public void onCall() {
        if (mode == Mode.DIAL) placeCall();
    }

    /** The red key: drops whatever you are doing and goes back to the home view, like on old phones. */
    @Override
    public void onEndCall() {
        if (Calls.endCall(this)) return; // hung up an ongoing call
        renameTarget = null;
        optionsTarget = null;
        menuStack.clear();
        menuIndexStack.clear();
        dialText.setLength(0);
        adapter.setQuery("");
        showHome();
    }

    // ---- keyboard ------------------------------------------------------------------------

    @Override
    public void onChar(char c) {
        if (mode == Mode.OPTIONS || mode == Mode.MENU) return;
        if (mode == Mode.DIAL) {
            if (isDialChar(c)) appendDial(c);
            return;
        }
        if (mode == Mode.RENAME) {
            renameText.append(c);
            updateRenameInput();
        } else {
            appendToQuery(String.valueOf(c));
        }
    }

    @Override
    public void onSpace() {
        if (mode == Mode.OPTIONS || mode == Mode.MENU || mode == Mode.DIAL) return;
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
        if (mode == Mode.OPTIONS || mode == Mode.MENU) return;
        if (mode == Mode.DIAL) {
            if (dialText.length() > 0) dialText.setLength(dialText.length() - 1);
            if (dialText.length() == 0) showHome();
            else updateDialInput();
            return;
        }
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
        if (mode == Mode.OPTIONS || mode == Mode.MENU) return;
        if (mode == Mode.DIAL) {
            dialText.setLength(0);
            showHome();
            return;
        }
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
            case OPTIONS:
                activateOption(optionsIndex);
                break;
            case MENU:
                menuActivate(0);
                break;
            case DIAL:
                placeCall();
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
        if (mode == Mode.DIAL) {
            if (direction == Keyboard.LEFT) onDelete(); // the left arrow erases while typing
            else if (direction == Keyboard.RIGHT) placeCall();
            return;
        }
        if (mode == Mode.MENU) {
            SettingsMenus.Item item = menuAdapter.getHighlightedItem();
            boolean stepper = item != null && item.type == SettingsMenus.Item.Type.STEPPER;
            switch (direction) {
                case Keyboard.LEFT:
                    if (stepper) menuActivate(-1);
                    else menuBack();
                    break;
                case Keyboard.RIGHT:
                    menuActivate(1);
                    break;
                default:
                    menuMove(direction == Keyboard.UP ? -1 : 1);
            }
            return;
        }
        if (mode == Mode.OPTIONS) {
            switch (direction) {
                case Keyboard.LEFT:
                    closeOptions();
                    break;
                case Keyboard.RIGHT:
                    activateOption(optionsIndex);
                    break;
                default:
                    optionsIndex = (optionsIndex + (direction == Keyboard.UP ? -1 : 1) + 2) % 2; // circular
                    updateOptionsHighlight();
            }
            return;
        }
        if (mode == Mode.RENAME) {
            // up / down = option_c (reset), left = erase, right = save
            switch (direction) {
                case Keyboard.LEFT:
                    onDelete(); // the left arrow erases while typing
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
                // Erase while there is a query to edit, otherwise go back.
                if (mode == Mode.APPS && adapter.hasQuery()) onDelete();
                else onBackPressed();
                return;
            case Keyboard.RIGHT:
                onEnter();
                return;
            default:
                if (mode != Mode.APPS) showApps();
                int before = adapter.getHighlighted();
                int position = adapter.moveHighlight(direction == Keyboard.UP ? -1 : 1);
                if (position == AppListAdapter.NO_HIGHLIGHT) break;
                if (before == AppListAdapter.NO_HIGHLIGHT || Math.abs(position - before) > 1) appList.setSelection(position);
                else appList.smoothScrollToPosition(position);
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
        } else if (mode == Mode.OPTIONS) {
            activateOption(optionsIndex);
        } else if (mode == Mode.MENU) {
            menuActivate(0);
        } else if (mode == Mode.DIAL) {
            placeCall();
        } else if (mode == Mode.APPS && adapter.launchHighlighted()) {
            // opened the highlighted app
        } else {
            openSettings();
        }
    }

    /** Middle soft key (arrow up/down on the pad): "Reset" while renaming. */
    private void onOptionC() {
        if (mode == Mode.RENAME) resetRename();
    }

    // ---- hardware keyboard ---------------------------------------------------------------

    /**
     * A physical keyboard drives the app exactly like the on-screen keypad. Handled here (not in
     * onKeyDown) so the list cannot swallow the arrow keys first. No view takes text focus, so the
     * Android soft keyboard never shows.
     */
    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        int code = event.getKeyCode();
        if (event.isCtrlPressed() || event.isAltPressed() || event.isMetaPressed()) {
            return super.dispatchKeyEvent(event);
        }
        boolean handled;
        switch (code) {
            case KeyEvent.KEYCODE_DEL:
            case KeyEvent.KEYCODE_FORWARD_DEL:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
            case KeyEvent.KEYCODE_SPACE:
            case KeyEvent.KEYCODE_DPAD_UP:
            case KeyEvent.KEYCODE_DPAD_DOWN:
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                handled = true;
                break;
            default:
                handled = typedChar(event) != 0;
        }
        if (!handled) return super.dispatchKeyEvent(event);
        if (event.getAction() != KeyEvent.ACTION_DOWN) return true; // swallow the matching key-up

        switch (code) {
            case KeyEvent.KEYCODE_DEL:
                onDelete();
                break;
            case KeyEvent.KEYCODE_FORWARD_DEL:
                onClear();
                break;
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
                if (event.getRepeatCount() == 0) onEnter();
                break;
            case KeyEvent.KEYCODE_SPACE:
                onSpace();
                break;
            case KeyEvent.KEYCODE_DPAD_UP:
                onArrow(Keyboard.UP);
                break;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                onArrow(Keyboard.DOWN);
                break;
            case KeyEvent.KEYCODE_DPAD_LEFT:
                onArrow(Keyboard.LEFT);
                break;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                onArrow(Keyboard.RIGHT);
                break;
            default:
                onChar(typedChar(event));
        }
        return true;
    }

    /** The printable character for a key event (lowercased), or 0 when it is not one we accept. */
    private static char typedChar(KeyEvent event) {
        int u = event.getUnicodeChar();
        if (u <= 0 || u > 0xFFFF) return 0; // 0 = no char, negative = dead-key accent
        char c = Character.toLowerCase((char) u);
        if (Character.isLetterOrDigit(c) || c == '.' || c == ',' || c == '-' || c == '\'' || c == '*' || c == '#' || c == '+') return c;
        return 0;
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
