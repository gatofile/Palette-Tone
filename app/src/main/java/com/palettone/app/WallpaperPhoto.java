package com.palettone.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ColorSpace;
import android.graphics.ImageDecoder;
import android.net.Uri;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.UUID;

final class WallpaperPhoto {
    static final String LIVE_PHOTO = "live_photo";
    static final String LIVE_COLOR = "live_color";
    static final String DRAFT_PHOTO = "draft_photo";
    static final String DRAFT_COLOR = "draft_color";
    static final String ASTRONAUT = "astronaut";
    static final int DEFAULT_COLOR = 0xff4b72cb;

    private WallpaperPhoto() {}

    static SharedPreferences settings(Context context) {
        return context.getSharedPreferences("palette", Context.MODE_PRIVATE);
    }

    static synchronized void importPhoto(Context context, Uri uri) throws IOException {
        ImageDecoder.Source source = ImageDecoder.createSource(context.getContentResolver(), uri);
        Bitmap bitmap = ImageDecoder.decodeBitmap(source, (decoder, info, ignored) -> {
            int width = info.getSize().getWidth();
            int height = info.getSize().getHeight();
            double scale = Math.min(1.0, 3200.0 / Math.max(width, height));
            decoder.setTargetSize(Math.max(1, (int) Math.round(width * scale)),
                    Math.max(1, (int) Math.round(height * scale)));
            decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
            decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB));
        });

        String name = "photo-" + UUID.randomUUID() + ".webp";
        File file = new File(context.getFilesDir(), name);
        try {
            try (FileOutputStream stream = new FileOutputStream(file)) {
                if (!bitmap.compress(Bitmap.CompressFormat.WEBP_LOSSLESS, 75, stream)) {
                    throw new IOException("Image encoding failed");
                }
            }
            if (!settings(context).edit().putString(DRAFT_PHOTO, name).commit()) {
                throw new IOException("Image could not be saved");
            }
        } catch (IOException | RuntimeException error) {
            file.delete();
            throw error;
        } finally {
            bitmap.recycle();
        }
        prunePhotos(context);
    }

    static Bitmap load(Context context, String name, int sampleSize) {
        if (name == null) {
            return null;
        }
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sampleSize;
        if (ASTRONAUT.equals(name)) {
            return BitmapFactory.decodeResource(context.getResources(), R.drawable.astronaut, options);
        }
        return BitmapFactory.decodeFile(new File(context.getFilesDir(), name).getPath(), options);
    }

    static synchronized boolean publish(Context context, int color) {
        SharedPreferences settings = settings(context);
        String photo = settings.getString(DRAFT_PHOTO, ASTRONAUT);
        if (!ASTRONAUT.equals(photo) && !new File(context.getFilesDir(), photo).isFile()) {
            return false;
        }
        boolean saved = settings.edit().putString(LIVE_PHOTO, photo)
                .putInt(LIVE_COLOR, color).putInt(DRAFT_COLOR, color).commit();
        if (saved) {
            prunePhotos(context);
        }
        return saved;
    }

    private static void prunePhotos(Context context) {
        SharedPreferences settings = settings(context);
        String draft = settings.getString(DRAFT_PHOTO, null);
        String live = settings.getString(LIVE_PHOTO, null);
        File[] photos = context.getFilesDir().listFiles((dir, name) ->
                name.startsWith("photo-") && name.endsWith(".webp")
                && !name.equals(draft) && !name.equals(live));
        if (photos != null) {
            for (File photo : photos) {
                photo.delete();
            }
        }
    }
}
