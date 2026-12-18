package com.rama.quetzal_zero.helpers;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.widget.Toast;

import com.rama.quetzal_zero.R;
import com.rama.quetzal_zero.managers.PrefsManager;
import com.rama.quetzal_zero.managers.ZoomManager;
import com.rama.quetzal_zero.objects.DeviceThemes;

import java.util.ArrayList;
import java.util.List;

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
            items.add(Item.submenu(a.getString(R.string.header_device_theme), () -> host.push(phoneTheme(host))));
            items.add(Item.submenu(a.getString(R.string.header_applications), () -> host.push(applications(host))));
            items.add(Item.submenu(a.getString(R.string.header_about), () -> host.push(about(host))));
            return items;
        });
    }

    private static Menu system(final Host host) {
        final Activity a = host.activity();
        final PrefsManager prefs = PrefsManager.getInstance(a);
        return new Menu(a.getString(R.string.header_system), () -> {
            List<Item> items = new ArrayList<>();
            items.add(Item.action(a.getString(R.string.item_set_default_launcher), () -> setLauncherAsDefault(a)));
            items.add(Item.action(a.getString(R.string.item_refresh_launcher), host::restartLauncher));
            items.add(Item.action(a.getString(R.string.item_edit_apps), () -> {
                try {
                    a.startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_SETTINGS));
                } catch (Exception e) {
                    Toast.makeText(a, R.string.toast_unable_open_settings, Toast.LENGTH_SHORT).show();
                }
            }));
            items.add(Item.check(a.getString(R.string.label_prevent_screen_rotation),
                    prefs.getBoolean(PrefsManager.PREVENT_ROTATION, false), () -> {
                        prefs.setBoolean(PrefsManager.PREVENT_ROTATION, !prefs.getBoolean(PrefsManager.PREVENT_ROTATION, false));
                        host.onRotationChanged();
                        host.refresh();
                    }));
            items.add(Item.check(a.getString(R.string.label_hide_system_bar), prefs.isSystemBarHidden(), () -> {
                prefs.setSystemBarHidden(!prefs.isSystemBarHidden());
                host.onSystemBarChanged();
                host.refresh();
            }));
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

    private static final int ZOOM_STEP = 10;

    private static Menu phoneTheme(final Host host) {
        final Activity a = host.activity();
        final PrefsManager prefs = PrefsManager.getInstance(a);
        return new Menu(a.getString(R.string.header_device_theme), () -> {
            List<Item> items = new ArrayList<>();
            String current = prefs.getDeviceTheme();
            for (final DeviceThemes.Palette palette : DeviceThemes.all()) {
                items.add(Item.radio(palette.label, palette.id.equals(current), () -> {
                    prefs.setDeviceTheme(palette.id);
                    host.onDeviceThemeChanged(); // the LCD you are looking at changes right away
                }));
            }
            return items;
        });
    }

    private static Menu applications(final Host host) {
        final Activity a = host.activity();
        final PrefsManager prefs = PrefsManager.getInstance(a);
        return new Menu(a.getString(R.string.header_applications), () -> {
            List<Item> items = new ArrayList<>();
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
