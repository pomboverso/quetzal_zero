package com.rama.quetzal_zero.managers;

import android.app.Activity;
import android.content.Context;
import android.graphics.PorterDuff;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import com.rama.quetzal_zero.R;
import com.rama.quetzal_zero.helpers.SystemBars;
import com.rama.quetzal_zero.objects.DeviceThemes;
import com.rama.quetzal_zero.widgets.Keyboard;

public final class DeviceThemeManager {
    private DeviceThemeManager() {
    }

    public static DeviceThemes.Palette current(Context context) {
        return DeviceThemes.get(PrefsManager.getInstance(context).getDeviceTheme());
    }

    public static GradientDrawable border(int fill, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(fill);
        d.setStroke(2, stroke);
        return d;
    }

    public static void apply(Activity activity, View root) {
        DeviceThemes.Palette p = current(activity);
        SystemBars.apply(activity, p.body);
        root.setBackgroundColor(p.body);

        root.findViewById(R.id.screen).setBackgroundColor(p.screen);

        int[] inkTexts = {R.id.time, R.id.date, R.id.soft_left, R.id.soft_center, R.id.soft_right, R.id.empty_text, R.id.rename_title,
                R.id.options_title, R.id.option_rename, R.id.option_app_settings,
                R.id.status_icons, R.id.status_battery, R.id.status_day, R.id.menu_title, R.id.dial_title, R.id.tui_empty,
                R.id.txori_tabs, R.id.txori_big, R.id.txori_sub};
        for (int id : inkTexts) ((TextView) root.findViewById(id)).setTextColor(p.ink);

        ((ImageView) root.findViewById(R.id.lock_icon)).setColorFilter(p.ink, PorterDuff.Mode.SRC_IN);

        TextView query = root.findViewById(R.id.query_view);
        query.setTextColor(p.ink);
        query.setBackground(border(p.screen, p.ink));

        TextView tuiQuery = root.findViewById(R.id.tui_query);
        tuiQuery.setTextColor(p.ink);
        tuiQuery.setBackground(border(p.screen, p.ink));

        TextView dial = root.findViewById(R.id.dial_input);
        dial.setTextColor(p.ink);
        dial.setBackground(border(p.screen, p.ink));

        TextView txoriInput = root.findViewById(R.id.txori_input);
        txoriInput.setTextColor(p.ink);
        txoriInput.setBackground(border(p.screen, p.ink));

        TextView rename = root.findViewById(R.id.rename_input);
        rename.setTextColor(p.ink);
        rename.setBackground(border(p.screen, p.ink));

        ((Keyboard) root.findViewById(R.id.keyboard)).applyPalette(p);
    }
}
