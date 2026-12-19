package com.rama.quetzal_zero.widgets;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

import com.rama.quetzal_zero.R;
import com.rama.quetzal_zero.managers.FontManager;
import com.rama.quetzal_zero.objects.DeviceThemes;

/**
 * The circular navigation control (like the click wheel of an old music player): drag around the
 * ring to scroll, tap the four labels, tap the centre to select.
 */
public class Roller extends View {
    public interface Listener {
        /** One notch of rotation: {@link Keyboard#UP} (counter-clockwise) or {@link Keyboard#DOWN} (clockwise). */
        void onStep(int direction);

        /** The centre button. */
        void onCenter();

        /** A tap on a label: UP = menu / back, DOWN = play / pause, LEFT = previous, RIGHT = next. */
        void onZone(int zone);
    }

    private static final float STEP_DEGREES = 30f;
    private static final float MOVE_SLOP_DEGREES = 12f;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final String menu, prev, next, play;
    private int keyBg = 0xFF000000;
    private int pressedBg = 0xFF444444;
    private boolean centerPressed;
    private boolean rotating;
    private float lastAngle;
    private float accumulated;
    private float travelled;
    private int downZone;
    private Listener listener;

    public Roller(Context context) {
        super(context);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(6f);
        stroke.setColor(DeviceThemes.KEY_BORDER);
        fill.setStyle(Paint.Style.FILL);
        text.setTextAlign(Paint.Align.CENTER);
        text.setTextSize(16f * getResources().getDisplayMetrics().scaledDensity);
        Typeface face = FontManager.getJersey25(context);
        if (face != null) text.setTypeface(face);
        menu = context.getString(R.string.key_roller_menu);
        prev = context.getString(R.string.key_roller_prev);
        next = context.getString(R.string.key_roller_next);
        play = context.getString(R.string.key_roller_play);
        setClickable(true);
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void applyPalette(DeviceThemes.Palette p, int pressedColor) {
        keyBg = p.keyBg;
        pressedBg = pressedColor;
        text.setColor(p.keyText);
        invalidate();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        int max = Math.round(240 * getResources().getDisplayMetrics().density);
        setMeasuredDimension(width, Math.min(width, max));
    }

    private float cx() {
        return getWidth() / 2f;
    }

    private float cy() {
        return getHeight() / 2f;
    }

    private float outerRadius() {
        return Math.min(getWidth(), getHeight()) / 2f - 3f;
    }

    private float innerRadius() {
        return outerRadius() * 0.38f;
    }

    private float angleOf(float x, float y) {
        return (float) Math.toDegrees(Math.atan2(y - cy(), x - cx()));
    }

    private int zoneAt(float x, float y) {
        float a = angleOf(x, y); // 0 = right, 90 = down, -90 = up
        if (a >= -135 && a < -45) return Keyboard.UP;
        if (a >= -45 && a < 45) return Keyboard.RIGHT;
        if (a >= 45 && a < 135) return Keyboard.DOWN;
        return Keyboard.LEFT;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX(), y = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                float dist = (float) Math.hypot(x - cx(), y - cy());
                if (dist > outerRadius()) return false;
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                if (dist <= innerRadius()) {
                    centerPressed = true;
                    rotating = false;
                } else {
                    centerPressed = false;
                    rotating = true;
                    lastAngle = angleOf(x, y);
                    accumulated = 0f;
                    travelled = 0f;
                    downZone = zoneAt(x, y);
                }
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                if (!rotating) return true;
                float angle = angleOf(x, y);
                float delta = angle - lastAngle;
                while (delta > 180f) delta -= 360f;
                while (delta < -180f) delta += 360f;
                lastAngle = angle;
                accumulated += delta;
                travelled += Math.abs(delta);
                while (accumulated >= STEP_DEGREES) {
                    accumulated -= STEP_DEGREES;
                    step(Keyboard.DOWN);
                }
                while (accumulated <= -STEP_DEGREES) {
                    accumulated += STEP_DEGREES;
                    step(Keyboard.UP);
                }
                return true;
            }
            case MotionEvent.ACTION_UP:
                if (centerPressed) {
                    if (listener != null) listener.onCenter();
                } else if (rotating && travelled < MOVE_SLOP_DEGREES && listener != null) {
                    listener.onZone(downZone);
                }
                centerPressed = false;
                rotating = false;
                invalidate();
                return true;
            case MotionEvent.ACTION_CANCEL:
                centerPressed = false;
                rotating = false;
                invalidate();
                return true;
            default:
                return true;
        }
    }

    private void step(int direction) {
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        if (listener != null) listener.onStep(direction);
    }

    @Override
    protected void onDraw(Canvas c) {
        float cx = cx(), cy = cy(), outer = outerRadius(), inner = innerRadius();
        fill.setColor(keyBg);
        c.drawCircle(cx, cy, outer, fill);
        c.drawCircle(cx, cy, outer - 2f, stroke);

        float labelRadius = (outer + inner) / 2f;
        float baseline = -(text.ascent() + text.descent()) / 2f;
        c.drawText(menu, cx, cy - labelRadius + baseline, text);
        c.drawText(play, cx, cy + labelRadius + baseline, text);
        c.drawText(prev, cx - labelRadius, cy + baseline, text);
        c.drawText(next, cx + labelRadius, cy + baseline, text);

        fill.setColor(centerPressed ? pressedBg : keyBg);
        c.drawCircle(cx, cy, inner, fill);
        c.drawCircle(cx, cy, inner - 2f, stroke);
    }
}
