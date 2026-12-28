package com.abdullahalmaksud.okkhor;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.FileNotFoundException;
import java.io.IOException;

// Only the built-in stickers are addressable. No filesystem access.
public final class StickerProvider extends ContentProvider {
    static final String[] TEXT = {"দারুণ!", "ধন্যবাদ", "হা হা!", "ঠিক আছে", "চমৎকার", "আসছি",
            "শুভ সকাল", "শুভ রাত", "ভালোবাসি", "কী খবর?", "অসাধারণ", "বাংলা"};
    private static final String[] FACES = {"🌟", "🌸", "😂", "👍", "👏", "🏃", "🌞", "🌙", "❤️", "👋", "🎉", "🇧🇩"};
    private static final int[] COLORS = {0xff00695c, 0xff9b3062, 0xff524397, 0xffa94714};

    static Uri uri(int index) {
        return Uri.parse("content://com.abdullahalmaksud.okkhor.stickers/" + index + ".png");
    }

    private static int index(Uri uri) {
        for (int i = 0; i < TEXT.length; i++) if (uri(i).equals(uri)) return i;
        return -1;
    }

    static Bitmap draw(int i, int size) {
        Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        canvas.scale(size / 384f, size / 384f);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.WHITE);
        canvas.drawCircle(192, 158, 141, p);
        canvas.drawRoundRect(1, 218, 383, 355, 64, 64, p);
        p.setColor(COLORS[i % COLORS.length]);
        canvas.drawCircle(192, 158, 131, p);
        canvas.drawRoundRect(11, 228, 373, 345, 57, 57, p);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(161);
        canvas.drawText(FACES[i], 192, 202, p);
        p.setColor(Color.WHITE);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextSize(62);
        if (p.measureText(TEXT[i]) > 314) p.setTextSize(62 * 314 / p.measureText(TEXT[i]));
        canvas.drawText(TEXT[i], 192, 302, p);
        return bmp;
    }

    @Override public boolean onCreate() { return true; }
    @Override public String getType(Uri uri) { return index(uri) < 0 ? null : "image/png"; }

    @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        int i = index(uri);
        if (i < 0 || !"r".equals(mode)) throw new FileNotFoundException();
        return openPipeHelper(uri, "image/png", null, i, (fd, id, mime, opts, n) -> {
            try (var stream = new ParcelFileDescriptor.AutoCloseOutputStream(fd)) {
                draw(n, 384).compress(Bitmap.CompressFormat.PNG, 100, stream);
            } catch (IOException ignored) {
                // The receiving editor closed the pipe.
            }
        });
    }

    @Override public Cursor query(Uri uri, String[] projection, String selection, String[] args, String sort) {
        if (index(uri) < 0) return null;
        String[] columns = projection == null ? new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE} : projection;
        MatrixCursor cursor = new MatrixCursor(columns);
        var row = cursor.newRow();
        for (String column : columns) row.add(OpenableColumns.DISPLAY_NAME.equals(column) ? uri.getLastPathSegment() : null);
        return cursor;
    }

    @Override public Uri insert(Uri uri, ContentValues values) { throw new UnsupportedOperationException(); }
    @Override public int update(Uri uri, ContentValues v, String s, String[] a) { throw new UnsupportedOperationException(); }
    @Override public int delete(Uri uri, String where, String[] args) { throw new UnsupportedOperationException(); }
}
