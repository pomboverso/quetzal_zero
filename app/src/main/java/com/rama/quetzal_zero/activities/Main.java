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
import com.rama.quetzal_zero.helpers.TxoriController;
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
import com.rama.quetzal_zero.MediaPlaybackService;
import com.rama.quetzal_zero.adapters.TrackListAdapter;
import com.rama.quetzal_zero.helpers.DataTransfer;
import com.rama.quetzal_zero.helpers.MusicPermissions;
import com.rama.quetzal_zero.managers.MusicManager;
import com.rama.quetzal_zero.objects.Track;

import java.util.List;

public class Main extends BaseActivity implements AppListAdapter.Listener, Keyboard.Listener, TrackListAdapter.Listener {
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
    private enum Mode {HOME, APPS, OPTIONS, RENAME, MENU, DIAL, TUI, TXORI}

    private Mode mode = Mode.HOME;
    /** The apps of the home picker, in order. */
    private static final int PICK_MAKO = 0, PICK_TXORI = 1, PICK_TUI = 2, PICK_COUNT = 3;
    private int pickerIndex = PICK_MAKO;
    private View tuiView;
    private View txoriView;
    private TxoriController txori;
    private Mode lastRolledMode;
    private ListView trackList;
    private TrackListAdapter trackAdapter;
    private TextView tuiQuery;
    private TextView tuiEmpty;
    private View appPicker;
    private View playerBar;
    private ImageView playerPlay;
    /** Which app's keyboard is on screen (home / mako / tui / txori); the layout is only re-picked when it changes. */
    private String keyboardContext = "";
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
        rollRandomTheme(); // every fresh start of the launcher gets a new random theme
        applyRotationLock();
        setContentView(R.layout.activity_main);
        SystemBars.applyInsets(findViewById(R.id.root));
        FontManager.apply(findViewById(R.id.root), FontManager.getJersey25(this));
        homeView = findViewById(R.id.home_view);
        appsView = findViewById(R.id.apps_view);
        renameView = findViewById(R.id.rename_view);
        dialView = findViewById(R.id.dial_view);
        tuiView = findViewById(R.id.tui_view);
        txoriView = findViewById(R.id.txori_view);
        tuiQuery = findViewById(R.id.tui_query);
        tuiEmpty = findViewById(R.id.tui_empty);
        trackList = findViewById(R.id.track_list);
        trackAdapter = new TrackListAdapter(this);
        trackAdapter.setListener(this);
        trackAdapter.registerDataSetObserver(new DataSetObserver() {
            @Override
            public void onChanged() {
                updateTuiViews();
            }
        });
        trackList.setAdapter(trackAdapter);
        trackList.setOnItemClickListener((parent, view, position, id) -> onTrackClicked(position));
        appPicker = findViewById(R.id.app_picker);
        findViewById(R.id.picker_mako).setOnClickListener(Haptics.onClick(v -> openPicked(PICK_MAKO)));
        findViewById(R.id.picker_txori).setOnClickListener(Haptics.onClick(v -> openPicked(PICK_TXORI)));
        findViewById(R.id.picker_tui).setOnClickListener(Haptics.onClick(v -> openPicked(PICK_TUI)));
        playerBar = findViewById(R.id.player_bar);
        playerPlay = findViewById(R.id.player_play);
        findViewById(R.id.player_prev).setOnClickListener(Haptics.onClick(v -> MusicManager.prev()));
        findViewById(R.id.player_next).setOnClickListener(Haptics.onClick(v -> MusicManager.next()));
        playerPlay.setOnClickListener(Haptics.onClick(v -> MusicManager.togglePlayPause()));
        MusicManager.init(this);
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
            PrefsManager prefs = PrefsManager.getInstance(this);
            if (prefs.isSameKeyboard()) prefs.setGlobalKeyboard(keyboard.getLayoutIndex()); // it stays in every view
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
        applyKeepAwake();
        paintPicker();
        MusicManager.setOnStateChanged(() -> runOnUiThread(this::onMusicChanged));
        MusicManager.setOnPlaybackError(track -> runOnUiThread(() ->
                Toast.makeText(this, R.string.toast_playback_failed, Toast.LENGTH_SHORT).show()));
        if (MusicManager.hasPermission(this) && MusicManager.getAllTracks().isEmpty()) rescanMusic();
        else trackAdapter.setLibrary(libraryForList());
        onMusicChanged();
        if (mode == Mode.MENU) renderMenu(menuAdapter.getHighlighted()); // permissions may have changed
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        // Immersive mode is dropped after dialogs / the transient swipe: put it back.
        if (hasFocus) SystemBars.setHidden(this, PrefsManager.getInstance(this).isSystemBarHidden());
    }

    /** Picks a new palette when the saved theme is one of the random ones. Returns true if it did. */
    private boolean rollRandomTheme() {
        String theme = PrefsManager.getInstance(this).getDeviceTheme();
        if (!DeviceThemes.isRandom(theme)) return false;
        DeviceThemes.reroll(theme);
        return true;
    }

    @Override
    protected void onRestart() {
        super.onRestart();
        // Coming back to the launcher from another app or from recents is a reload too.
        if (rollRandomTheme()) restyle();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (rollRandomTheme()) restyle(); // coming back home rolls a new random theme
        // Home button / coming back from Settings: start from the home view with a clean query.
        renameTarget = null;
        optionsTarget = null;
        menuStack.clear();
        menuIndexStack.clear();
        dialText.setLength(0);
        adapter.setQuery("");
        adapter.setRenameMode(false);
        trackAdapter.setQuery("");
        showHome();
    }

    @Override
    protected void onDestroy() {
        if (txori != null && isFinishing()) txori.destroy();
        super.onDestroy();
    }

    @Override
    protected void onPause() {
        super.onPause();
        clockManager.stop();
        batteryStatusManager.unregister();
        statusIcons.unregister();
        unregisterProfileReceiver();
        MusicManager.setOnStateChanged(null);
        MusicManager.setOnPlaybackError(null);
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
                adapter.setRenameMode(false);
                showHome();
                break;
            case TUI:
                trackAdapter.setQuery("");
                showHome();
                break;
            case TXORI:
                if (txori == null || !txori.onBack()) showHome();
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

    private void showTui() {
        if (mode != Mode.TUI) {
            trackAdapter.clearHighlight();
            trackList.setSelection(0);
        }
        mode = Mode.TUI;
        updateViews();
        updateTuiViews();
    }

    private void showTxori() {
        mode = Mode.TXORI;
        if (txori == null) {
            txori = new TxoriController(this, () -> {
                if (mode != Mode.TXORI) return;
                softLeft.setText(txori.leftLabel());
                softRight.setText(txori.rightLabel());
            });
        } else {
            txori.onShow();
        }
        updateViews();
    }

    private void openPicked(int index) {
        pickerIndex = index;
        paintPicker();
        switch (index) {
            case PICK_TXORI:
                showTxori();
                break;
            case PICK_TUI:
                showTui();
                break;
            default:
                adapter.setQuery("");
                adapter.setRenameMode(false);
                showApps();
                scrollToStart();
        }
    }

    /** Picked app = pixel circle in ink colour; the others are dimmed. The icon is cut out in the LCD colour. */
    @SuppressWarnings("deprecation")
    private void paintPicker() {
        DeviceThemes.Palette p = DeviceThemeManager.current(this);
        int[] holders = {R.id.picker_mako, R.id.picker_txori, R.id.picker_tui};
        int[] icons = {R.id.picker_mako_icon, R.id.picker_txori_icon, R.id.picker_tui_icon};
        for (int i = 0; i < PICK_COUNT; i++) {
            Drawable circle = getResources().getDrawable(R.drawable.px_circle).mutate();
            circle.setColorFilter(i == pickerIndex ? p.ink : p.dim, PorterDuff.Mode.SRC_IN);
            findViewById(holders[i]).setBackground(circle);
            ImageView icon = findViewById(icons[i]);
            icon.setColorFilter(p.screen, PorterDuff.Mode.SRC_IN);
        }
    }

    // ---- keyboards -----------------------------------------------------------------------

    /** Each app has its own keyboard (Settings > Keyboard); it is picked when you enter the app. */
    private void applyKeyboardForMode() {
        String app;
        switch (mode) {
            case HOME:
                app = PrefsManager.APP_HOME;
                break;
            case APPS:
            case OPTIONS:
            case RENAME:
                app = PrefsManager.APP_MAKO;
                break;
            case TUI:
                app = PrefsManager.APP_TUI;
                break;
            case TXORI:
                app = PrefsManager.APP_TXORI;
                break;
            default:
                return; // menus and the dial screen keep whatever is there
        }
        if (app.equals(keyboardContext)) return;
        keyboardContext = app;
        keyboard.showLayout(PrefsManager.getInstance(this).getKeyboard(app));
    }

    /** Re-applies the device theme to everything on screen. */
    private void restyle() {
        if (txori != null) txori.refreshTheme();
        DeviceThemeManager.apply(this, findViewById(R.id.root));
        updateOptionsHighlight();
        adapter.refresh();
        paintPicker();
        updatePlayerBar();
        trackAdapter.notifyDataSetChanged();
    }

    private void applyKeepAwake() {
        if (PrefsManager.getInstance(this).isKeepScreenAwake()) {
            getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } else {
            getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
    }

    // ---- tui (music) ---------------------------------------------------------------------

    /** Order of the music list after a shuffle; null = the normal sorted library. */
    private List<Track> shuffledOrder;

    private List<Track> libraryForList() {
        return shuffledOrder != null ? shuffledOrder : MusicManager.getAllTracks();
    }

    /** Shuffles the list; the song that is playing (if any) goes to the top, like the original tui. */
    private void shuffleTracks() {
        List<Track> all = MusicManager.getAllTracks();
        if (all.isEmpty()) return;
        MusicManager.restoreTracks(new java.util.ArrayList<>(all));
        MusicManager.shuffleTracks(PrefsManager.getInstance(this).isKeepTogether());
        shuffledOrder = new java.util.ArrayList<>(MusicManager.getTracks());
        trackAdapter.setLibrary(shuffledOrder);
        trackAdapter.clearHighlight();
        trackList.setSelection(0);
    }

    /** Empty / query labels of the music list. */
    private void updateTuiViews() {
        boolean hasQuery = trackAdapter.hasQuery();
        tuiQuery.setVisibility(hasQuery ? View.VISIBLE : View.GONE);
        tuiQuery.setText(trackAdapter.getQuery() + CURSOR);
        if (trackAdapter.getCount() > 0) {
            tuiEmpty.setVisibility(View.GONE);
        } else {
            tuiEmpty.setVisibility(View.VISIBLE);
            tuiEmpty.setText(hasQuery ? R.string.label_no_matches
                    : MusicManager.hasPermission(this) ? R.string.tui_empty : R.string.tui_no_access);
        }
        if (mode == Mode.TUI) updateViews();
    }

    private void onMusicChanged() {
        trackAdapter.notifyDataSetChanged();
        updatePlayerBar();
        if (mode == Mode.TUI) updateViews();
    }

    private void updatePlayerBar() {
        boolean active = MusicManager.isActive();
        playerBar.setVisibility(active ? View.VISIBLE : View.GONE);
        if (!active) return;
        playerPlay.setImageResource(MusicManager.isPlaying() ? R.drawable.px_pause : R.drawable.px_play);
        DeviceThemes.Palette p = DeviceThemeManager.current(this);
        playerPlay.setColorFilter(p.ink, PorterDuff.Mode.SRC_IN);
        ((ImageView) findViewById(R.id.player_prev)).setColorFilter(p.ink, PorterDuff.Mode.SRC_IN);
        ((ImageView) findViewById(R.id.player_next)).setColorFilter(p.ink, PorterDuff.Mode.SRC_IN);
    }

    private void rescanMusic() {
        MusicManager.loadTracks(this, success -> runOnUiThread(() -> {
            shuffledOrder = null; // a fresh scan is sorted again
            trackAdapter.setLibrary(MusicManager.getAllTracks());
            if (mode == Mode.MENU) renderMenu(menuAdapter.getHighlighted());
        }));
    }

    /** Plays the track at {@code position} of the (filtered) list. */
    private void playTrack(int position) {
        List<Track> shown = trackAdapter.getDisplayed();
        if (position < 0 || position >= shown.size()) return;
        Track current = MusicManager.getCurrentTrack();
        if (MusicManager.isActive() && shown.get(position).equals(current)) {
            MusicManager.togglePlayPause();
            return;
        }
        MusicManager.setTracks(new java.util.ArrayList<>(shown), position);
        MediaPlaybackService.start(this);
    }

    @Override
    public void onTrackClicked(int position) {
        trackAdapter.moveHighlight(position - trackAdapter.getHighlighted());
        playTrack(position);
    }

    @Override
    public void onPlayPause() {
        if (MusicManager.isActive()) MusicManager.togglePlayPause();
        else if (mode == Mode.TUI) playTrack(Math.max(0, trackAdapter.getHighlighted()));
    }

    private void moveTrackHighlight(int direction) {
        int before = trackAdapter.getHighlighted();
        int position = trackAdapter.moveHighlight(direction);
        if (position == TrackListAdapter.NO_HIGHLIGHT) return;
        if (before == TrackListAdapter.NO_HIGHLIGHT || Math.abs(position - before) > 1) trackList.setSelection(position);
        else trackList.smoothScrollToPosition(position);
        updateViews();
    }

    @Override
    public void onAppRenameRequested(AppsProvider.AppEntry app) {
        adapter.setRenameMode(false);
        showRename(app);
    }

    private void startRenameApps() {
        menuStack.clear();
        menuIndexStack.clear();
        adapter.setQuery("");
        adapter.setRenameMode(true);
        showApps();
        scrollToStart();
    }

    private void onKeepAwakeChanged() {
        applyKeepAwake();
    }

    private void onKeyboardChanged() {
        keyboardContext = ""; // re-pick on the next home / app view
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
        if (mode != lastRolledMode) { // switching views also rolls a new random theme
            lastRolledMode = mode;
            if (rollRandomTheme()) restyle();
        }
        homeView.setVisibility(mode == Mode.HOME ? View.VISIBLE : View.GONE);
        appsView.setVisibility(mode == Mode.APPS ? View.VISIBLE : View.GONE);
        optionsView.setVisibility(mode == Mode.OPTIONS ? View.VISIBLE : View.GONE);
        menuView.setVisibility(mode == Mode.MENU ? View.VISIBLE : View.GONE);
        dialView.setVisibility(mode == Mode.DIAL ? View.VISIBLE : View.GONE);
        renameView.setVisibility(mode == Mode.RENAME ? View.VISIBLE : View.GONE);
        tuiView.setVisibility(mode == Mode.TUI ? View.VISIBLE : View.GONE);
        txoriView.setVisibility(mode == Mode.TXORI ? View.VISIBLE : View.GONE);
        appPicker.setVisibility(mode == Mode.HOME ? View.VISIBLE : View.GONE);
        softLeft.setText(mode == Mode.HOME ? R.string.softkey_settings : mode == Mode.TXORI && txori != null ? txori.leftLabel() : R.string.softkey_back);
        softCenter.setVisibility(mode == Mode.HOME ? View.GONE : mode == Mode.RENAME ? View.VISIBLE : View.INVISIBLE);
        int right = mode == Mode.HOME ? R.string.softkey_open_app : R.string.softkey_settings;
        if (mode == Mode.APPS && adapter.getCount() > 0) right = adapter.isRenameMode() ? R.string.softkey_rename : R.string.softkey_open;
        else if (mode == Mode.TUI && trackAdapter.getCount() > 0) right = R.string.softkey_shuffle;
        else if (mode == Mode.RENAME) right = R.string.softkey_save;
        else if (mode == Mode.OPTIONS || mode == Mode.MENU) right = R.string.softkey_select;
        else if (mode == Mode.DIAL) right = R.string.softkey_call;
        else if (mode == Mode.TXORI && txori != null) right = txori.rightLabel();
        softRight.setText(right);
        applyKeyboardForMode();
        updatePlayerBar();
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
            restyle();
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
        public void onKeepAwakeChanged() {
            Main.this.onKeepAwakeChanged();
        }

        @Override
        public void onKeyboardChanged() {
            Main.this.onKeyboardChanged();
        }

        @Override
        public int currentKeyboard() {
            return keyboard.getLayoutIndex();
        }

        @Override
        public void startRenameApps() {
            Main.this.startRenameApps();
        }

        @Override
        public void rescanMusic() {
            Main.this.rescanMusic();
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
        if (requestCode == MusicPermissions.REQUEST_MEDIA) {
            rescanMusic();
            if (mode == Mode.MENU) renderMenu(menuAdapter.getHighlighted());
            return;
        }
        if (requestCode != Calls.REQUEST_CODE || pendingCall == null) return;
        String number = pendingCall;
        pendingCall = null;
        dial(number); // ACTION_CALL when granted, otherwise the system dialer
        statusIcons.register();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == MusicPermissions.REQUEST_ALL_FILES) rescanMusic();
        if (DataTransfer.onActivityResult(this, requestCode, resultCode, data)) menuHost.restartLauncher();
    }

    /**
     * Numpad digits dial only from the home view (and while dialing); everywhere else the numpad is
     * just another keyboard and types the number into whatever is open.
     */
    @Override
    public void onDialKey(char c) {
        switch (mode) {
            case RENAME:
                renameText.append(c);
                updateRenameInput();
                break;
            case HOME:
            case DIAL:
                appendDial(c);
                break;
            default:
                onChar(c);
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
        if (mode == Mode.TXORI) {
            if (txori != null) txori.onChar(c);
            return;
        }
        if (mode == Mode.OPTIONS || mode == Mode.MENU) return;
        if (mode == Mode.DIAL) {
            if (isDialChar(c)) appendDial(c);
            return;
        }
        if (mode == Mode.TUI) {
            trackAdapter.setQuery(trackAdapter.getQuery() + c);
            trackList.setSelection(0);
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
        if (mode == Mode.TXORI) {
            if (txori != null) txori.onSpace();
            return;
        }
        if (mode == Mode.OPTIONS || mode == Mode.MENU || mode == Mode.DIAL) return;
        if (mode == Mode.TUI) {
            String q = trackAdapter.getQuery();
            if (!q.isEmpty() && !q.endsWith(" ")) trackAdapter.setQuery(q + " ");
            return;
        }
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
        if (mode == Mode.TXORI) {
            if (txori != null) txori.onDelete();
            return;
        }
        if (mode == Mode.OPTIONS || mode == Mode.MENU) return;
        if (mode == Mode.TUI) {
            String q = trackAdapter.getQuery();
            if (!q.isEmpty()) trackAdapter.setQuery(q.substring(0, q.length() - 1));
            return;
        }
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
        if (mode == Mode.TXORI) {
            if (txori != null) txori.onClear();
            return;
        }
        if (mode == Mode.OPTIONS || mode == Mode.MENU) return;
        if (mode == Mode.TUI) {
            trackAdapter.setQuery("");
            return;
        }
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
            case TUI:
                playTrack(trackAdapter.getHighlighted());
                break;
            case TXORI:
                if (txori != null) txori.onEnter();
                break;
            default:
                openPicked(pickerIndex);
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
        if (mode == Mode.HOME) {
            // The home view is the app picker: left / right choose, up / down / enter open.
            if (direction == Keyboard.LEFT || direction == Keyboard.RIGHT) {
                pickerIndex = (pickerIndex + (direction == Keyboard.LEFT ? -1 : 1) + PICK_COUNT) % PICK_COUNT;
                paintPicker();
            } else {
                openPicked(pickerIndex);
            }
            return;
        }
        if (mode == Mode.TXORI) {
            if (txori != null) txori.onArrow(direction);
            return;
        }
        if (mode == Mode.TUI) {
            switch (direction) {
                case Keyboard.LEFT:
                    if (trackAdapter.hasQuery()) onDelete(); // erase while typing, otherwise previous track
                    else if (MusicManager.isActive()) MusicManager.prev();
                    break;
                case Keyboard.RIGHT:
                    if (MusicManager.isActive()) MusicManager.next();
                    break;
                default:
                    moveTrackHighlight(direction == Keyboard.UP ? -1 : 1);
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
                openSettings();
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
        } else if (mode == Mode.TXORI && txori != null) {
            txori.onOptionB();
        } else if (mode == Mode.TUI && trackAdapter.getCount() > 0) {
            shuffleTracks();
        } else if (mode == Mode.HOME) {
            openPicked(pickerIndex);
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
        if (profileReceiverRegistered || Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            return;
        }

        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_PROFILE_AVAILABLE);
        filter.addAction(Intent.ACTION_PROFILE_UNAVAILABLE);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(
                    profileStateReceiver,
                    filter,
                    Context.RECEIVER_EXPORTED
            );
        } else {
            registerReceiver(profileStateReceiver, filter);
        }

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
