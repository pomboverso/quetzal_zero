package com.rama.quetzal_zero.managers;

import android.content.Context;

/** Custom app names (the only thing GroupManager did that is still needed). */
public class AppLabelManager {
    private final PrefsManager prefs;

    public AppLabelManager(Context context) {
        prefs = PrefsManager.getInstance(context);
    }

    public String getAppLabel(AppsProvider.AppEntry app) {
        String custom = prefs.getCustomName(app.key);
        return custom != null ? custom : app.label;
    }

    public void renameApp(String appKey, String label) {
        prefs.setCustomName(appKey, FontManager.sanitizeForFont(label));
    }

    public void resetAppLabel(String appKey) {
        prefs.clearCustomName(appKey);
    }

    public String getDisplayLabel(AppsProvider.AppEntry app) {
        String label = getAppLabel(app);
        if (app.isOtherProfile && prefs.hasProfileIndicator()) {
            return "[" + app.profileInitial + "] " + label;
        }
        return label;
    }
}
