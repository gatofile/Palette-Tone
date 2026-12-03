package com.palettone.app;

import android.app.Activity;
import android.app.WallpaperInfo;
import android.app.WallpaperManager;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.IOException;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity {
    private static final int PICK_PHOTO = 1;
    private static final int PREVIEW_WALLPAPER = 2;
    private static final int BACKGROUND = 0xff11121a;
    private static final int CARD = 0xff1e202b;
    private static final int BORDER = 0xff3b3e50;
    private static final int PRIMARY = 0xfff2effa;
    private static final int SECONDARY = 0xffbcb9cb;
    private static final int LAVENDER = 0xffd0b9ff;
    private static final float[] PRESET_HUES = {0, 24, 50, 88, 140, 171, 207, 240, 285, 0};
    private static final float[] PRESET_LIGHTNESS = {
            .10f, .18f, .26f, .34f, .43f, .51f, .61f, .71f, .81f, .92f
    };
    private static final String[] PRESET_NAMES = {"Red", "Orange", "Gold", "Lime", "Green",
            "Teal", "Blue", "Indigo", "Violet", "Gray"};
    private static final int[] PRESETS = createPresets();
    private static final int[] SYSTEM_COLORS = {android.R.color.system_accent1_500,
            android.R.color.system_accent2_500, android.R.color.system_accent3_500,
            android.R.color.system_neutral1_500, android.R.color.system_neutral2_500};
    private static final ExecutorService IMPORTS = Executors.newSingleThreadExecutor();

    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable refresh = this::refreshSystemPalette;
    private final View[] presetViews = new View[PRESETS.length];
    private final View[] systemViews = new View[SYSTEM_COLORS.length];
    private SharedPreferences settings;
    private LinearLayout body;
    private ImageView image;
    private TextView photoName;
    private Button pick;
    private Button apply;
    private RgbPicker rgbPicker;
    private LinearLayout presetGrid;
    private Button presetsButton;
    private int selectedPreset = -1;
    private TextView status;
    private String previewPhoto;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        settings = WallpaperPhoto.settings(this);
        setContentView(buildScreen());
        updatePhoto();
        refreshSystemPalette();
        if (state != null) {
            status.setText(state.getCharSequence("status", ""));
            showPresets(state.getBoolean("presets_open"));
        }
    }

    @Override public void onSaveInstanceState(Bundle state) {
        state.putCharSequence("status", status.getText());
        state.putBoolean("presets_open", presetGrid.getVisibility() == View.VISIBLE);
        super.onSaveInstanceState(state);
    }

    @Override public void onResume() {
        super.onResume();
        updatePhoto();
        scheduleRefresh();
    }

    @Override public void onPause() {
        main.removeCallbacks(refresh);
        super.onPause();
    }

    @Override public void onConfigurationChanged(Configuration configuration) {
        super.onConfigurationChanged(configuration);
        refreshSystemPalette();
    }

    private ScrollView buildScreen() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BACKGROUND);
        LinearLayout wrapper = new LinearLayout(this);
        wrapper.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        scroll.addView(wrapper);
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(22), dp(24), dp(22), dp(25));
        body.setFocusableInTouchMode(true);
        wrapper.addView(body, new LinearLayout.LayoutParams(
                Math.min(getResources().getDisplayMetrics().widthPixels, dp(520)), -2));

        body.addView(text("Palette Tone", 33, PRIMARY, true));
        add(body, text("Pick a Material You accent for your wallpaper.", 15, SECONDARY, false), 3);

        LinearLayout photoCard = card();
        LinearLayout photoRow = new LinearLayout(this);
        photoRow.setGravity(Gravity.CENTER_VERTICAL);
        photoCard.addView(photoRow);
        image = new ImageView(this);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        image.setBackground(shape(BACKGROUND, 13));
        image.setClipToOutline(true);
        image.setContentDescription("Wallpaper preview");
        photoRow.addView(image, new LinearLayout.LayoutParams(dp(77), dp(156)));
        LinearLayout photoCopy = new LinearLayout(this);
        photoCopy.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams photoCopyParams = new LinearLayout.LayoutParams(0, -2, 1);
        photoCopyParams.setMarginStart(dp(15));
        photoRow.addView(photoCopy, photoCopyParams);
        photoName = text("", 19, PRIMARY, true);
        photoCopy.addView(photoName);
        add(photoCopy, text("Displayed as a still live wallpaper.", 13, SECONDARY, false), 5);
        pick = button("Choose another photo", false, v -> choosePhoto());
        add(photoCopy, pick, 10);
        add(body, photoCard, 18);

        LinearLayout colorCard = card();
        colorCard.addView(text("Accent color", 20, PRIMARY, true));
        int initialColor = settings.getInt(WallpaperPhoto.DRAFT_COLOR, WallpaperPhoto.DEFAULT_COLOR);
        rgbPicker = new RgbPicker(this, initialColor, this::onColorSelected);
        add(colorCard, rgbPicker, 4);
        add(body, colorCard, 12);

        apply = button("Apply wallpaper", true, v -> applyWallpaper());
        add(body, apply, 14);
        status = text("", 13, SECONDARY, false);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        add(body, status, 5);

        LinearLayout presets = card();
        presetsButton = button("Show 100 presets", false,
                v -> showPresets(presetGrid.getVisibility() != View.VISIBLE));
        presets.addView(presetsButton, new LinearLayout.LayoutParams(-1, -2));
        presetGrid = buildPresetGrid();
        add(presets, presetGrid, 8);
        showPresets(false);
        add(body, presets, 10);

        LinearLayout system = card();
        system.addView(text("Android’s current palette", 17, PRIMARY, true));
        LinearLayout reported = new LinearLayout(this);
        for (int i = 0; i < systemViews.length; i++) {
            systemViews[i] = new View(this);
            LinearLayout.LayoutParams sample = new LinearLayout.LayoutParams(0, dp(24), 1);
            sample.setMarginEnd(i == systemViews.length - 1 ? 0 : dp(5));
            reported.addView(systemViews[i], sample);
        }
        add(system, reported, 9);
        add(system, text("HyperOS decides which apps use these colors.", 12, SECONDARY, false), 7);
        add(body, system, 11);

        highlightPreset(initialColor);
        body.requestFocus();
        return scroll;
    }

    private LinearLayout buildPresetGrid() {
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.addView(text("Dark to light", 13, SECONDARY, false));
        int columns = PRESET_HUES.length;
        for (int first = 0; first < PRESETS.length; first += columns) {
            LinearLayout row = new LinearLayout(this);
            for (int column = 0; column < columns; column++) {
                int index = first + column;
                int color = PRESETS[index];
                View swatch = new View(this);
                swatch.setContentDescription(PRESET_NAMES[column] + " preset, RGB " + formatRgb(color));
                swatch.setFocusable(true);
                swatch.setOnClickListener(v -> {
                    body.requestFocus();
                    hideKeyboard();
                    rgbPicker.selectPreset(color);
                });
                GradientDrawable fill = shape(color, 6);
                fill.setStroke(dp(1), BORDER);
                GradientDrawable selected = shape(color, 6);
                selected.setStroke(dp(2), Color.WHITE);
                StateListDrawable background = new StateListDrawable();
                background.addState(new int[] {android.R.attr.state_selected}, selected);
                background.addState(new int[0], fill);
                swatch.setBackground(new RippleDrawable(
                        ColorStateList.valueOf(0x55ffffff), background, null));
                presetViews[index] = swatch;
                LinearLayout.LayoutParams cell = new LinearLayout.LayoutParams(0, dp(36), 1);
                cell.setMarginEnd(column == columns - 1 ? 0 : dp(3));
                row.addView(swatch, cell);
            }
            add(grid, row, 4);
        }
        return grid;
    }

    private void showPresets(boolean show) {
        presetGrid.setVisibility(show ? View.VISIBLE : View.GONE);
        presetsButton.setText(show ? "Hide presets" : "Show 100 presets");
    }

    private void onColorSelected(int color) {
        highlightPreset(color);
        if (settings.getInt(WallpaperPhoto.DRAFT_COLOR, WallpaperPhoto.DEFAULT_COLOR) != color) {
            settings.edit().putInt(WallpaperPhoto.DRAFT_COLOR, color).apply();
        }
    }

    private void highlightPreset(int color) {
        if (selectedPreset >= 0) {
            presetViews[selectedPreset].setSelected(false);
            selectedPreset = -1;
        }
        for (int i = 0; i < PRESETS.length; i++) {
            if (PRESETS[i] == color) {
                selectedPreset = i;
                presetViews[i].setSelected(true);
                return;
            }
        }
    }

    private static int[] createPresets() {
        int[] colors = new int[PRESET_LIGHTNESS.length * PRESET_HUES.length];
        int index = 0;
        for (float lightness : PRESET_LIGHTNESS) {
            for (int column = 0; column < PRESET_HUES.length; column++) {
                float saturation = column == PRESET_HUES.length - 1 ? 0 : .69f;
                float value = lightness + saturation * Math.min(lightness, 1 - lightness);
                float hue = PRESET_HUES[column];
                colors[index++] = Color.HSVToColor(new float[] {hue, 2 * (1 - lightness / value), value});
            }
        }
        return colors;
    }

    private void updatePhoto() {
        String name = settings.getString(WallpaperPhoto.DRAFT_PHOTO, WallpaperPhoto.ASTRONAUT);
        if (Objects.equals(previewPhoto, name)) {
            return;
        }
        Bitmap preview = WallpaperPhoto.load(this, name, 4);
        image.setImageBitmap(preview);
        previewPhoto = name;
        photoName.setText(WallpaperPhoto.ASTRONAUT.equals(name)
                ? "Astronaut" : "Your photo");
    }

    private void choosePhoto() {
        Intent picker = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        picker.addCategory(Intent.CATEGORY_OPENABLE);
        picker.setType("image/*");
        try {
            startActivityForResult(picker, PICK_PHOTO);
        } catch (ActivityNotFoundException error) {
            status.setText("This phone couldn’t open the photo picker.");
        }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PREVIEW_WALLPAPER) {
            scheduleRefresh();
            if (resultCode == RESULT_OK || isOurWallpaper()) {
                status.setText("Wallpaper set. Go to the home screen and reopen an app to check its colors.");
            }
            return;
        }
        if (requestCode == PICK_PHOTO && resultCode == RESULT_OK && data != null
                && data.getData() != null) {
            importPhoto(data.getData());
        }
    }

    private void importPhoto(Uri uri) {
        pick.setEnabled(false);
        apply.setEnabled(false);
        status.setText("Opening photo…");
        Context context = getApplicationContext();
        IMPORTS.execute(() -> {
            boolean success;
            try {
                WallpaperPhoto.importPhoto(context, uri);
                success = true;
            } catch (IOException | RuntimeException error) {
                success = false;
            }
            boolean saved = success;
            runOnUiThread(() -> {
                if (isDestroyed() || isFinishing()) {
                    return;
                }
                pick.setEnabled(true);
                apply.setEnabled(true);
                updatePhoto();
                status.setText(saved ? "" : "Couldn’t open that photo. Try a different image.");
            });
        });
    }

    private void applyWallpaper() {
        Integer color = rgbPicker.selectedColor();
        if (color == null) {
            return;
        }
        body.requestFocus();
        hideKeyboard();
        if (!WallpaperManager.getInstance(this).isWallpaperSupported()) {
            status.setText("This phone doesn’t support changing wallpapers here.");
            return;
        }
        boolean active = isOurWallpaper();
        if (!WallpaperPhoto.publish(this, color)) {
            status.setText("Couldn’t save the wallpaper. Choose the photo again.");
            return;
        }
        if (active) {
            status.setText("Accent sent to Android. Go home to let the palette refresh.");
            scheduleRefresh();
            return;
        }
        Intent preview = new Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
                .putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                        new ComponentName(this, PhotoWallpaperService.class));
        try {
            startActivityForResult(preview, PREVIEW_WALLPAPER);
            status.setText("Confirm Set wallpaper in the system preview.");
        } catch (ActivityNotFoundException | SecurityException error) {
            try {
                startActivityForResult(new Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER),
                        PREVIEW_WALLPAPER);
                status.setText("Choose Palette Tone in the live wallpaper list.");
            } catch (ActivityNotFoundException | SecurityException missing) {
                status.setText("Open the phone’s live wallpaper picker and choose Palette Tone.");
            }
        }
    }

    private boolean isOurWallpaper() {
        try {
            WallpaperInfo info = WallpaperManager.getInstance(this).getWallpaperInfo();
            return info != null && getPackageName().equals(info.getPackageName())
                    && PhotoWallpaperService.class.getName().equals(info.getServiceName());
        } catch (SecurityException error) {
            return false;
        }
    }

    private void scheduleRefresh() {
        main.removeCallbacks(refresh);
        refreshSystemPalette();
        main.postDelayed(refresh, 800);
        main.postDelayed(refresh, 3000);
    }

    private void refreshSystemPalette() {
        for (int i = 0; i < SYSTEM_COLORS.length; i++) {
            int color = getColor(SYSTEM_COLORS[i]);
            systemViews[i].setBackground(shape(color, 6));
            systemViews[i].setContentDescription("RGB " + formatRgb(color));
        }
    }

    private void hideKeyboard() {
        InputMethodManager keyboard = getSystemService(InputMethodManager.class);
        keyboard.hideSoftInputFromWindow(body.getWindowToken(), 0);
    }

    private LinearLayout card() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(shape(CARD, 20));
        card.setPadding(dp(14), dp(13), dp(14), dp(13));
        return card;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setTypeface(Typeface.create(bold ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        return view;
    }

    private Button button(String title, boolean prominent, View.OnClickListener listener) {
        Button button = new Button(this);
        button.setAllCaps(false);
        button.setText(title);
        button.setTextSize(prominent ? 16 : 13);
        button.setTextColor(prominent ? 0xff231b34 : PRIMARY);
        button.setMinHeight(dp(48));
        button.setMinimumHeight(dp(48));
        button.setPadding(dp(12), dp(5), dp(12), dp(5));
        button.setStateListAnimator(null);
        GradientDrawable surface = shape(prominent ? LAVENDER : CARD, 14);
        if (!prominent) {
            surface.setStroke(dp(1), BORDER);
        }
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(0x30000000), surface, null));
        button.setOnClickListener(listener);
        return button;
    }

    private void add(LinearLayout parent, View child, int marginTop) {
        LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(-1, -2);
        layout.topMargin = dp(marginTop);
        parent.addView(child, layout);
    }

    private GradientDrawable shape(int color, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        return drawable;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static String formatRgb(int color) {
        return String.format(Locale.ROOT, "%d, %d, %d",
                Color.red(color), Color.green(color), Color.blue(color));
    }
}
