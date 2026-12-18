package com.rama.quetzal_zero.managers;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import com.rama.quetzal_zero.objects.DeviceThemes;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

public class PrefsManager {
    public static final String PREVENT_ROTATION = "settings:prevent_rotation";
    private static final String PREFS_NAME = "quetzal_zero";
    private static final String KEY_DEVICE_THEME = "settings:device_theme";
    private static final String KEY_HIDE_SYSTEM_BAR = "settings:hide_system_bar";
    private static final String KEY_SHOW_API_INDICATORS = "apps:show_api_indicators";
    private static final String APPS_SHOW_SIZE = "apps:show_size";
    private static final String KEY_PROFILE_INDICATOR = "apps:profile_indicator";
    private static final String KEY_ZOOM_PERCENT = "settings:zoom_percent";
    private static PrefsManager instance;
    private final SharedPreferences prefs;

    private PrefsManager(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static synchronized PrefsManager getInstance(Context context) {
        if (instance == null) {
            instance = new PrefsManager(context);
        }
        return instance;
    }

    private void put(String k, String value) {
        prefs.edit().putString(k, value).apply();
    }

    private void put(String k, int value) {
        prefs.edit().putInt(k, value).apply();
    }

    private void put(String k, boolean value) {
        prefs.edit().putBoolean(k, value).apply();
    }

    private String key(String... parts) {
        return TextUtils.join(":", parts);
    }

    private List<String> splitCsv(String value) {
        List<String> result = new ArrayList<>();
        if (value == null || value.isEmpty()) return result;
        String[] parts = value.split(",");
        for (String part : parts) {
            if (!part.isEmpty()) result.add(part);
        }
        return result;
    }

    private String joinCsv(java.util.Collection<String> values) {
        return TextUtils.join(",", values);
    }

    public String getCustomName(String appKey) {
        return prefs.getString(key("app", appKey, "label"), null);
    }

    public void setCustomName(String appKey, String label) {
        put(key("app", appKey, "label"), label);
    }

    public void clearCustomName(String appKey) {
        prefs.edit().remove(key("app", appKey, "label")).apply();
    }

    public List<String> getTrackedKeys() {
        return splitCsv(prefs.getString(key("apps", "tracked"), ""));
    }

    public void syncTracked(List<String[]> entries) {
        LinkedHashSet<String> keys = new LinkedHashSet<>(getTrackedKeys());
        SharedPreferences.Editor editor = prefs.edit();
        boolean dirty = false;
        for (int i = 0; i < entries.size(); i++) {
            String[] e = entries.get(i);
            if (keys.add(e[0])) dirty = true;
            dirty |= putIfChanged(editor, key("app", e[0], "pkg"), e[1]);
            dirty |= putIfChanged(editor, key("app", e[0], "act"), e[2]);
            dirty |= putIfChanged(editor, key("app", e[0], "orig_label"), e[3]);
            dirty |= putIfChanged(editor, key("app", e[0], "initial"), e[4]);
        }
        if (dirty) {
            editor.putString(key("apps", "tracked"), joinCsv(keys)).apply();
        }
    }

    private boolean putIfChanged(SharedPreferences.Editor editor, String k, String value) {
        if (value.equals(prefs.getString(k, null))) return false;
        editor.putString(k, value);
        return true;
    }

    public String[] getTrackedMeta(String appKey) {
        String pkg = prefs.getString(key("app", appKey, "pkg"), null);
        if (pkg == null) return null;
        return new String[]{
                pkg,
                prefs.getString(key("app", appKey, "act"), ""),
                prefs.getString(key("app", appKey, "orig_label"), pkg),
                prefs.getString(key("app", appKey, "initial"), "")
        };
    }

    public void untrackApp(String appKey) {
        List<String> keys = getTrackedKeys();
        keys.remove(appKey);
        prefs.edit()
                .putString(key("apps", "tracked"), joinCsv(keys))
                .remove(key("app", appKey, "pkg"))
                .remove(key("app", appKey, "act"))
                .remove(key("app", appKey, "orig_label"))
                .remove(key("app", appKey, "initial"))
                .remove(key("app", appKey, "label"))
                .apply();
    }

    public String getDeviceTheme() {
        String id = prefs.getString(KEY_DEVICE_THEME, DeviceThemes.DEFAULT_ID);
        return DeviceThemes.isValid(id) ? id : DeviceThemes.DEFAULT_ID;
    }

    public void setDeviceTheme(String id) {
        put(KEY_DEVICE_THEME, id);
    }

    public boolean isSystemBarHidden() {
        return getBoolean(KEY_HIDE_SYSTEM_BAR, false);
    }

    public void setSystemBarHidden(boolean value) {
        setBoolean(KEY_HIDE_SYSTEM_BAR, value);
    }

    public boolean hasApiIndicatorsVisible() {
        return getBoolean(KEY_SHOW_API_INDICATORS, false);
    }

    public void setApiIndicatorsVisible(boolean value) {
        setBoolean(KEY_SHOW_API_INDICATORS, value);
    }

    public boolean hasAppSizeVisible() {
        return getBoolean(APPS_SHOW_SIZE, false);
    }

    public void setAppSizeVisible(boolean value) {
        setBoolean(APPS_SHOW_SIZE, value);
    }

    public boolean hasProfileIndicator() {
        return getBoolean(KEY_PROFILE_INDICATOR, true);
    }

    public void setProfileIndicator(boolean value) {
        setBoolean(KEY_PROFILE_INDICATOR, value);
    }

    public int getZoomPercent() {
        return prefs.getInt(KEY_ZOOM_PERCENT, 100);
    }

    public void setZoomPercent(int percent) {
        put(KEY_ZOOM_PERCENT, percent);
    }

    public boolean getBoolean(String key, boolean defaultValue) {
        return prefs.getBoolean(key, defaultValue);
    }

    public void setBoolean(String key, boolean value) {
        put(key, value);
    }
}
