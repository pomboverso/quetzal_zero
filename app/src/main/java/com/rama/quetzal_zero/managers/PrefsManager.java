package com.rama.quetzal_zero.managers;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import com.rama.quetzal_zero.R;
import com.rama.quetzal_zero.objects.DeviceThemes;
import com.rama.quetzal_zero.widgets.Keyboard;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

public class PrefsManager {
    public static final String APP_HOME = "home";
    public static final String APP_MAKO = "mako";
    public static final String APP_TUI = "tui";
    public static final String APP_TXORI = "txori";
    public static final String SORT_AZ = "az";
    public static final String SORT_ZA = "za";
    private static final String KEY_KEEP_SCREEN_AWAKE = "system:keep_screen_awake";
    private static final String KEY_SORT_STYLE = "tui:sort:style";
    private static final String KEY_KEEP_TOGETHER = "tui:sort:keep_together";
    private static final String KEY_RESPECT_NOMEDIA = "tui:respect_nomedia";
    private static final String KEY_DISABLED_FOLDERS = "tui:folders:disabled";
    private static final String KEY_ALL_FOLDERS = "tui:folders:all";
    private static final String FORMAT_KEY_PREFIX = "tui:includes:";
    private static final String KEY_KEYBOARD_PREFIX = "keyboard:";
    private static final String KEY_SAME_KEYBOARD = "keyboard_same";
    private static final String KEY_GLOBAL_KEYBOARD = "keyboard_global";
    private Context appContext;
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
        appContext = context.getApplicationContext();
        prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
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

    public boolean isKeepScreenAwake() {
        return getBoolean(KEY_KEEP_SCREEN_AWAKE, false);
    }

    public void setKeepScreenAwake(boolean value) {
        setBoolean(KEY_KEEP_SCREEN_AWAKE, value);
    }

    /** Keyboard layout (Keyboard.LAYOUT_*) used while {@code app} (one of the APP_* names) is open. */
    public int getKeyboard(String app) {
        if (isSameKeyboard()) return getGlobalKeyboard();
        int layout = prefs.getInt(KEY_KEYBOARD_PREFIX + app, defaultKeyboard(app));
        return layout >= 0 && layout < Keyboard.LAYOUT_COUNT ? layout : defaultKeyboard(app); // e.g. the removed "pad only"
    }

    public void setKeyboard(String app, int layout) {
        if (isSameKeyboard()) {
            setGlobalKeyboard(layout);
            return;
        }
        put(KEY_KEYBOARD_PREFIX + app, layout);
    }

    /** One input for every view (the per-app assignments are ignored while this is on). */
    public boolean isSameKeyboard() {
        return getBoolean(KEY_SAME_KEYBOARD, false);
    }

    public void setSameKeyboard(boolean value) {
        setBoolean(KEY_SAME_KEYBOARD, value);
    }

    public int getGlobalKeyboard() {
        int layout = prefs.getInt(KEY_GLOBAL_KEYBOARD, Keyboard.LAYOUT_QWERTY);
        return layout >= 0 && layout < Keyboard.LAYOUT_COUNT ? layout : Keyboard.LAYOUT_QWERTY;
    }

    public void setGlobalKeyboard(int layout) {
        put(KEY_GLOBAL_KEYBOARD, layout);
    }

    private static int defaultKeyboard(String app) {
        switch (app) {
            case APP_HOME:
                return Keyboard.LAYOUT_NUMPAD;
            case APP_TUI:
                return Keyboard.LAYOUT_ROLLER;
            default:
                return Keyboard.LAYOUT_QWERTY;
        }
    }

    // ---- tui (music) ---------------------------------------------------------------------

    public String getSortStyle() {
        return prefs.getString(KEY_SORT_STYLE, SORT_AZ);
    }

    public void setSortStyle(String style) {
        put(KEY_SORT_STYLE, style);
    }

    public boolean isKeepTogether() {
        return getBoolean(KEY_KEEP_TOGETHER, false);
    }

    public void setKeepTogether(boolean value) {
        setBoolean(KEY_KEEP_TOGETHER, value);
    }

    public boolean isRespectNomedia() {
        return getBoolean(KEY_RESPECT_NOMEDIA, true);
    }

    public void setRespectNomedia(boolean value) {
        setBoolean(KEY_RESPECT_NOMEDIA, value);
    }

    public String[] allSupportedAudioFormats() {
        return appContext.getResources().getStringArray(R.array.supported_audio_formats);
    }

    public boolean isAudioFormatEnabled(String format) {
        return getBoolean(formatKey(format), true);
    }

    public void setAudioFormatEnabled(String format, boolean enabled) {
        setBoolean(formatKey(format), enabled);
    }

    public Set<String> getEnabledAudioFormats() {
        Set<String> enabled = new HashSet<>();
        for (String format : allSupportedAudioFormats()) {
            if (isAudioFormatEnabled(format)) enabled.add(format.toLowerCase(Locale.ROOT));
        }
        return enabled;
    }

    private static String formatKey(String format) {
        return FORMAT_KEY_PREFIX + format.toLowerCase(Locale.ROOT);
    }

    public Set<String> getDisabledFolders() {
        return splitLines(prefs.getString(KEY_DISABLED_FOLDERS, ""));
    }

    public void setDisabledFolders(Collection<String> folders) {
        put(KEY_DISABLED_FOLDERS, joinLines(folders));
    }

    public Set<String> getAllFolders() {
        return splitLines(prefs.getString(KEY_ALL_FOLDERS, ""));
    }

    public void setAllFolders(Collection<String> folders) {
        put(KEY_ALL_FOLDERS, joinLines(folders));
    }

    private static Set<String> splitLines(String raw) {
        Set<String> result = new TreeSet<>();
        if (raw == null || raw.trim().length() == 0) return result;
        for (String line : raw.split("\n")) {
            if (line.trim().length() > 0) result.add(line);
        }
        return result;
    }

    private static String joinLines(Collection<String> values) {
        return TextUtils.join("\n", new TreeSet<>(values));
    }

    // ---- txori ---------------------------------------------------------------------------

    public static final String NOTIFY_SOUNDS = "txori:sounds";
    public static final String NOTIFY_VIBRATE = "txori:vibrate";
    public static final String NOTIFY_FLASH = "txori:flash";
    public static final String NOTIFY_CAMERA = "txori:camera";
    private static final String DEFAULT_TIMER = "003000";

    /** Notification flags: only the sounds are on until the user changes them. */
    public boolean getFlag(String key) {
        return getBoolean(key, NOTIFY_SOUNDS.equals(key));
    }

    public String getAppTimer() {
        return prefs.getString("txori:timer", DEFAULT_TIMER);
    }

    public void setAppTimer(String hhmmss) {
        put("txori:timer", hhmmss);
    }

    // ---- import / export -----------------------------------------------------------------

    /** Every setting (themes, keyboards, renamed apps, tui options...) as JSON, each value tagged with its type. */
    public String exportJson() throws org.json.JSONException {
        org.json.JSONObject out = new org.json.JSONObject();
        for (java.util.Map.Entry<String, ?> e : prefs.getAll().entrySet()) {
            Object v = e.getValue();
            org.json.JSONObject item = new org.json.JSONObject();
            if (v instanceof Boolean) item.put("t", "b").put("v", v);
            else if (v instanceof Integer) item.put("t", "i").put("v", v);
            else if (v instanceof Long) item.put("t", "l").put("v", v);
            else if (v instanceof Float) item.put("t", "f").put("v", (double) (Float) v);
            else if (v instanceof String) item.put("t", "s").put("v", v);
            else if (v instanceof Set) item.put("t", "set").put("v", new org.json.JSONArray((Set<?>) v));
            else continue;
            out.put(e.getKey(), item);
        }
        return out.toString(2);
    }

    /** Replaces all settings with the ones in {@code json}. Returns false (and changes nothing) if it cannot be read. */
    public boolean importJson(String json) {
        try {
            org.json.JSONObject in = new org.json.JSONObject(json);
            android.content.SharedPreferences.Editor editor = prefs.edit();
            editor.clear();
            java.util.Iterator<String> keys = in.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                org.json.JSONObject item = in.getJSONObject(key);
                switch (item.getString("t")) {
                    case "b":
                        editor.putBoolean(key, item.getBoolean("v"));
                        break;
                    case "i":
                        editor.putInt(key, item.getInt("v"));
                        break;
                    case "l":
                        editor.putLong(key, item.getLong("v"));
                        break;
                    case "f":
                        editor.putFloat(key, (float) item.getDouble("v"));
                        break;
                    case "s":
                        editor.putString(key, item.getString("v"));
                        break;
                    case "set":
                        Set<String> values = new HashSet<>();
                        org.json.JSONArray array = item.getJSONArray("v");
                        for (int i = 0; i < array.length(); i++) values.add(array.getString(i));
                        editor.putStringSet(key, values);
                        break;
                    default:
                        break;
                }
            }
            return editor.commit();
        } catch (org.json.JSONException e) {
            return false;
        }
    }

    public boolean getBoolean(String key, boolean defaultValue) {
        return prefs.getBoolean(key, defaultValue);
    }

    public void setBoolean(String key, boolean value) {
        put(key, value);
    }
}
