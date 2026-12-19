package com.rama.quetzal_zero.helpers;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.widget.Toast;

import com.rama.quetzal_zero.R;
import com.rama.quetzal_zero.managers.PrefsManager;
import com.rama.quetzal_zero.managers.ZoomManager;
import com.rama.quetzal_zero.objects.DeviceThemes;
import com.rama.quetzal_zero.widgets.Keyboard;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Settings and About, as menus drawn inside the LCD (no separate activities, no dialogs).
 * Main owns the navigation stack and rendering; this class only describes what is in each menu.
 */
public final class SettingsMenus {
    private SettingsMenus() {
    }

    /** What menus need from the screen they live in. */
    public interface Host {
        Activity activity();

        void push(Menu menu);

        /** Re-render the current menu (a value changed). */
        void refresh();

        void onDeviceThemeChanged();

        void onZoomChanged();

        void onSystemBarChanged();

        void onRotationChanged();

        void restartLauncher();

        void onKeepAwakeChanged();

        /** A keyboard assignment changed: apply it if it is the one in use. */
        void onKeyboardChanged();

        /** The layout on screen right now (Keyboard.LAYOUT_*). */
        int currentKeyboard();

        /** Closes settings and shows the app list in "pick an app to rename" mode. */
        void startRenameApps();

        void rescanMusic();
    }

    public interface Builder {
        List<Item> build();
    }

    public interface Stepper {
        /** @param direction -1 / +1, or 0 = next value, wrapping around at the end. */
        void step(int direction);
    }

    public static final class Menu {
        public final String title;
        /** Shows the fixed app logo instead of the title (About). */
        public final boolean showsLogo;
        private final Builder builder;

        Menu(String title, Builder builder) {
            this(title, builder, false);
        }

        Menu(String title, Builder builder, boolean showsLogo) {
            this.title = title;
            this.builder = builder;
            this.showsLogo = showsLogo;
        }

        public List<Item> items() {
            return builder.build();
        }
    }

    public static final class Item {
        public enum Type {SUBMENU, ACTION, CHECK, RADIO, STEPPER, TEXT}

        public final Type type;
        public final String label;
        public final boolean checked;
        public final String value;
        public final Runnable onActivate;
        public final Stepper stepper;

        private Item(Type type, String label, boolean checked, String value, Runnable onActivate, Stepper stepper) {
            this.type = type;
            this.label = label;
            this.checked = checked;
            this.value = value;
            this.onActivate = onActivate;
            this.stepper = stepper;
        }

        static Item submenu(String label, Runnable open) {
            return new Item(Type.SUBMENU, label, false, null, open, null);
        }

        static Item action(String label, Runnable run) {
            return new Item(Type.ACTION, label, false, null, run, null);
        }

        static Item check(String label, boolean checked, Runnable toggle) {
            return new Item(Type.CHECK, label, checked, null, toggle, null);
        }

        static Item radio(String label, boolean checked, Runnable select) {
            return new Item(Type.RADIO, label, checked, null, select, null);
        }

        static Item stepper(String label, String value, Stepper stepper) {
            return new Item(Type.STEPPER, label, false, value, null, stepper);
        }

        static Item text(String label) {
            return new Item(Type.TEXT, label, false, null, null, null);
        }
    }

    // ---- menus ---------------------------------------------------------------------------

    public static Menu root(final Host host) {
        final Activity a = host.activity();
        return new Menu(a.getString(R.string.header_settings), () -> {
            List<Item> items = new ArrayList<>();
            items.add(Item.submenu(a.getString(R.string.header_system), () -> host.push(system(host))));
            items.add(Item.submenu(a.getString(R.string.header_keyboard), () -> host.push(keyboards(host))));
            items.add(Item.submenu(a.getString(R.string.header_theme), () -> host.push(theme(host))));
            items.add(Item.submenu(a.getString(R.string.header_mako), () -> host.push(mako(host))));
            items.add(Item.submenu(a.getString(R.string.header_txori), () -> host.push(txori(host))));
            items.add(Item.submenu(a.getString(R.string.header_tui), () -> host.push(tui(host))));
            items.add(Item.submenu(a.getString(R.string.header_data), () -> host.push(data(host))));
            items.add(Item.submenu(a.getString(R.string.header_about), () -> host.push(about(host))));
            return items;
        });
    }

    private static Menu system(final Host host) {
        final Activity a = host.activity();
        final PrefsManager prefs = PrefsManager.getInstance(a);
        return new Menu(a.getString(R.string.header_system), () -> {
            List<Item> items = new ArrayList<>();
            items.add(Item.check(a.getString(R.string.item_set_default_launcher), isDefaultLauncher(a), () -> {
                if (!isDefaultLauncher(a)) setLauncherAsDefault(a);
            }));
            items.add(Item.check(a.getString(R.string.label_perm_music), MusicPermissions.mediaGranted(a), () -> {
                if (!MusicPermissions.mediaGranted(a)) MusicPermissions.requestMedia(a);
            }));
            if (Build.VERSION.SDK_INT >= 30) {
                items.add(Item.check(a.getString(R.string.label_perm_all_files), MusicPermissions.allFilesGranted(), () -> {
                    if (!MusicPermissions.allFilesGranted()) MusicPermissions.requestAllFiles(a);
                }));
            }
            items.add(Item.check(a.getString(R.string.label_perm_notifications), MusicPermissions.notificationsGranted(a), () -> {
                if (!MusicPermissions.notificationsGranted(a)) MusicPermissions.requestNotifications(a);
            }));
            items.add(Item.check(a.getString(R.string.label_perm_background), MusicPermissions.backgroundAllowed(a), () -> {
                if (!MusicPermissions.backgroundAllowed(a)) MusicPermissions.requestBackground(a);
            }));
            items.add(Item.check(a.getString(R.string.label_show_system_bar), !prefs.isSystemBarHidden(), () -> {
                prefs.setSystemBarHidden(!prefs.isSystemBarHidden());
                host.onSystemBarChanged();
                host.refresh();
            }));
            items.add(Item.check(a.getString(R.string.label_keep_screen_awake), prefs.isKeepScreenAwake(), () -> {
                prefs.setKeepScreenAwake(!prefs.isKeepScreenAwake());
                host.onKeepAwakeChanged();
                host.refresh();
            }));
            items.add(Item.check(a.getString(R.string.label_prevent_screen_rotation),
                    prefs.getBoolean(PrefsManager.PREVENT_ROTATION, false), () -> {
                        prefs.setBoolean(PrefsManager.PREVENT_ROTATION, !prefs.getBoolean(PrefsManager.PREVENT_ROTATION, false));
                        host.onRotationChanged();
                        host.refresh();
                    }));
            items.add(Item.action(a.getString(R.string.item_refresh_launcher), host::restartLauncher));
            items.add(Item.action(a.getString(R.string.item_rescan), host::rescanMusic));
            items.add(Item.stepper(a.getString(R.string.label_app_zoom), ZoomManager.getPercent(a) + "%", direction -> {
                int percent = ZoomManager.getPercent(a);
                if (direction == 0) {
                    percent = percent >= ZoomManager.MAX_PERCENT ? ZoomManager.MIN_PERCENT : percent + ZOOM_STEP;
                } else {
                    percent += direction * ZOOM_STEP;
                }
                prefs.setZoomPercent(ZoomManager.clamp(percent));
                host.onZoomChanged();
                host.refresh();
            }));
            return items;
        });
    }

    /** True when this launcher is the one the home button opens. */
    private static boolean isDefaultLauncher(Activity a) {
        Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        android.content.pm.ResolveInfo info = a.getPackageManager().resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY);
        return info != null && info.activityInfo != null && a.getPackageName().equals(info.activityInfo.packageName);
    }

    private static final int ZOOM_STEP = 10;

    // ---- keyboard ------------------------------------------------------------------------

    private static final String[] KEYBOARD_APPS = {
            PrefsManager.APP_HOME, PrefsManager.APP_MAKO, PrefsManager.APP_TUI, PrefsManager.APP_TXORI};
    private static final String[] KEYBOARD_APP_LABELS = {"Home", "Mako", "Tui", "Txori"};

    private static String keyboardName(Activity a, int layout) {
        switch (layout) {
            case Keyboard.LAYOUT_NUMPAD:
                return a.getString(R.string.keyboard_numpad);
            case Keyboard.LAYOUT_ROLLER:
                return a.getString(R.string.keyboard_roller);
            default:
                return a.getString(R.string.keyboard_qwerty);
        }
    }

    private static Menu keyboards(final Host host) {
        final Activity a = host.activity();
        final PrefsManager prefs = PrefsManager.getInstance(a);
        return new Menu(a.getString(R.string.header_keyboard), () -> {
            List<Item> items = new ArrayList<>();
            items.add(Item.check(a.getString(R.string.label_same_input), prefs.isSameKeyboard(), () -> {
                boolean on = !prefs.isSameKeyboard();
                if (on) prefs.setGlobalKeyboard(host.currentKeyboard()); // keep what is on screen
                prefs.setSameKeyboard(on);
                host.onKeyboardChanged();
                host.refresh();
            }));
            if (prefs.isSameKeyboard()) {
                items.add(Item.submenu(a.getString(R.string.header_input) + ": " + keyboardName(a, prefs.getGlobalKeyboard()),
                        () -> host.push(keyboardChoice(host, PrefsManager.APP_HOME, a.getString(R.string.header_input)))));
                return items;
            }
            for (int i = 0; i < KEYBOARD_APPS.length; i++) {
                final String app = KEYBOARD_APPS[i];
                final String name = KEYBOARD_APP_LABELS[i];
                items.add(Item.submenu(name + ": " + keyboardName(a, prefs.getKeyboard(app)),
                        () -> host.push(keyboardChoice(host, app, name))));
            }
            return items;
        });
    }

    /** The four keyboards, for one app. */
    private static Menu keyboardChoice(final Host host, final String app, String title) {
        final Activity a = host.activity();
        final PrefsManager prefs = PrefsManager.getInstance(a);
        return new Menu(title, () -> {
            List<Item> items = new ArrayList<>();
            int current = prefs.getKeyboard(app);
            for (int layout = 0; layout < Keyboard.LAYOUT_COUNT; layout++) {
                final int value = layout;
                items.add(Item.radio(keyboardName(a, layout), layout == current, () -> {
                    prefs.setKeyboard(app, value);
                    host.onKeyboardChanged();
                    host.refresh();
                }));
            }
            return items;
        });
    }

    // ---- theme ---------------------------------------------------------------------------

    private static Menu theme(final Host host) {
        final Activity a = host.activity();
        final PrefsManager prefs = PrefsManager.getInstance(a);
        return new Menu(a.getString(R.string.header_theme), () -> {
            List<Item> items = new ArrayList<>();
            String current = prefs.getDeviceTheme();
            // Random: picks a new light / dark theme every time it is chosen and whenever you come back home.
            items.add(Item.radio(a.getString(R.string.item_random_light), DeviceThemes.RANDOM_LIGHT.equals(current), () -> {
                DeviceThemes.reroll(DeviceThemes.RANDOM_LIGHT);
                prefs.setDeviceTheme(DeviceThemes.RANDOM_LIGHT);
                host.onDeviceThemeChanged();
            }));
            items.add(Item.radio(a.getString(R.string.item_random_dark), DeviceThemes.RANDOM_DARK.equals(current), () -> {
                DeviceThemes.reroll(DeviceThemes.RANDOM_DARK);
                prefs.setDeviceTheme(DeviceThemes.RANDOM_DARK);
                host.onDeviceThemeChanged();
            }));
            for (final DeviceThemes.Palette palette : DeviceThemes.all()) {
                items.add(Item.radio(palette.label, palette.id.equals(current), () -> {
                    prefs.setDeviceTheme(palette.id);
                    host.onDeviceThemeChanged(); // the LCD you are looking at changes right away
                }));
            }
            return items;
        });
    }

    // ---- mako ----------------------------------------------------------------------------

    private static Menu mako(final Host host) {
        final Activity a = host.activity();
        final PrefsManager prefs = PrefsManager.getInstance(a);
        return new Menu(a.getString(R.string.header_mako), () -> {
            List<Item> items = new ArrayList<>();
            items.add(Item.action(a.getString(R.string.item_rename_apps), host::startRenameApps));
            items.add(Item.action(a.getString(R.string.item_edit_apps), () -> {
                try {
                    a.startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_SETTINGS));
                } catch (Exception e) {
                    Toast.makeText(a, R.string.toast_unable_open_settings, Toast.LENGTH_SHORT).show();
                }
            }));
            items.add(Item.check(a.getString(R.string.label_show_api_levels), prefs.hasApiIndicatorsVisible(), () -> {
                prefs.setApiIndicatorsVisible(!prefs.hasApiIndicatorsVisible());
                host.refresh();
            }));
            items.add(Item.check(a.getString(R.string.label_show_apps_size), prefs.hasAppSizeVisible(), () -> {
                prefs.setAppSizeVisible(!prefs.hasAppSizeVisible());
                host.refresh();
            }));
            items.add(Item.check(a.getString(R.string.label_show_profile), prefs.hasProfileIndicator(), () -> {
                prefs.setProfileIndicator(!prefs.hasProfileIndicator());
                host.refresh();
            }));
            return items;
        });
    }

    // ---- txori --------------------------------------------------------------------------------------------------------------------------

    private static Menu txori(final Host host) {
        final Activity a = host.activity();
        return new Menu(a.getString(R.string.header_txori), () -> {
            List<Item> items = new ArrayList<>();
            items.add(Item.submenu(a.getString(R.string.header_notifications), () -> host.push(txoriNotifications(host))));
            return items;
        });
    }

    private static Menu txoriNotifications(final Host host) {
        final Activity a = host.activity();
        return new Menu(a.getString(R.string.header_notifications), () -> {
            List<Item> items = new ArrayList<>();
            final PrefsManager prefs = PrefsManager.getInstance(a);
            items.add(flagItem(host, prefs, R.string.item_notifications_sounds, PrefsManager.NOTIFY_SOUNDS));
            items.add(flagItem(host, prefs, R.string.item_notifications_vibrate, PrefsManager.NOTIFY_VIBRATE));
            items.add(flagItem(host, prefs, R.string.item_notifications_flash, PrefsManager.NOTIFY_FLASH));
            if (android.os.Build.VERSION.SDK_INT >= 23) {
                items.add(flagItem(host, prefs, R.string.item_notifications_camera, PrefsManager.NOTIFY_CAMERA));
            }
            return items;
        });
    }

    private static Item flagItem(final Host host, final PrefsManager prefs, int label, final String key) {
        return Item.check(host.activity().getString(label), prefs.getFlag(key), () -> {
            prefs.setBoolean(key, !prefs.getFlag(key));
            host.refresh();
        });
    }

    // ---- tui -----------------------------------------------------------------------------

    private static Menu tui(final Host host) {
        final Activity a = host.activity();
        return new Menu(a.getString(R.string.header_tui), () -> {
            List<Item> items = new ArrayList<>();
            items.add(Item.submenu(a.getString(R.string.header_folders), () -> host.push(tuiFolders(host))));
            items.add(Item.submenu(a.getString(R.string.header_list), () -> host.push(tuiList(host))));
            return items;
        });
    }

    private static String shortFolder(String path) {
        String p = path;
        String[] prefixes = {"/storage/emulated/0/", "/sdcard/"};
        for (String prefix : prefixes) {
            if (p.startsWith(prefix)) return p.substring(prefix.length());
        }
        return p;
    }

    private static Menu tuiFolders(final Host host) {
        final Activity a = host.activity();
        final PrefsManager prefs = PrefsManager.getInstance(a);
        return new Menu(a.getString(R.string.header_folders), () -> {
            List<Item> items = new ArrayList<>();
            List<String> folders = new ArrayList<>(prefs.getAllFolders());
            if (folders.isEmpty()) items.add(Item.text(a.getString(R.string.label_no_folders)));
            final Set<String> disabled = new HashSet<>(prefs.getDisabledFolders());
            for (final String folder : folders) {
                items.add(Item.check(shortFolder(folder), !disabled.contains(folder), () -> {
                    Set<String> now = new HashSet<>(prefs.getDisabledFolders());
                    if (!now.remove(folder)) now.add(folder);
                    prefs.setDisabledFolders(now);
                    host.rescanMusic();
                    host.refresh();
                }));
            }
            return items;
        });
    }

    private static Menu tuiList(final Host host) {
        final Activity a = host.activity();
        final PrefsManager prefs = PrefsManager.getInstance(a);
        return new Menu(a.getString(R.string.header_list), () -> {
            List<Item> items = new ArrayList<>();
            boolean az = !PrefsManager.SORT_ZA.equals(prefs.getSortStyle());
            items.add(Item.radio(a.getString(R.string.label_sort_az), az, () -> {
                prefs.setSortStyle(PrefsManager.SORT_AZ);
                host.rescanMusic();
                host.refresh();
            }));
            items.add(Item.radio(a.getString(R.string.label_sort_za), !az, () -> {
                prefs.setSortStyle(PrefsManager.SORT_ZA);
                host.rescanMusic();
                host.refresh();
            }));
            items.add(Item.check(a.getString(R.string.label_keep_folder_together), prefs.isKeepTogether(), () -> {
                prefs.setKeepTogether(!prefs.isKeepTogether());
                host.rescanMusic();
                host.refresh();
            }));
            items.add(Item.check(a.getString(R.string.label_respect_nomedia), prefs.isRespectNomedia(), () -> {
                prefs.setRespectNomedia(!prefs.isRespectNomedia());
                host.rescanMusic();
                host.refresh();
            }));
            items.add(Item.submenu(a.getString(R.string.header_audio_formats), () -> host.push(tuiFormats(host))));
            return items;
        });
    }

    private static Menu tuiFormats(final Host host) {
        final Activity a = host.activity();
        final PrefsManager prefs = PrefsManager.getInstance(a);
        return new Menu(a.getString(R.string.header_audio_formats), () -> {
            List<Item> items = new ArrayList<>();
            for (final String format : prefs.allSupportedAudioFormats()) {
                items.add(Item.check(format.toUpperCase(Locale.ROOT), prefs.isAudioFormatEnabled(format), () -> {
                    prefs.setAudioFormatEnabled(format, !prefs.isAudioFormatEnabled(format));
                    host.rescanMusic();
                    host.refresh();
                }));
            }
            return items;
        });
    }

    // ---- data (import / export) ----------------------------------------------------------

    private static Menu data(final Host host) {
        final Activity a = host.activity();
        return new Menu(a.getString(R.string.header_data), () -> {
            List<Item> items = new ArrayList<>();
            items.add(Item.action(a.getString(R.string.item_export_data), () -> DataTransfer.startExport(a)));
            items.add(Item.action(a.getString(R.string.item_import_data), () -> DataTransfer.startImport(a)));
            return items;
        });
    }

    private static Menu about(final Host host) {
        final Activity a = host.activity();
        return new Menu(a.getString(R.string.header_about), () -> {
            List<Item> items = new ArrayList<>();
            String name = a.getString(R.string.app_name);
            try {
                PackageInfo info = a.getPackageManager().getPackageInfo(a.getPackageName(), 0);
                name = a.getString(R.string.app_version, name, info.versionCode);
            } catch (PackageManager.NameNotFoundException ignored) {
            }
            items.add(Item.text(name));
            items.add(Item.text(a.getString(R.string.app_desc)));
            items.add(Item.text(a.getString(R.string.app_claims_min_api)));
            items.add(Item.text(a.getString(R.string.app_claims_ads_desc)));
            items.add(Item.text(a.getString(R.string.app_claims_trackers_desc)));
            items.add(Item.text(a.getString(R.string.app_claims_offline_desc)));
            items.add(Item.text(a.getString(R.string.license_gpl3)));
            return items;
        }, true);
    }

    private static void setLauncherAsDefault(Activity a) {
        try {
            a.startActivity(new Intent(android.provider.Settings.ACTION_HOME_SETTINGS));
            return;
        } catch (Exception ignored) {
        }
        try {
            a.getPackageManager().clearPackagePreferredActivities(a.getPackageName());
            Intent intent = new Intent(Intent.ACTION_MAIN);
            intent.addCategory(Intent.CATEGORY_HOME);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            a.startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(a, R.string.toast_unable_open_settings, Toast.LENGTH_SHORT).show();
        }
    }
}
