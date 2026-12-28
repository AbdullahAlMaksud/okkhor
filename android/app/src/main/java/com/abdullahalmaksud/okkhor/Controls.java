package com.abdullahalmaksud.okkhor;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.StateListDrawable;
import android.widget.SeekBar;
import android.widget.Switch;

// Keep Android's touch, keyboard and accessibility implementations.
final class Controls {
    private static int rail(Ui ui) {
        int a = ui.t.base, b = ui.t.ink;
        return Color.rgb((3 * Color.red(a) + Color.red(b)) / 4,
                (3 * Color.green(a) + Color.green(b)) / 4,
                (3 * Color.blue(a) + Color.blue(b)) / 4);
    }

    static void style(Switch view, Ui ui) {
        int size = ui.dp(24);
        GradientDrawable on = ui.rounded(ui.t.accent, 12);
        GradientDrawable off = ui.rounded(rail(ui), 12);
        on.setSize(ui.dp(44), size);
        off.setSize(ui.dp(44), size);
        StateListDrawable track = new StateListDrawable();
        track.addState(new int[]{android.R.attr.state_checked}, on);
        track.addState(new int[0], off);
        GradientDrawable knob = ui.rounded(Color.WHITE, 10);
        knob.setSize(ui.dp(18), ui.dp(18));
        LayerDrawable thumb = new LayerDrawable(new GradientDrawable[]{knob});
        int pad = ui.dp(3);
        thumb.setLayerInset(0, pad, pad, pad, pad);
        view.setShowText(false);
        view.setSplitTrack(false);
        view.setSwitchMinWidth(ui.dp(46));
        view.setThumbTintList(null);
        view.setTrackTintList(null);
        view.setThumbDrawable(thumb);
        view.setTrackDrawable(track);
    }

    // Created only in Java, with the current theme and the type of track.
    @android.annotation.SuppressLint("ViewConstructor")
    static final class Slider extends SeekBar {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Ui ui;
        private final boolean hue;
        private final int inactive;
        private final float[] hsv = {0, .84f, .72f};
        private Shader spectrum;

        Slider(Ui ui, boolean hue) {
            super(ui.context);
            this.ui = ui;
            this.hue = hue;
            inactive = rail(ui);
            setLayoutDirection(LAYOUT_DIRECTION_LTR);
            setPadding(ui.dp(13), 0, ui.dp(13), 0);
            setThumb(null);
            setBackground(null);
        }

        @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
            super.onSizeChanged(w, h, oldW, oldH);
            if (hue) spectrum = new LinearGradient(getPaddingLeft(), 0, w - getPaddingRight(), 0,
                    new int[]{0xffe94545, 0xffe5c700, 0xff29bb51, 0xff00bfc3, 0xff4656e7, 0xffbc3de0, 0xffe94545},
                    null, Shader.TileMode.CLAMP);
        }

        @Override protected void onDraw(Canvas canvas) {
            float start = getPaddingLeft(), end = getWidth() - getPaddingRight();
            float x = start + (end - start) * (getProgress() - getMin()) / Math.max(1, getMax() - getMin());
            float y = getHeight() * .5f;
            float r = ui.dp(3);
            paint.setColor(inactive);
            paint.setShader(spectrum);
            canvas.drawRoundRect(start, y-r, end, y+r, r, r, paint);
            paint.setShader(null);
            paint.setColor(ui.t.accent);
            if (!hue) canvas.drawRoundRect(start, y-r, x, y+r, r, r, paint);
            else {
                hsv[0] = getProgress();
                paint.setColor(Color.HSVToColor(hsv));
            }
            canvas.drawCircle(x, y, ui.dp(isPressed() || isFocused() ? 13 : 10), paint);
            paint.setColor(Color.WHITE);
            canvas.drawCircle(x, y, ui.dp(6), paint);
        }
    }
}
