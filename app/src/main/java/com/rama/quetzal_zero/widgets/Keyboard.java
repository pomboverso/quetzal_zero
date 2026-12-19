package com.rama.quetzal_zero.widgets;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.SpannableString;
import android.text.style.RelativeSizeSpan;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.rama.quetzal_zero.R;
import com.rama.quetzal_zero.helpers.Haptics;
import com.rama.quetzal_zero.managers.FontManager;
import com.rama.quetzal_zero.objects.DeviceThemes;

import java.util.ArrayList;
import java.util.List;

/**
 * The phone keypad. It holds several layouts and shows one at a time (more are coming):
 * <ul>
 *   <li>{@link #LAYOUT_QWERTY}: soft keys + pad, digits, letters, DEL / ENTER, spacebar. The two
 *   keys next to the spacebar switch to the numpad. Square keys.</li>
 *   <li>{@link #LAYOUT_NUMPAD}: the soft keys with CALL / END below them and the pad between them,
 *   then a T9 grid (1-9, * 0 #) and one large key that switches back. Rounded keys.</li>
 *   <li>{@link #LAYOUT_ROLLER}: the two soft keys and a click-wheel ring.</li>
 * </ul>
 * Layouts are generated here (unique keys, one source of truth). Gaps come from
 * {@code space_between_keys}.
 */
public class Keyboard extends LinearLayout {
    public static final int UP = 1;
    public static final int DOWN = 2;
    public static final int LEFT = 3;
    public static final int RIGHT = 4;

    public static final int LAYOUT_QWERTY = 0;
    public static final int LAYOUT_NUMPAD = 1;
    /** The circular roller (click-wheel style navigation). */
    public static final int LAYOUT_ROLLER = 2;
    public static final int LAYOUT_COUNT = 3;

    private static final String[] T9_LETTERS = {"+", "", "ABC", "DEF", "GHI", "JKL", "MNO", "PQRS", "TUV", "WXYZ"};

    public interface Listener {
        /** A character key of the QWERTY layout. */
        void onChar(char c);

        void onDelete();

        /** Long press on delete: clear everything. */
        void onClear();

        void onSpace();

        void onEnter();

        /** Left soft key (label at the bottom left of the screen). */
        void onOptionA();

        /** Right soft key. */
        void onOptionB();

        /** @param direction {@link #UP}, {@link #DOWN}, {@link #LEFT} or {@link #RIGHT} */
        void onArrow(int direction);

        /** A numpad key: 0-9, '*', '#', or '+' (long press on 0). */
        void onDialKey(char c);

        void onCall();

        void onEndCall();

        /** The roller's play / pause label. */
        void onPlayPause();
    }

    private final List<TextView> squareKeys = new ArrayList<>();
    private final List<TextView> roundKeys = new ArrayList<>();
    private List<TextView> currentKeys = squareKeys;
    private final LinearLayout[] layouts = new LinearLayout[LAYOUT_COUNT];
    private DPad qwertyPad;
    private DPad numPad;
    private Roller roller;
    private int gap;
    private int current = LAYOUT_QWERTY;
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

    public int getLayoutIndex() {
        return current;
    }

    public void showLayout(int layout) {
        current = layout;
        for (int i = 0; i < layouts.length; i++) {
            layouts[i].setVisibility(i == layout ? View.VISIBLE : View.GONE);
        }
    }

    /** Next layout in the list (long press on the LCD). */
    public void toggleLayout() {
        showLayout((current + 1) % LAYOUT_COUNT);
    }

    private void build() {
        currentKeys = squareKeys;
        layouts[LAYOUT_QWERTY] = buildQwerty();
        currentKeys = roundKeys;
        layouts[LAYOUT_NUMPAD] = buildNumpad();
        currentKeys = squareKeys;
        layouts[LAYOUT_ROLLER] = buildRoller();
        for (LinearLayout layout : layouts) addView(layout);
        FontManager.apply(this, FontManager.getJersey25(getContext()));
        showLayout(LAYOUT_QWERTY);
        applyPalette(DeviceThemes.get(DeviceThemes.DEFAULT_ID));
    }

    // ---- QWERTY --------------------------------------------------------------------------

    private LinearLayout buildQwerty() {
        LinearLayout layout = container();

        LinearLayout top = row();
        TextView optionA = key(getContext().getString(R.string.key_soft_placeholder), 1.5f, () -> {
            if (listener != null) listener.onOptionA();
        });
        optionA.getLayoutParams().height = LayoutParams.MATCH_PARENT;
        top.addView(optionA);
        qwertyPad = pad(2f, 72);
        top.addView(qwertyPad);
        TextView optionB = key(getContext().getString(R.string.key_soft_placeholder), 1.5f, () -> {
            if (listener != null) listener.onOptionB();
        });
        optionB.getLayoutParams().height = LayoutParams.MATCH_PARENT;
        top.addView(optionB);
        layout.addView(top);

        layout.addView(charRow("1234567890"));
        layout.addView(charRow("qwertyuiop"));

        LinearLayout home = charRow("asdfghjkl");
        TextView delete = key(getContext().getString(R.string.key_delete), 1f, () -> {
            if (listener != null) listener.onDelete();
        });
        delete.setOnLongClickListener(Haptics.onLongClick(v -> {
            if (listener != null) listener.onClear();
            return true;
        }));
        home.addView(delete);
        layout.addView(home);

        LinearLayout bottomLetters = charRow("zxcvbnm");
        bottomLetters.addView(charKey('.', 1f));
        bottomLetters.addView(charKey(',', 1f));
        bottomLetters.addView(key(getContext().getString(R.string.key_enter), 1f, () -> {
            if (listener != null) listener.onEnter();
        }));
        layout.addView(bottomLetters);

        // Last row: the spacebar. (The layout is changed with a long press on the LCD or in Settings.)
        LinearLayout last = row();
        last.addView(key(getContext().getString(R.string.key_space), 1f, () -> {
            if (listener != null) listener.onSpace();
        }));
        layout.addView(last);

        finish(layout);
        return layout;
    }

    // ---- roller / none ---------------------------------------------------------------------

    private LinearLayout buildRoller() {
        LinearLayout layout = container();
        LinearLayout top = row();
        top.addView(key(getContext().getString(R.string.key_soft_placeholder), 1f, () -> {
            if (listener != null) listener.onOptionA();
        }));
        top.addView(key(getContext().getString(R.string.key_soft_placeholder), 1f, () -> {
            if (listener != null) listener.onOptionB();
        }));
        layout.addView(top);

        roller = new Roller(getContext());
        roller.setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        roller.setListener(new Roller.Listener() {
            @Override
            public void onStep(int direction) {
                if (listener != null) listener.onArrow(direction);
            }

            @Override
            public void onCenter() {
                if (listener != null) listener.onEnter();
            }

            @Override
            public void onZone(int zone) {
                if (listener == null) return;
                if (zone == UP) listener.onOptionA();
                else if (zone == DOWN) listener.onPlayPause();
                else listener.onArrow(zone);
            }
        });
        layout.addView(roller);
        finish(layout);
        return layout;
    }

    // ---- numpad --------------------------------------------------------------------------

    private LinearLayout buildNumpad() {
        LinearLayout layout = container();

        // Soft keys on top, CALL / END right below them, the pad in the middle spanning both.
        LinearLayout top = row();
        top.addView(column(
                key(getContext().getString(R.string.key_soft_placeholder), 0, () -> {
                    if (listener != null) listener.onOptionA();
                }),
                iconKey(R.drawable.px_call, 30, () -> {
                    if (listener != null) listener.onCall();
                })));
        numPad = pad(1f, 0);
        numPad.setCornerRadius(dp(10));
        numPad.setStyle(DPad.STYLE_LINES);
        numPad.setBorderWidth(10f); // same as the keys
        ((LayoutParams) numPad.getLayoutParams()).height = LayoutParams.MATCH_PARENT;
        top.addView(numPad);
        top.addView(column(
                key(getContext().getString(R.string.key_soft_placeholder), 0, () -> {
                    if (listener != null) listener.onOptionB();
                }),
                iconKey(R.drawable.px_hangup, 36, () -> {
                    if (listener != null) listener.onEndCall();
                })));
        layout.addView(top);

        layout.addView(dialRow("123"));
        layout.addView(dialRow("456"));
        layout.addView(dialRow("789"));
        LinearLayout last = row();
        last.addView(starHashKey('*'));
        TextView zero = dialKey('0');
        zero.setOnLongClickListener(Haptics.onLongClick(v -> {
            if (listener != null) listener.onDialKey('+');
            return true;
        }));
        last.addView(zero);
        last.addView(starHashKey('#'));
        layout.addView(last);

        finish(layout);
        return layout;
    }

    private LinearLayout dialRow(String digits) {
        LinearLayout row = row();
        for (int i = 0; i < digits.length(); i++) row.addView(dialKey(digits.charAt(i)));
        return row;
    }

    private TextView starHashKey(final char c) {
        return key(String.valueOf(c), 1f, () -> {
            if (listener != null) listener.onDialKey(c);
        });
    }

    /** "2 ABC": the digit at normal size, its letters smaller. */
    private TextView dialKey(final char digit) {
        TextView key = key(String.valueOf(digit), 1f, () -> {
            if (listener != null) listener.onDialKey(digit);
        });
        String letters = T9_LETTERS[digit - '0'];
        if (!letters.isEmpty()) {
            SpannableString label = new SpannableString(digit + " " + letters);
            label.setSpan(new RelativeSizeSpan(0.6f), 2, label.length(), 0);
            key.setText(label);
        }
        return key;
    }

    /** Two keys stacked: the left / right column next to the pad. */
    private LinearLayout column(View upper, View lower) {
        LinearLayout column = new LinearLayout(getContext());
        column.setOrientation(VERTICAL);
        LayoutParams lp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        lp.rightMargin = gap;
        column.setLayoutParams(lp);
        LayoutParams upperLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        upperLp.bottomMargin = gap;
        upper.setLayoutParams(upperLp);
        lower.setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        column.addView(upper);
        column.addView(lower);
        return column;
    }

    // ---- building blocks -----------------------------------------------------------------

    private DPad pad(float weight, int heightDp) {
        DPad pad = new DPad(getContext());
        LayoutParams lp = new LayoutParams(0, heightDp > 0 ? dp(heightDp) : LayoutParams.WRAP_CONTENT, weight);
        lp.rightMargin = gap;
        pad.setLayoutParams(lp);
        pad.setOnDirection(direction -> {
            if (listener != null) listener.onArrow(direction);
        });
        return pad;
    }

    private LinearLayout container() {
        LinearLayout layout = new LinearLayout(getContext());
        layout.setOrientation(VERTICAL);
        layout.setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        return layout;
    }

    /** No trailing gap after the last row, nor after the last key of each row. */
    private void finish(LinearLayout layout) {
        ((LayoutParams) layout.getChildAt(layout.getChildCount() - 1).getLayoutParams()).bottomMargin = 0;
        for (int r = 0; r < layout.getChildCount(); r++) {
            if (!(layout.getChildAt(r) instanceof LinearLayout)) continue; // the roller is no row
            LinearLayout row = (LinearLayout) layout.getChildAt(r);
            ((LayoutParams) row.getChildAt(row.getChildCount() - 1).getLayoutParams()).rightMargin = 0;
        }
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

    private LinearLayout row() {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(HORIZONTAL);
        LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = gap;
        row.setLayoutParams(lp);
        return row;
    }

    /**
     * A key showing a (coloured) pixel icon instead of a label. The icon is a separate view centred
     * over the key, so it is exactly in the middle whatever its shape. {@code widthDp}: icon width.
     */
    private View iconKey(int drawableRes, int widthDp, Runnable action) {
        float weight = 1f;
        TextView key = key(null, 0, action);
        key.setLayoutParams(new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        Drawable icon = getResources().getDrawable(drawableRes).mutate();
        int w = dp(widthDp);
        float ratio = icon.getIntrinsicWidth() > 0 ? icon.getIntrinsicHeight() / (float) icon.getIntrinsicWidth() : 1f;
        ImageView image = new ImageView(getContext());
        image.setImageDrawable(icon);
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        image.setClickable(false);
        FrameLayout.LayoutParams imageLp = new FrameLayout.LayoutParams(w, Math.round(w * ratio), Gravity.CENTER);
        image.setLayoutParams(imageLp);

        FrameLayout frame = new FrameLayout(getContext());
        LayoutParams frameLp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, weight);
        frameLp.rightMargin = gap;
        frame.setLayoutParams(frameLp);
        frame.addView(key);
        frame.addView(image);
        return frame;
    }

    private TextView key(String label, float weight, Runnable action) {
        TextView key = new TextView(getContext());
        boolean round = currentKeys == roundKeys;
        LayoutParams lp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, weight);
        lp.rightMargin = gap;
        key.setLayoutParams(lp);
        key.setGravity(Gravity.CENTER);
        key.setSingleLine(true);
        key.setTextSize(round ? 22 : 16);
        // Numpad keys are taller than the keyboard ones.
        key.setMinHeight(dp(round ? 52 : 36));
        key.setPadding(0, dp(round ? 10 : 6), 0, dp(round ? 10 : 6));
        key.setClickable(true);
        key.setFocusable(false);
        if (label != null) key.setText(label);
        key.setOnClickListener(Haptics.onClick(v -> action.run()));
        currentKeys.add(key);
        return key;
    }

    // ---- theme ---------------------------------------------------------------------------

    public void applyPalette(DeviceThemes.Palette p) {
        for (TextView key : squareKeys) {
            key.setTextColor(p.keyText);
            key.setBackground(keyBackground(p, 0));
        }
        for (TextView key : roundKeys) {
            key.setTextColor(p.keyText);
            key.setBackground(keyBackground(p, dp(10)));
        }
        qwertyPad.applyPalette(p, pressedColor(p));
        roller.applyPalette(p, pressedColor(p));
        numPad.applyPalette(p, pressedColor(p));
    }

    private static int pressedColor(DeviceThemes.Palette p) {
        return blend(p.keyBg, Color.WHITE, 0.30f);
    }

    private Drawable keyBackground(DeviceThemes.Palette p, int radius) {
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_pressed}, box(pressedColor(p), radius));
        states.addState(new int[]{}, box(p.keyBg, radius));
        return states;
    }

    private GradientDrawable box(int fill, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(fill);
        d.setStroke(10, DeviceThemes.KEY_BORDER);
        if (radius > 0) d.setCornerRadius(radius);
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
