package com.abdullahalmaksud.okkhor;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.util.StateSet;
import android.widget.ImageView;
import android.widget.TextView;

/** Only the painted surface and label move. The touch target stays in place. */
final class KeyFace extends Drawable {
    private static final int[] PRESSED = {android.R.attr.state_pressed};
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int color, downColor, edgeColor, radius, depth;
    private final Path edge;
    private boolean pressed;
    private int alpha = 255;

    KeyFace(int color, int radius, int opacity, int depth) {
        this.color = Color.argb(Math.round(255 * opacity / 100f), Color.red(color),
                Color.green(color), Color.blue(color));
        this.radius = radius;
        this.depth = depth;
        edge = depth > 0 ? new Path() : null;
        edgeColor = opacity == 100 ? 0x48000000 : 0x98000000;
        // Flat keys need a stronger change on dark palettes.
        float shade = Color.luminance(color) < .2 ? .50f : .79f;
        downColor = depth > 0 ? this.color : Color.argb(Color.alpha(this.color),
                Math.round(Color.red(color) * shade), Math.round(Color.green(color) * shade),
                Math.round(Color.blue(color) * shade));
    }

    @Override public boolean isStateful() { return true; }

    @Override protected boolean onStateChange(int[] state) {
        boolean down = StateSet.stateSetMatches(PRESSED, state);
        if (pressed == down) return false;
        pressed = down;
        invalidateSelf();
        return true;
    }

    @Override protected void onBoundsChange(Rect r) {
        if (edge == null) return;
        // Draw only the exposed bottom lip, keeping translucent photo keys clear.
        edge.rewind();
        edge.setFillType(Path.FillType.EVEN_ODD);
        edge.addRoundRect(r.left, r.top, r.right, r.bottom, radius, radius, Path.Direction.CW);
        edge.addRoundRect(r.left, r.top, r.right, r.bottom - depth, radius, radius, Path.Direction.CW);
    }

    private void tint(int argb) {
        paint.setColor(argb);
        if (alpha != 255) paint.setAlpha(Color.alpha(argb) * alpha / 255);
    }

    @Override public void draw(Canvas canvas) {
        Rect r = getBounds();
        if (!pressed && edge != null) {
            tint(edgeColor);
            canvas.drawPath(edge, paint);
        }
        tint(pressed ? downColor : color);
        int dy = pressed ? depth : 0;
        canvas.drawRoundRect(r.left, r.top + dy, r.right, r.bottom - depth + dy, radius, radius, paint);
    }

    @Override public void setAlpha(int value) { alpha = value; invalidateSelf(); }
    @Override public int getAlpha() { return alpha; }
    @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); invalidateSelf(); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }

    static void centerLabel(Canvas canvas, Drawable background) {
        if (background instanceof KeyFace face && face.depth > 0)
            canvas.translate(0, face.pressed ? face.depth * .5f : face.depth * -.5f);
    }

    // The keyboard builds its keys in Java, without XML inflation.
    @android.annotation.SuppressLint({"ViewConstructor", "AppCompatCustomView"})
    static final class Letter extends TextView {
        Letter(Context context) { super(context); }
        @Override protected void onDraw(Canvas canvas) {
            int save = canvas.save();
            centerLabel(canvas, getBackground());
            super.onDraw(canvas);
            canvas.restoreToCount(save);
        }
    }

    @android.annotation.SuppressLint({"ViewConstructor", "AppCompatCustomView"})
    static final class Icon extends ImageView {
        Icon(Context context) { super(context); }
        @Override protected void onDraw(Canvas canvas) {
            int save = canvas.save();
            centerLabel(canvas, getBackground());
            super.onDraw(canvas);
            canvas.restoreToCount(save);
        }
    }
}
