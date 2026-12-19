package com.rama.quetzal_zero.adapters;

import android.content.Context;
import android.os.Build;
import android.os.SystemClock;
import android.view.LayoutInflater;
import android.graphics.Color;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.rama.quetzal_zero.R;
import com.rama.quetzal_zero.helpers.FileSizes;
import com.rama.quetzal_zero.managers.AppsProvider;
import com.rama.quetzal_zero.managers.FontManager;
import com.rama.quetzal_zero.managers.AppLabelManager;
import com.rama.quetzal_zero.managers.DeviceThemeManager;
import com.rama.quetzal_zero.managers.PrefsManager;
import com.rama.quetzal_zero.managers.ZoomManager;
import com.rama.quetzal_zero.objects.DeviceThemes;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class AppListAdapter extends BaseAdapter {
    private static final long APP_SIZE_WARNING_BYTES = 200L * 1024L * 1024L;
    public static final int NO_HIGHLIGHT = -1;

    public interface Listener {
        void onAppLaunchFailed();

        /** Long press on an app row. */
        void onAppLongPressed(AppsProvider.AppEntry app);

        /** An app was picked while in "rename applications" mode. */
        void onAppRenameRequested(AppsProvider.AppEntry app);
    }

    private final Context context;
    private final AppsProvider appsProvider;
    private final AppLabelManager labels;
    private final List<AppsProvider.AppEntry> items = new ArrayList<>();
    private String query = "";
    private int highlighted = NO_HIGHLIGHT;
    private Listener listener;
    private boolean renameMode;

    public AppListAdapter(Context context, AppsProvider appsProvider, AppLabelManager labels) {
        this.context = context;
        this.appsProvider = appsProvider;
        this.labels = labels;
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    private static final long LONG_PRESS_TAIL_MS = 500;
    private boolean longPressHandled;
    private long lastTouchTime;

    public void onTouch(int action, long eventTime) {
        lastTouchTime = eventTime;
        if (action == MotionEvent.ACTION_DOWN) {
            longPressHandled = false;
        }
    }

    void onLongPress() {
        longPressHandled = true;
    }

    boolean isLongPressTail(long now) {
        return longPressHandled && now - lastTouchTime < LONG_PRESS_TAIL_MS;
    }

    public void refresh() {
        List<AppsProvider.AppEntry> allApps = appsProvider.getTracked();
        items.clear();
        buildItems(allApps);
        clampHighlight();
        notifyDataSetChanged();
    }

    public String getQuery() {
        return query;
    }

    public boolean hasQuery() {
        return !query.trim().isEmpty();
    }

    public void setQuery(String newQuery) {
        String normalized = newQuery == null ? "" : newQuery;
        if (normalized.equals(query)) return;
        query = normalized;
        highlighted = 0;
        refresh();
    }

    private void buildItems(List<AppsProvider.AppEntry> allApps) {
        final String q = query.trim().toLowerCase(Locale.getDefault());
        final Map<String, Integer> scores = new HashMap<>();
        for (int i = 0; i < allApps.size(); i++) {
            AppsProvider.AppEntry app = allApps.get(i);
            int score = matchScore(labels.getAppLabel(app), q);
            if (score < 0) continue;
            scores.put(app.key, score);
            items.add(app);
        }
        Collections.sort(items, (a, b) -> {
            int byLevel = a.getStatusLevel() - b.getStatusLevel();
            if (byLevel != 0) return byLevel;
            int byScore = scores.get(a.key) - scores.get(b.key);
            if (byScore != 0) return byScore;
            int byLabel = labels.getAppLabel(a).compareToIgnoreCase(labels.getAppLabel(b));
            if (byLabel != 0) return byLabel;
            if (a.isOtherProfile != b.isOtherProfile) return a.isOtherProfile ? 1 : -1;
            return a.key.compareTo(b.key);
        });
    }

    /**
     * -1 = no match. 0 = label starts with the query, 1 = a word starts with it, 2 = contains it,
     * 3 = every space separated term is contained somewhere. An empty query matches everything.
     */
    private static int matchScore(String label, String q) {
        if (q.isEmpty()) return 0;
        String l = label.toLowerCase(Locale.getDefault());
        if (l.startsWith(q)) return 0;
        if (l.contains(" " + q)) return 1;
        if (l.contains(q)) return 2;
        String[] terms = q.split("\\s+");
        for (String term : terms) {
            if (!l.contains(term)) return -1;
        }
        return 3;
    }

    // ---- keyboard navigation -------------------------------------------------------------

    public int getHighlighted() {
        return highlighted;
    }

    /** Moves the highlight one row; returns the new position (or NO_HIGHLIGHT for an empty list). */
    public int moveHighlight(int direction) {
        if (items.isEmpty()) return NO_HIGHLIGHT;
        // Circular: past the last row comes the first one, before the first comes the last.
        int size = items.size();
        if (highlighted == NO_HIGHLIGHT) {
            highlighted = direction < 0 ? size - 1 : 0;
        } else {
            highlighted = ((highlighted + direction) % size + size) % size;
        }
        notifyDataSetChanged();
        return highlighted;
    }

    /** Puts the highlight back on the first row (there is always one while the list has rows). */
    public void clearHighlight() {
        highlighted = items.isEmpty() ? NO_HIGHLIGHT : 0;
        notifyDataSetChanged();
    }

    /** ENTER: launches the highlighted app. Returns false when nothing is highlighted. */
    public boolean launchHighlighted() {
        if (highlighted < 0 || highlighted >= items.size()) return false;
        performRowAction(highlighted);
        return true;
    }

    private void clampHighlight() {
        if (items.isEmpty()) {
            highlighted = NO_HIGHLIGHT;
        } else if (highlighted < 0) {
            highlighted = 0;
        } else if (highlighted >= items.size()) {
            highlighted = items.size() - 1;
        }
    }

    @Override
    public int getCount() {
        return items.size();
    }

    @Override
    public Object getItem(int position) {
        return items.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        return getAppView(items.get(position), position, convertView, parent);
    }

    private void handleAppClick(AppsProvider.AppEntry app) {
        if (isLongPressTail(SystemClock.uptimeMillis())) return;
        if (app.unavailable || !appsProvider.launch(app)) {
            if (listener != null) {
                listener.onAppLaunchFailed();
            }
        }
    }

    /** While on, picking an app opens its rename view instead of launching it. */
    public void setRenameMode(boolean on) {
        renameMode = on;
    }

    public boolean isRenameMode() {
        return renameMode;
    }

    public void performRowAction(int position) {
        if (position < 0 || position >= items.size()) return;
        if (renameMode) {
            if (listener != null) listener.onAppRenameRequested(items.get(position));
            return;
        }
        handleAppClick(items.get(position));
    }

    private View getAppView(final AppsProvider.AppEntry app, int position, View convertView, ViewGroup parent) {
        View view = convertView;
        if (view == null) {
            view = LayoutInflater.from(context).inflate(R.layout.list_item_app, parent, false);
        }
        final TextView label = view.findViewById(R.id.app_label);
        android.graphics.Typeface font = FontManager.getJersey25(context);
        label.setTypeface(font);
        DeviceThemes.Palette palette = DeviceThemeManager.current(context);
        PrefsManager prefs = PrefsManager.getInstance(context);
        // The keyboard-highlighted row is drawn inverted, like the selection bar on old phones.
        boolean highlight = position == highlighted;
        view.setBackgroundColor(highlight ? palette.ink : Color.TRANSPARENT);
        int level = app.getStatusLevel();
        int dimColor = highlight ? palette.screen : palette.dim;
        label.setTextColor(highlight ? palette.screen : (level != AppsProvider.AppEntry.LEVEL_NONE ? palette.dim : palette.ink));
        String prefix = level == AppsProvider.AppEntry.LEVEL_NONE ? "" : "(" + level + ") ";
        label.setText(prefix + labels.getDisplayLabel(app));
        View emptySpace = view.findViewById(R.id.empty_space);
        LinearLayout apiRow = view.findViewById(R.id.api);
        if (!app.isGhost() && prefs.hasApiIndicatorsVisible()) {
            TextView minApiText = view.findViewById(R.id.min_api);
            TextView apiSeparator = view.findViewById(R.id.api_separator);
            TextView targetApiText = view.findViewById(R.id.target_api);
            minApiText.setTypeface(font);
            apiSeparator.setTypeface(font);
            targetApiText.setTypeface(font);
            apiRow.setVisibility(View.VISIBLE);
            minApiText.setText(String.valueOf(app.getMinSdkVersion()));
            targetApiText.setText(String.valueOf(app.getTargetSdkVersion()));
            boolean isOutdatedTarget = app.getTargetSdkVersion() < Build.VERSION.SDK_INT;
            int apiColor = isOutdatedTarget && !highlight ? palette.ink : dimColor;
            minApiText.setTextColor(apiColor);
            apiSeparator.setTextColor(apiColor);
            targetApiText.setTextColor(apiColor);
        } else {
            apiRow.setVisibility(View.GONE);
        }
        TextView appSize = view.findViewById(R.id.app_size);
        appSize.setTypeface(font);
        if (!app.isGhost() && prefs.hasAppSizeVisible()) {
            long sizeBytes = appsProvider.getAppSizeBytes(app);
            appSize.setVisibility(View.VISIBLE);
            appSize.setText(FileSizes.format(sizeBytes));
            appSize.setTextColor(sizeBytes > APP_SIZE_WARNING_BYTES && !highlight ? palette.ink : dimColor);
        } else {
            appSize.setVisibility(View.GONE);
        }
        View.OnClickListener launch = v -> handleAppClick(app);
        view.setOnClickListener(launch);
        label.setOnClickListener(launch);
        emptySpace.setOnClickListener(launch);
        View.OnLongClickListener selectOnLongPress = v -> {
            onLongPress();
            if (listener != null) listener.onAppLongPressed(app);
            return true;
        };
        view.setOnLongClickListener(selectOnLongPress);
        label.setOnLongClickListener(selectOnLongPress);
        emptySpace.setOnLongClickListener(selectOnLongPress);
        ZoomManager.apply(context, view);
        return view;
    }
}