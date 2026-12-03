package com.palettone.app;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.function.IntConsumer;

final class RgbPicker extends LinearLayout {
    private static final String[] CHANNELS = {"Red", "Green", "Blue"};

    private final float[] hsv = new float[3];
    private final EditText[] channels = new EditText[3];
    private final ColorSquare square;
    private final ColorSquare hueStrip;
    private final View preview;
    private final IntConsumer onSelection;
    private boolean updatingFields;

    RgbPicker(Context context, int initialColor, IntConsumer onSelection) {
        super(context);
        this.onSelection = onSelection;
        setOrientation(VERTICAL);
        Color.colorToHSV(initialColor, hsv);

        LinearLayout gradients = new LinearLayout(context);
        gradients.setOrientation(VERTICAL);
        LinearLayout.LayoutParams gradientLayout = new LinearLayout.LayoutParams(
                Math.min(dp(280), getResources().getDisplayMetrics().widthPixels - dp(72)), -2);
        gradientLayout.gravity = Gravity.CENTER_HORIZONTAL;
        addView(gradients, gradientLayout);

        square = new ColorSquare(context, false, hsv, (x, y) -> {
            hsv[1] = x;
            hsv[2] = 1 - y;
            selectFromPicker(false);
        });
        hueStrip = new ColorSquare(context, true, hsv, (x, y) -> {
            hsv[0] = 359.999f * x;
            selectFromPicker(true);
        });
        gradients.addView(square, new LinearLayout.LayoutParams(-1, -2));
        gradients.addView(hueStrip, new LinearLayout.LayoutParams(-1, dp(44)));

        LinearLayout values = new LinearLayout(context);
        values.setGravity(Gravity.CENTER_VERTICAL);
        preview = new View(context);
        preview.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        values.addView(preview, new LinearLayout.LayoutParams(dp(42), dp(42)));
        for (int i = 0; i < channels.length; i++) {
            LinearLayout column = new LinearLayout(context);
            column.setOrientation(VERTICAL);
            LinearLayout.LayoutParams columnLayout = new LinearLayout.LayoutParams(0, -2, 1);
            columnLayout.setMarginStart(dp(8));
            values.addView(column, columnLayout);

            EditText field = new EditText(context);
            field.setId(View.generateViewId());
            field.setSaveEnabled(false);
            field.setSingleLine(true);
            field.setInputType(InputType.TYPE_CLASS_NUMBER);
            field.setImeOptions(EditorInfo.IME_ACTION_DONE);
            field.setSelectAllOnFocus(true);
            field.setFilters(new InputFilter[] { new InputFilter.LengthFilter(3) });
            field.setTextSize(15);
            field.setTextColor(0xfff2effa);
            field.setTypeface(Typeface.MONOSPACE);
            field.setGravity(Gravity.CENTER);
            channels[i] = field;

            TextView label = new TextView(context);
            label.setText(CHANNELS[i]);
            label.setLabelFor(field.getId());
            label.setTextSize(12);
            label.setTextColor(0xffbcb9cb);
            label.setGravity(Gravity.CENTER);
            column.addView(label, new LinearLayout.LayoutParams(-1, -2));
            column.addView(field, new LinearLayout.LayoutParams(-1, dp(44)));
            field.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count,
                        int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before,
                        int count) {}
                @Override public void afterTextChanged(Editable s) {
                    if (updatingFields) {
                        return;
                    }
                    int value = parseChannel(field);
                    field.setError(value > 255 ? "Use a value from 0 to 255." : null);
                    Integer color = readColor(false);
                    if (color != null) {
                        updateHsv(color);
                        updatePreview(color);
                        onSelection.accept(color);
                    }
                }
            });
        }
        addView(values, new LinearLayout.LayoutParams(-1, -2));
        writeChannels(initialColor);
        updatePreview(initialColor);
    }

    void selectPreset(int color) {
        updateHsv(color);
        writeChannels(color);
        updatePreview(color);
        onSelection.accept(color);
    }

    Integer selectedColor() {
        return readColor(true);
    }

    private void selectFromPicker(boolean hueChanged) {
        if (hueChanged) {
            square.updateHue();
            hueStrip.invalidate();
        } else {
            square.invalidate();
        }
        int color = Color.HSVToColor(hsv);
        writeChannels(color);
        updatePreview(color);
        onSelection.accept(color);
    }

    private void updateHsv(int color) {
        float hue = hsv[0];
        Color.colorToHSV(color, hsv);
        if (hsv[1] == 0) {
            hsv[0] = hue;
        }
        square.updateHue();
        hueStrip.invalidate();
    }

    private void writeChannels(int color) {
        updatingFields = true;
        for (int i = 0; i < channels.length; i++) {
            EditText field = channels[i];
            int value = (color >> (16 - 8 * i)) & 0xff;
            if (parseChannel(field) != value) {
                field.setText(Integer.toString(value));
            }
            field.setError(null);
        }
        updatingFields = false;
    }

    private Integer readColor(boolean explainInvalid) {
        int[] values = new int[channels.length];
        for (int i = 0; i < channels.length; i++) {
            EditText field = channels[i];
            int value = parseChannel(field);
            if (value < 0 || value > 255) {
                if (explainInvalid) {
                    field.requestFocus();
                    field.setError("Use a value from 0 to 255.");
                }
                return null;
            }
            values[i] = value;
        }
        return Color.rgb(values[0], values[1], values[2]);
    }

    private static int parseChannel(EditText field) {
        try {
            return Integer.parseInt(field.getText().toString());
        } catch (NumberFormatException invalid) {
            return -1;
        }
    }

    private void updatePreview(int color) {
        GradientDrawable swatch = new GradientDrawable();
        swatch.setCornerRadius(dp(10));
        swatch.setStroke(dp(1), 0xff6a6878);
        swatch.setColor(color);
        preview.setBackground(swatch);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
