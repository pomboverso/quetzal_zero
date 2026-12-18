package com.rama.quetzal_zero.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import com.rama.quetzal_zero.R;
import com.rama.quetzal_zero.helpers.SystemBars;
import com.rama.quetzal_zero.managers.FontManager;
import com.rama.quetzal_zero.managers.PrefsManager;
import com.rama.quetzal_zero.managers.ThemeManager;
import com.rama.quetzal_zero.managers.ZoomManager;
import com.rama.quetzal_zero.objects.DeviceThemes;
import com.rama.quetzal_zero.objects.PrefTheme;
import com.rama.quetzal_zero.objects.Themes;
import com.rama.quetzal_zero.widgets.WdCheckbox;
import com.rama.quetzal_zero.widgets.WdCompound;
import com.rama.quetzal_zero.widgets.WdRadio;
import com.rama.quetzal_zero.widgets.WdRadioGroup;
import com.rama.quetzal_zero.widgets.WdTextbox;


public class Settings extends BaseActivity {
    private PrefsManager prefs;
    private WdTextbox zoom;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);
        View root = findViewById(R.id.root);
        SystemBars.applyInsets(root);
        FontManager.apply(root, FontManager.getJersey25(this));

        this.zoom = findViewById(R.id.zoom);
        this.prefs = PrefsManager.getInstance(this);
        setupSystemSection();
        setupZoomSection();
        setupDeviceThemeSection();
        setupAppearanceSection();
        ThemeManager.applyTheme(this, root);
        findViewById(R.id.go_about).setOnClickListener(v -> startActivity(new Intent(Settings.this, About.class)));
        findViewById(R.id.go_back).setOnClickListener(v -> startActivity(new Intent(Settings.this, Main.class)));
    }

    private void setupSystemSection() {
        findViewById(R.id.activate_button).setOnClickListener(v -> setLauncherAsDefault());
        findViewById(R.id.reset_button).setOnClickListener(v -> {
            Intent intent = new Intent(Settings.this, Main.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
        });
        findViewById(R.id.change_apps_button).setOnClickListener(v -> {
            try {
                startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_SETTINGS));
            } catch (Exception e) {
                Toast.makeText(Settings.this, R.string.toast_unable_open_settings, Toast.LENGTH_SHORT).show();
            }
        });
        bindCheck(R.id.prevent_home_screen_rotation, prefs.getBoolean(PrefsManager.PREVENT_ROTATION, false),
                isChecked -> prefs.setBoolean(PrefsManager.PREVENT_ROTATION, isChecked));
        bindCheck(R.id.show_api_indicators, prefs.hasApiIndicatorsVisible(), prefs::setApiIndicatorsVisible);
        bindCheck(R.id.show_app_size, prefs.hasAppSizeVisible(), prefs::setAppSizeVisible);
        bindCheck(R.id.show_profile_indicator, prefs.hasProfileIndicator(), prefs::setProfileIndicator);
    }

    private void bindCheck(int id, boolean checked, WdCompound.OnCheckedChangeListener listener) {
        WdCheckbox box = findViewById(id);
        box.setChecked(checked);
        box.setOnCheckedChangeListener(listener);
    }

    private void setupZoomSection() {
        zoom.setText(String.valueOf(ZoomManager.getPercent(this)));
        zoom.setOnSaveListener(value -> {
            int percent;
            try {
                percent = ZoomManager.clamp(Integer.parseInt(value.trim()));
            } catch (NumberFormatException e) {
                percent = ZoomManager.getPercent(this);
            }
            prefs.setZoomPercent(percent);
            zoom.setText(String.valueOf(percent));
            ZoomManager.apply(this, this.findViewById(R.id.root));
        });
    }

    private void setLauncherAsDefault() {
        try {
            startActivity(new Intent(android.provider.Settings.ACTION_HOME_SETTINGS));
            return;
        } catch (Exception ignored) {}
        try {
            getPackageManager().clearPackagePreferredActivities(getPackageName());
            Intent intent = new Intent(Intent.ACTION_MAIN);
            intent.addCategory(Intent.CATEGORY_HOME);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, R.string.toast_unable_open_settings, Toast.LENGTH_SHORT).show();
        }
    }

    /** Phone (home screen) theme. Independent from the Catppuccin theme used by this screen. */
    private void setupDeviceThemeSection() {
        WdRadioGroup group = findViewById(R.id.device_theme_group);
        String current = prefs.getDeviceTheme();
        for (final DeviceThemes.Palette palette : DeviceThemes.all()) {
            WdRadio radio = group.addOption(palette.label);
            radio.setChecked(palette.id.equals(current));
            radio.setOnClickListener(v -> prefs.setDeviceTheme(palette.id));
        }
        FontManager.apply(group, FontManager.getJersey25(this));
    }

    private void setupAppearanceSection() {
        WdRadioGroup themeGroup = findViewById(R.id.theme_group);
        String currentFlavor = prefs.getFlavor();
        for (final Themes.Flavor flavor : Themes.flavors()) {
            WdRadio radio = themeGroup.addOption(flavor.label);
            radio.setChecked(flavor.id.equals(currentFlavor));
            radio.setOnClickListener(v -> {
                prefs.setFlavor(flavor.id);
                updateAccentVisibility();
                ThemeManager.applyTheme(Settings.this, findViewById(R.id.root));
            });
        }
        FontManager.apply(themeGroup, FontManager.getJersey25(this));

        WdRadioGroup accentGroup = findViewById(R.id.accent_group);
        String currentAccent = prefs.getAccent();
        boolean random = PrefTheme.ACCENT_RANDOM.equals(currentAccent);
        WdRadio randomRadio = accentGroup.addOption(getString(R.string.label_accent_random));
        randomRadio.setChecked(random);
        randomRadio.setOnClickListener(v -> {
            prefs.setAccent(PrefTheme.ACCENT_RANDOM);
            ThemeManager.roll(Settings.this);
            ThemeManager.applyTheme(Settings.this, findViewById(R.id.root));
        });
        for (final Themes.Accent accent : Themes.accents()) {
            WdRadio radio = accentGroup.addOption(accent.label);
            radio.setChecked(!random && accent.id.equals(currentAccent));
            radio.setOnClickListener(v -> {
                prefs.setAccent(accent.id);
                ThemeManager.applyTheme(Settings.this, findViewById(R.id.root));
            });
        }
        FontManager.apply(accentGroup, FontManager.getJersey25(this));
        updateAccentVisibility();
    }

    private void updateAccentVisibility() {
        int visibility = Themes.hasAccents(prefs.getFlavor())
                ? View.VISIBLE : View.GONE;
        findViewById(R.id.accent_section).setVisibility(visibility);
        findViewById(R.id.accent_separator).setVisibility(visibility);
    }
}
