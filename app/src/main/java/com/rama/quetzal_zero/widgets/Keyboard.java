package com.rama.quetzal_zero.widgets;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.util.AttributeSet;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.rama.quetzal_zero.R;
import com.rama.quetzal_zero.helpers.Haptics;
import com.rama.quetzal_zero.managers.FontManager;
import com.rama.quetzal_zero.objects.DeviceThemes;

import java.util.ArrayList;
import java.util.List;

public class Keyboard extends LinearLayout {
    public static final int UP = 1;
    public static final int DOWN = 2;
    public static final int LEFT = 3;
    public static final int RIGHT = 4;

    public interface Listener {
        void onChar(char c);

        void onDelete();

        void onClear();

        void onSpace();

        void onEnter();

        void onOptionA();

        void onOptionB();

        void onArrow(int direction);
    }


    private final List<TextView> keys = new ArrayList<>();
    private DPad dpad;
    private int gap;
    private Listener listener;

    public Keyboard(Context context) {
        this(context, null);
    }

    public Keyboard(Context context, AttributeSet attrs) {
        super(context, attrs);
        setOrientation(VERTICAL);
        gap = getResources().getDimensionPixelSize(R.dimen.space_between_keys);
        build();
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    private void build() {
        LinearLayout top = row();
        TextView optionA = key(getContext().getString(R.string.key_soft_placeholder), 1.5f, () -> {
            if (listener != null) listener.onOptionA();
        });
        optionA.getLayoutParams().height = LayoutParams.MATCH_PARENT;
        top.addView(optionA);
        dpad = new DPad(getContext());
        LayoutParams padParams = new LayoutParams(0, dp(56), 2f);
        padParams.rightMargin = gap;
        dpad.setLayoutParams(padParams);
        dpad.setOnDirection(direction -> {
            if (listener != null) listener.onArrow(direction);
        });
        top.addView(dpad);
        TextView optionB = key(getContext().getString(R.string.key_soft_placeholder), 1.5f, () -> {
            if (listener != null) listener.onOptionB();
        });
        optionB.getLayoutParams().height = LayoutParams.MATCH_PARENT;
        top.addView(optionB);
        addView(top);

        addView(charRow("1234567890"));
        addView(charRow("qwertyuiop"));

        LinearLayout home = charRow("asdfghjkl");
        TextView delete = key(getContext().getString(R.string.key_delete), 1f, () -> {
            if (listener != null) listener.onDelete();
        });
        delete.setOnLongClickListener(Haptics.onLongClick(v -> {
            if (listener != null) listener.onClear();
            return true;
        }));
        home.addView(delete);
        addView(home);

        LinearLayout bottomLetters = charRow("zxcvbnm");
        bottomLetters.addView(charKey('.', 1f));
        bottomLetters.addView(charKey(',', 1f));
        bottomLetters.addView(key(getContext().getString(R.string.key_enter), 1f, () -> {
            if (listener != null) listener.onEnter();
        }));
        addView(bottomLetters);

        LinearLayout last = row();
        last.addView(emptyKey(2f));
        last.addView(key(getContext().getString(R.string.key_space), 6f, () -> {
            if (listener != null) listener.onSpace();
        }));
        last.addView(emptyKey(2f));
        addView(last);

        ((LayoutParams) getChildAt(getChildCount() - 1).getLayoutParams()).bottomMargin = 0;
        for (int r = 0; r < getChildCount(); r++) {
            LinearLayout row = (LinearLayout) getChildAt(r);
            ((LayoutParams) row.getChildAt(row.getChildCount() - 1).getLayoutParams()).rightMargin = 0;
        }

        FontManager.apply(this, FontManager.getJersey25(getContext()));
        applyPalette(DeviceThemes.get(DeviceThemes.DEFAULT_ID));
    }

    private LinearLayout charRow(String chars) {
        LinearLayout row = row();
        for (int i = 0; i < chars.length(); i++) row.addView(charKey(chars.charAt(i), 1f));
        return row;
    }

    private TextView charKey(final char c, float weight) {
        return key(String.valueOf(c).toUpperCase(), weight, () -> {
            if (listener != null) listener.onChar(c);
        });
    }

    private TextView emptyKey(float weight) {
        TextView key = key(null, weight, () -> { });
        key.setOnClickListener(null);
        key.setClickable(false);
        return key;
    }

    private LinearLayout row() {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(HORIZONTAL);
        LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = gap;
        row.setLayoutParams(lp);
        return row;
    }

    private TextView key(String label, float weight, Runnable action) {
        TextView key = new TextView(getContext());
        LayoutParams lp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, weight);
        lp.rightMargin = gap;
        key.setLayoutParams(lp);
        key.setGravity(Gravity.CENTER);
        key.setSingleLine(true);
        key.setTextSize(16);
        key.setMinHeight(dp(36));
        key.setPadding(0, dp(6), 0, dp(6));
        key.setClickable(true);
        key.setFocusable(false);
        if (label != null) key.setText(label);
        key.setOnClickListener(Haptics.onClick(v -> action.run()));
        keys.add(key);
        return key;
    }

    public void applyPalette(DeviceThemes.Palette p) {
        for (TextView key : keys) {
            key.setTextColor(p.keyText);
            key.setBackground(keyBackground(p));
        }
        dpad.applyPalette(p, pressedColor(p));
    }

    private static int pressedColor(DeviceThemes.Palette p) {
        return blend(p.keyBg, Color.WHITE, 0.30f);
    }

    private Drawable keyBackground(DeviceThemes.Palette p) {
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_pressed}, box(pressedColor(p)));
        states.addState(new int[]{}, box(p.keyBg));
        return states;
    }

    private GradientDrawable box(int fill) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(fill);
        d.setStroke(4, DeviceThemes.KEY_BORDER);
        return d;
    }

    private static int blend(int from, int to, float amount) {
        int r = Math.round(Color.red(from) + (Color.red(to) - Color.red(from)) * amount);
        int g = Math.round(Color.green(from) + (Color.green(to) - Color.green(from)) * amount);
        int b = Math.round(Color.blue(from) + (Color.blue(to) - Color.blue(from)) * amount);
        return Color.rgb(r, g, b);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
