package com.rama.quetzal_zero.widgets;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

import com.rama.quetzal_zero.objects.DeviceThemes;

/**
 * One key split into four tap zones (up / down / left / right) by its diagonals, like the
 * navigation pad of an old phone. Drawn with a 1px white border like every other key.
 */
public class DPad extends View {
    public interface OnDirection {
        /** @param direction one of {@link Keyboard#UP}, {@link Keyboard#DOWN}, {@link Keyboard#LEFT}, {@link Keyboard#RIGHT} */
        void onDirection(int direction);
    }

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arrow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private int keyBg = Color.BLACK;
    private int pressedBg = Color.DKGRAY;
    private int pressedZone = 0; // 0 = none
    private OnDirection listener;
    private float radius = 0f;
    private final Path clip = new Path();
    private final RectF rect = new RectF();

    public DPad(Context context) {
        super(context);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(10f);
        stroke.setColor(DeviceThemes.KEY_BORDER);
        fill.setStyle(Paint.Style.FILL);
        arrow.setStyle(Paint.Style.FILL);
        setClickable(true);
    }

    public void setCornerRadius(float radiusPx) {
        radius = radiusPx;
        invalidate();
    }

    public void setOnDirection(OnDirection listener) {
        this.listener = listener;
    }

    public void applyPalette(DeviceThemes.Palette p, int pressedColor) {
        keyBg = p.keyBg;
        pressedBg = pressedColor;
        arrow.setColor(p.keyText);
        invalidate();
    }

    private int zoneAt(float x, float y) {
        float dx = (x - getWidth() / 2f) / getWidth();
        float dy = (y - getHeight() / 2f) / getHeight();
        if (Math.abs(dx) > Math.abs(dy)) return dx < 0 ? Keyboard.LEFT : Keyboard.RIGHT;
        return dy < 0 ? Keyboard.UP : Keyboard.DOWN;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                pressedZone = zoneAt(e.getX(), e.getY());
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                invalidate();
                if (listener != null) listener.onDirection(pressedZone);
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                pressedZone = 0;
                invalidate();
                return true;
            default:
                return true;
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        if (radius > 0) {
            rect.set(0, 0, w, h);
            clip.reset();
            clip.addRoundRect(rect, radius, radius, Path.Direction.CW);
            c.save();
            c.clipPath(clip);
        }
        fill.setColor(keyBg);
        c.drawRect(0, 0, w, h, fill);

        if (pressedZone != 0) {
            fill.setColor(pressedBg);
            path.reset();
            float cx = w / 2f, cy = h / 2f;
            switch (pressedZone) {
                case Keyboard.UP:    path.moveTo(0, 0); path.lineTo(w, 0); break;
                case Keyboard.DOWN:  path.moveTo(0, h); path.lineTo(w, h); break;
                case Keyboard.LEFT:  path.moveTo(0, 0); path.lineTo(0, h); break;
                default:             path.moveTo(w, 0); path.lineTo(w, h); break;
            }
            path.lineTo(cx, cy);
            path.close();
            c.drawPath(path, fill);
        }

        // Chevrons (filled triangles) near each edge.
        float a = Math.min(w, h) * 0.12f;
        float cx = w / 2f, cy = h / 2f, offY = h * 0.30f, offX = w * 0.30f;
        triangle(c, cx, cy - offY - a, cx - a, cy - offY + a, cx + a, cy - offY + a);
        triangle(c, cx, cy + offY + a, cx - a, cy + offY - a, cx + a, cy + offY - a);
        triangle(c, cx - offX - a, cy, cx - offX + a, cy - a, cx - offX + a, cy + a);
        triangle(c, cx + offX + a, cy, cx + offX - a, cy - a, cx + offX - a, cy + a);

        if (radius > 0) c.restore();
        if (radius > 0) {
            rect.set(0.5f, 0.5f, w - 0.5f, h - 0.5f);
            c.drawRoundRect(rect, radius, radius, stroke);
        } else {
            c.drawRect(0.5f, 0.5f, w - 0.5f, h - 0.5f, stroke);
        }
    }

    private void triangle(Canvas c, float x1, float y1, float x2, float y2, float x3, float y3) {
        path.reset();
        path.moveTo(x1, y1);
        path.lineTo(x2, y2);
        path.lineTo(x3, y3);
        path.close();
        c.drawPath(path, arrow);
    }
}
