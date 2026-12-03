package com.palettone.app;

import android.app.WallpaperColors;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.service.wallpaper.WallpaperService;
import android.view.SurfaceHolder;

import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class PhotoWallpaperService extends WallpaperService {
    private final ExecutorService photos = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    @Override public Engine onCreateEngine() {
        return new PhotoEngine();
    }

    @Override public void onDestroy() {
        photos.shutdown();
        super.onDestroy();
    }

    private final class PhotoEngine extends Engine {
        private final SharedPreferences settings = WallpaperPhoto.settings(PhotoWallpaperService.this);
        private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
        private final Runnable reportColors = this::notifyColorsChanged;
        private final SharedPreferences.OnSharedPreferenceChangeListener listener =
                (preferences, key) -> {
                    if (WallpaperPhoto.LIVE_PHOTO.equals(key)) {
                        loadPhoto();
                    }
                    if (WallpaperPhoto.LIVE_COLOR.equals(key)) {
                        main.removeCallbacks(reportColors);
                        main.postDelayed(reportColors, 200);
                    }
                };
        private Bitmap photo;
        private String requestedPhoto;
        private boolean destroyed;

        @Override public void onCreate(SurfaceHolder holder) {
            super.onCreate(holder);
            setOffsetNotificationsEnabled(false);
            settings.registerOnSharedPreferenceChangeListener(listener);
            loadPhoto();
        }

        @Override public WallpaperColors onComputeColors() {
            int color = settings.getInt(WallpaperPhoto.LIVE_COLOR, WallpaperPhoto.DEFAULT_COLOR);
            return new WallpaperColors(Color.valueOf(color), null, null);
        }

        @Override public void onSurfaceChanged(SurfaceHolder holder, int format,
                int width, int height) {
            super.onSurfaceChanged(holder, format, width, height);
            draw();
        }

        @Override public void onVisibilityChanged(boolean visible) {
            if (visible) {
                draw();
            }
        }

        @Override public void onDestroy() {
            destroyed = true;
            main.removeCallbacks(reportColors);
            settings.unregisterOnSharedPreferenceChangeListener(listener);
            if (photo != null) {
                photo.recycle();
                photo = null;
            }
            super.onDestroy();
        }

        private void loadPhoto() {
            String name = settings.getString(WallpaperPhoto.LIVE_PHOTO, null);
            if (Objects.equals(name, requestedPhoto)) {
                return;
            }
            requestedPhoto = name;
            photos.execute(() -> {
                Bitmap loaded = WallpaperPhoto.load(PhotoWallpaperService.this, name, 1);
                main.post(() -> {
                    if (destroyed || !Objects.equals(requestedPhoto, name)) {
                        if (loaded != null) {
                            loaded.recycle();
                        }
                        return;
                    }
                    if (loaded != null) {
                        if (photo != null) {
                            photo.recycle();
                        }
                        photo = loaded;
                        draw();
                    }
                });
            });
        }

        private void draw() {
            SurfaceHolder holder = getSurfaceHolder();
            if (!holder.getSurface().isValid()) {
                return;
            }
            Canvas canvas = null;
            try {
                canvas = holder.lockCanvas();
                if (canvas == null) {
                    return;
                }
                canvas.drawColor(Color.BLACK);
                if (photo != null) {
                    float scale = Math.max((float) canvas.getWidth() / photo.getWidth(),
                            (float) canvas.getHeight() / photo.getHeight());
                    float width = photo.getWidth() * scale;
                    float height = photo.getHeight() * scale;
                    float left = (canvas.getWidth() - width) / 2;
                    float top = (canvas.getHeight() - height) / 2;
                    canvas.drawBitmap(photo, null, new RectF(left, top, left + width, top + height), paint);
                }
            } catch (IllegalArgumentException | IllegalStateException ignored) {
                // The system can remove the surface while switching wallpapers.
            } finally {
                if (canvas != null) {
                    try {
                        holder.unlockCanvasAndPost(canvas);
                    } catch (IllegalArgumentException | IllegalStateException ignored) {
                        // The surface can also disappear after the lock succeeds.
                    }
                }
            }
        }
    }
}
