package com.palettone.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.MotionEvent;
import android.view.View;

final class ColorSquare extends View {
    private static final int[] RAINBOW = {Color.RED, Color.YELLOW, Color.GREEN, Color.CYAN,
            Color.BLUE, Color.MAGENTA, Color.RED};

    interface Selection {
        void select(float x, float y);
    }

    private final boolean hueStrip;
    private final Selection selection;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF area = new RectF();
    private final float density;
    private Shader horizontalGradient;
    private Shader shadeGradient;
    private float[] hsv;

    ColorSquare(Context context, boolean hueStrip, float[] hsv, Selection selection) {
        super(context);
        this.hueStrip = hueStrip;
        this.hsv = hsv;
        this.selection = selection;
        density = getResources().getDisplayMetrics().density;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void updateHue() {
        if (!hueStrip && area.width() > 0) {
            int hue = Color.HSVToColor(new float[] {hsv[0], 1, 1});
            horizontalGradient = new LinearGradient(area.left, 0, area.right, 0,
                    Color.WHITE, hue, Shader.TileMode.CLAMP);
        }
        invalidate();
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        setMeasuredDimension(width, hueStrip ? Math.round(44 * density) : width);
    }

    @Override protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        float inset = 11 * density;
        area.set(inset, hueStrip ? 10 * density : inset,
                width - inset, height - (hueStrip ? 10 * density : inset));
        if (area.width() <= 0 || area.height() <= 0) {
            return;
        }
        if (hueStrip) {
            horizontalGradient = new LinearGradient(area.left, 0, area.right, 0,
                    RAINBOW, null, Shader.TileMode.CLAMP);
        } else {
            shadeGradient = new LinearGradient(0, area.top, 0, area.bottom,
                    Color.TRANSPARENT, Color.BLACK, Shader.TileMode.CLAMP);
            updateHue();
        }
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (horizontalGradient == null) {
            return;
        }
        float radius = 8 * density;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.WHITE);
        paint.setShader(horizontalGradient);
        canvas.drawRoundRect(area, radius, radius, paint);
        if (!hueStrip) {
            paint.setShader(shadeGradient);
            canvas.drawRoundRect(area, radius, radius, paint);
        }
        paint.setShader(null);

        float x = area.left + area.width() * (hueStrip ? hsv[0] / 360f : hsv[1]);
        float y = hueStrip ? area.centerY() : area.top + area.height() * (1f - hsv[2]);
        paint.setColor(hueStrip ? Color.HSVToColor(new float[] {hsv[0], 1, 1})
                : Color.HSVToColor(hsv));
        canvas.drawCircle(x, y, 9.5f * density, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2 * density);
        paint.setColor(Color.BLACK);
        canvas.drawCircle(x, y, 9.5f * density, paint);
        paint.setColor(Color.WHITE);
        canvas.drawCircle(x, y, 7.5f * density, paint);
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                getParent().requestDisallowInterceptTouchEvent(true);
                break;
            case MotionEvent.ACTION_MOVE:
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                getParent().requestDisallowInterceptTouchEvent(false);
                break;
            default:
                return true;
        }
        if (event.getActionMasked() != MotionEvent.ACTION_CANCEL && area.width() > 0
                && area.height() > 0) {
            float x = (event.getX() - area.left) / area.width();
            float y = (event.getY() - area.top) / area.height();
            selection.select(clamp(x), clamp(y));
        }
        return true;
    }

    private static float clamp(float value) {
        return Math.max(0f, Math.min(1f, value));
    }
}
