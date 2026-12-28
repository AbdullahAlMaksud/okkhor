package com.abdullahalmaksud.okkhor;

import android.content.ContentResolver;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.ShapeDrawable;
import android.graphics.drawable.shapes.RoundRectShape;
import android.graphics.ImageDecoder;
import android.os.Build;
import android.net.Uri;
import android.util.AtomicFile;
import android.view.View;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.util.Arrays;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

final class ThemePhoto {
    private static final Executor IO = Executors.newSingleThreadExecutor();
    private static WeakReference<Bitmap> cached = new WeakReference<>(null);

    private static AtomicFile file(Context app) {
        return new AtomicFile(new File(app.getFilesDir(), "theme.img"));
    }

    static CompletableFuture<Bitmap> load(Context context) {
        Context app = context.getApplicationContext();
        return CompletableFuture.supplyAsync(() -> {
            Bitmap bitmap = cached.get();
            if (bitmap != null) return bitmap;
            try (InputStream in = file(app).openRead()) {
                bitmap = BitmapFactory.decodeStream(in);
                cached = new WeakReference<>(bitmap);
                return bitmap;
            } catch (IOException e) {
                return null;
            }
        }, IO);
    }

    // Snapshot the picker stream once so bounds and pixels come from the same file.
    static CompletableFuture<Bitmap> pick(Context context, Uri uri) {
        Context app = context.getApplicationContext();
        return CompletableFuture.supplyAsync(() -> {
            if (!ContentResolver.SCHEME_CONTENT.equals(uri.getScheme())) return null;
            File source = new File(app.getCacheDir(), "theme-import.tmp");
            try {
                try (InputStream in = app.getContentResolver().openInputStream(uri);
                     FileOutputStream out = new FileOutputStream(source)) {
                    if (in == null) return null;
                    byte[] block = new byte[16384];
                    int remaining = 32 * 1024 * 1024;
                    for (int n; (n = in.read(block)) != -1;) {
                        remaining -= n;
                        if (remaining < 0) return null;
                        out.write(block, 0, n);
                    }
                }
                if (Build.VERSION.SDK_INT >= 28) {
                    return ImageDecoder.decodeBitmap(ImageDecoder.createSource(source), (decoder, info, src) -> {
                        int w = info.getSize().getWidth(), h = info.getSize().getHeight();
                        float scale = Math.min(1f, 1280f / Math.max(w, h));
                        decoder.setTargetSize(Math.max(1, Math.round(w * scale)), Math.max(1, Math.round(h * scale)));
                        decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                    });
                }
                // Android 8 fallback for devices without ImageDecoder.
                BitmapFactory.Options options = new BitmapFactory.Options();
                options.inJustDecodeBounds = true;
                BitmapFactory.decodeFile(source.getPath(), options);
                int longest = Math.max(options.outWidth, options.outHeight);
                if (longest <= 0 || longest > 65535) return null;
                options.inJustDecodeBounds = false;
                options.inSampleSize = 1;
                while (longest > 1280 * options.inSampleSize) options.inSampleSize *= 2;
                return BitmapFactory.decodeFile(source.getPath(), options);
            } catch (IOException | RuntimeException e) {
                return null;
            } finally {
                source.delete();
            }
        }, IO);
    }

    static CompletableFuture<Boolean> save(Context context, Bitmap photo) {
        Context app = context.getApplicationContext();
        return CompletableFuture.supplyAsync(() -> {
            AtomicFile target = file(app);
            if (photo == null) {
                target.delete();
                cached.clear();
                return !target.getBaseFile().exists();
            }
            FileOutputStream out = null;
            try {
                out = target.startWrite();
                Bitmap.CompressFormat format = photo.hasAlpha() ? Bitmap.CompressFormat.PNG : Bitmap.CompressFormat.JPEG;
                if (!photo.compress(format, 90, out)) throw new IOException();
                target.finishWrite(out);
                cached = new WeakReference<>(photo);
                return true;
            } catch (IOException e) {
                target.failWrite(out);
                return false;
            }
        }, IO);
    }

    // Center-crop at draw size without creating a second, screen-sized bitmap.
    static void background(View view, Bitmap image, int radius) {
        if (image == null) return;
        float[] corners = new float[8];
        Arrays.fill(corners, radius);
        ShapeDrawable layer = new ShapeDrawable(new RoundRectShape(corners, null, null));
        layer.getPaint().setColor(Color.WHITE);
        layer.getPaint().setFilterBitmap(true);
        layer.setShaderFactory(new ShapeDrawable.ShaderFactory() {
            @Override public Shader resize(int width, int height) {
                float scale = Math.max((float) width / image.getWidth(), (float) height / image.getHeight());
                Matrix matrix = new Matrix();
                matrix.setScale(scale, scale);
                matrix.postTranslate((width - image.getWidth() * scale) / 2,
                        (height - image.getHeight() * scale) / 2);
                BitmapShader shader = new BitmapShader(image, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
                shader.setLocalMatrix(matrix);
                return shader;
            }
        });
        Drawable base = view.getBackground();
        view.setBackground(image.hasAlpha() && base != null ?
                new LayerDrawable(new Drawable[]{base, layer}) : layer);
    }
}
