package com.rama.quetzal_zero.adapters;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.rama.quetzal_zero.R;
import com.rama.quetzal_zero.helpers.SettingsMenus;
import com.rama.quetzal_zero.managers.DeviceThemeManager;
import com.rama.quetzal_zero.managers.FontManager;
import com.rama.quetzal_zero.managers.ZoomManager;
import com.rama.quetzal_zero.objects.DeviceThemes;

import java.util.ArrayList;
import java.util.List;

/**
 * Rows of the in-screen settings / about menus. The highlighted row is drawn inverted. Checkbox and
 * radio rows are "[ ]" / "[x]" in their own fixed-width column, so nothing shifts when toggled.
 */
public class MenuAdapter extends BaseAdapter {
    public interface Listener {
        void onRowTapped(int position);
    }

    private static final String MARK_ON = "[x]";
    private static final String MARK_OFF = "[ ]";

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
        // Circular: past the last row comes the first one, before the first comes the last.
        int size = items.size();
        highlighted = ((highlighted + delta) % size + size) % size;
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
        LinearLayout row;
        TextView marker;
        TextView label;
        if (convertView instanceof LinearLayout) {
            row = (LinearLayout) convertView;
            marker = (TextView) row.getChildAt(0);
            label = (TextView) row.getChildAt(1);
        } else {
            row = new LinearLayout(context);
            row.setOrientation(LinearLayout.HORIZONTAL);
            int pad = context.getResources().getDimensionPixelSize(R.dimen.space_between_elements);
            row.setPadding(pad, pad, pad, pad);
            marker = new TextView(context);
            marker.setGravity(Gravity.LEFT);
            marker.setSingleLine(true);
            label = new TextView(context);
            label.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            for (TextView t : new TextView[]{marker, label}) {
                t.setTextSize(16);
                t.setTypeface(FontManager.getJersey25(context));
            }
            row.addView(marker);
            row.addView(label);
        }

        SettingsMenus.Item item = items.get(position);
        boolean hasMarker = item.type == SettingsMenus.Item.Type.CHECK || item.type == SettingsMenus.Item.Type.RADIO;
        marker.setVisibility(hasMarker ? View.VISIBLE : View.GONE);
        marker.setText(item.checked ? MARK_ON : MARK_OFF);
        label.setText(describe(item));

        DeviceThemes.Palette p = DeviceThemeManager.current(context);
        boolean on = position == highlighted;
        row.setBackgroundColor(on ? p.ink : Color.TRANSPARENT);
        int color = on ? p.screen : p.ink;
        marker.setTextColor(color);
        label.setTextColor(color);
        row.setOnClickListener(v -> {
            if (listener != null) listener.onRowTapped(position);
        });

        ZoomManager.apply(context, row);
        // Same width for "[x]" and "[ ]" (a space is narrower than an x), measured at the zoomed size.
        Paint paint = marker.getPaint();
        marker.setWidth((int) Math.ceil(Math.max(paint.measureText(MARK_ON), paint.measureText(MARK_OFF)))
                + marker.getPaddingLeft() + marker.getPaddingRight() + label.getPaddingLeft());
        return row;
    }

    private static String describe(SettingsMenus.Item item) {
        switch (item.type) {
            case SUBMENU:
                return item.label + "  >";
            case STEPPER:
                return item.label + "  < " + item.value + " >";
            case CHECK:
            case RADIO:
                return " " + item.label;
            default:
                return item.label;
        }
    }
}
