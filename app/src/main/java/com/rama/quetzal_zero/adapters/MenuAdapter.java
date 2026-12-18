package com.rama.quetzal_zero.adapters;

import android.content.Context;
import android.graphics.Color;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.TextView;

import com.rama.quetzal_zero.helpers.SettingsMenus;
import com.rama.quetzal_zero.managers.DeviceThemeManager;
import com.rama.quetzal_zero.managers.FontManager;
import com.rama.quetzal_zero.managers.ZoomManager;
import com.rama.quetzal_zero.objects.DeviceThemes;

import java.util.ArrayList;
import java.util.List;

/** Rows of the in-screen settings / about menus. The highlighted row is drawn inverted. */
public class MenuAdapter extends BaseAdapter {
    public interface Listener {
        void onRowTapped(int position);
    }

    private final Context context;
    private final List<SettingsMenus.Item> items = new ArrayList<>();
    private int highlighted = 0;
    private Listener listener;

    public MenuAdapter(Context context) {
        this.context = context;
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void setItems(List<SettingsMenus.Item> newItems, int highlight) {
        items.clear();
        items.addAll(newItems);
        highlighted = items.isEmpty() ? -1 : Math.max(0, Math.min(items.size() - 1, highlight));
        notifyDataSetChanged();
    }

    public int getHighlighted() {
        return highlighted;
    }

    public SettingsMenus.Item getHighlightedItem() {
        return highlighted < 0 ? null : items.get(highlighted);
    }

    /** Moves the highlight; returns the new position. */
    public int moveHighlight(int delta) {
        if (items.isEmpty()) return -1;
        highlighted = Math.max(0, Math.min(items.size() - 1, highlighted + delta));
        notifyDataSetChanged();
        return highlighted;
    }

    @Override
    public int getCount() {
        return items.size();
    }

    @Override
    public SettingsMenus.Item getItem(int position) {
        return items.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public View getView(final int position, View convertView, ViewGroup parent) {
        TextView row = convertView instanceof TextView ? (TextView) convertView : new TextView(context);
        int pad = context.getResources().getDimensionPixelSize(com.rama.quetzal_zero.R.dimen.space_between_elements);
        row.setPadding(pad, pad, pad, pad);
        row.setTextSize(16);
        row.setTypeface(FontManager.getJersey25(context));
        row.setText(describe(items.get(position)));

        DeviceThemes.Palette p = DeviceThemeManager.current(context);
        boolean on = position == highlighted;
        row.setBackgroundColor(on ? p.ink : Color.TRANSPARENT);
        row.setTextColor(on ? p.screen : p.ink);
        row.setOnClickListener(v -> {
            if (listener != null) listener.onRowTapped(position);
        });
        ZoomManager.apply(context, row);
        return row;
    }

    private static String describe(SettingsMenus.Item item) {
        switch (item.type) {
            case SUBMENU:
                return item.label + "  >";
            case CHECK:
                return (item.checked ? "[x] " : "[ ] ") + item.label;
            case RADIO:
                return (item.checked ? "(*) " : "( ) ") + item.label;
            case STEPPER:
                return item.label + "  < " + item.value + " >";
            default:
                return item.label;
        }
    }
}
