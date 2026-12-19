package com.rama.quetzal_zero.adapters;

import android.content.Context;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.TextView;

import com.rama.quetzal_zero.R;
import com.rama.quetzal_zero.managers.DeviceThemeManager;
import com.rama.quetzal_zero.managers.FontManager;
import com.rama.quetzal_zero.managers.ZoomManager;
import com.rama.quetzal_zero.objects.DeviceThemes;

import java.util.ArrayList;
import java.util.List;

/** Plain rows (marker, title, value) for every list inside txori; the highlight is drawn inverted. */
public class TxoriRowAdapter extends BaseAdapter {
    public static final class Row {
        public final String marker;
        public final String title;
        public final String value;
        public final boolean dim;

        public Row(String marker, String title, String value, boolean dim) {
            this.marker = marker;
            this.title = title;
            this.value = value;
            this.dim = dim;
        }
    }

    private final Context context;
    private List<Row> rows = new ArrayList<>();
    private int highlighted = 0;

    public TxoriRowAdapter(Context context) {
        this.context = context;
    }

    public void setRows(List<Row> next) {
        rows = next;
        if (rows.isEmpty()) highlighted = -1;
        else highlighted = Math.max(0, Math.min(highlighted, rows.size() - 1));
        notifyDataSetChanged();
    }

    public int getHighlighted() {
        return highlighted;
    }

    public void setHighlighted(int position) {
        highlighted = rows.isEmpty() ? -1 : Math.max(0, Math.min(position, rows.size() - 1));
        notifyDataSetChanged();
    }

    /** Circular, like every other list. Returns the new position. */
    public int move(int direction) {
        if (rows.isEmpty()) return -1;
        int size = rows.size();
        highlighted = highlighted < 0 ? (direction < 0 ? size - 1 : 0) : ((highlighted + direction) % size + size) % size;
        notifyDataSetChanged();
        return highlighted;
    }

    @Override
    public int getCount() {
        return rows.size();
    }

    @Override
    public Row getItem(int position) {
        return rows.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        View view = convertView != null ? convertView
                : LayoutInflater.from(context).inflate(R.layout.list_item_row, parent, false);
        Row row = rows.get(position);
        DeviceThemes.Palette p = DeviceThemeManager.current(context);
        boolean on = position == highlighted;
        view.setBackgroundColor(on ? p.ink : Color.TRANSPARENT);
        int main = on ? p.screen : (row.dim ? p.dim : p.ink);
        int small = on ? p.screen : p.dim;

        TextView marker = view.findViewById(R.id.row_marker);
        TextView title = view.findViewById(R.id.row_title);
        TextView value = view.findViewById(R.id.row_value);
        marker.setText(row.marker);
        title.setText(row.title);
        value.setText(row.value);
        marker.setTextColor(main);
        title.setTextColor(main);
        value.setTextColor(small);
        FontManager.apply(view, FontManager.getJersey25(context));
        ZoomManager.apply(context, view);
        return view;
    }
}
