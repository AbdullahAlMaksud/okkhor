package com.abdullahalmaksud.okkhor;

import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/** A fixed spacebar face with a sliding strip of the enabled layout names. */
@android.annotation.SuppressLint("ViewConstructor")
final class SpaceKey extends View {
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final String current, previous, next;
    private final Drawable left, right;
    private final int padding, arrow, textSize;
    private float position, drawnPosition, baseline;
    private ValueAnimator settling;

    SpaceKey(Ui ui, Layouts layouts, int layout, boolean swipe) {
        super(ui.context);
        current = ui.layoutNames[layout];
        previous = ui.layoutNames[layouts.step(layout, false)];
        next = ui.layoutNames[layouts.step(layout, true)];
        setContentDescription(ui.str(R.string.space) + " · " + current);
        padding = ui.dp(3);
        arrow = swipe ? ui.dp(13) : 0;
        left = swipe ? ui.glyph(R.drawable.ic_prev, 13, ui.t.ink) : null;
        right = swipe ? ui.glyph(R.drawable.ic_next, 13, ui.t.ink) : null;
        text.setColor(ui.t.ink);
        text.setTextAlign(Paint.Align.CENTER);
        textSize = ui.dp(15);
    }

    @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        if (left != null) {
            int y = (h - arrow) / 2;
            left.setBounds(padding, y, padding + arrow, y + arrow);
            right.setBounds(w - padding - arrow, y, w - padding, y + arrow);
        }
        text.setTextSize(textSize);
        float widest = text.measureText(current);
        if (left != null) widest = Math.max(widest, Math.max(text.measureText(previous), text.measureText(next)));
        float available = Math.max(1, w - 2 * (padding + arrow));
        if (widest > available) text.setTextSize(textSize * available / widest);
        baseline = (h - text.ascent() - text.descent()) * .5f;
    }

    @Override protected void onDraw(Canvas canvas) {
        drawnPosition = position;
        int save = canvas.save();
        KeyFace.centerLabel(canvas, getBackground());
        int inset = padding + arrow;
        if (left != null) {
            left.draw(canvas);
            right.draw(canvas);
        }
        canvas.clipRect(inset, 0, getWidth() - inset, getHeight());
        float width = getWidth() - inset * 2;
        float center = getWidth() * .5f + position * width;
        canvas.drawText(current, center, baseline, text);
        if (position > 0) canvas.drawText(next, center - width, baseline, text);
        if (position < 0) canvas.drawText(previous, center + width, baseline, text);
        canvas.restoreToCount(save);
    }

    void drag(float fraction) {
        if (settling != null) {
            settling.cancel();
            settling = null;
        }
        position = Math.max(-1f, Math.min(1f, fraction));
        invalidate();
    }

    void settle(float from) {
        if (!ValueAnimator.areAnimatorsEnabled() || Math.abs(from) < .01f) {
            drag(0);
            return;
        }
        drag(from);
        settling = ValueAnimator.ofFloat(position, 0f);
        settling.setDuration(145);
        settling.setInterpolator(new DecelerateInterpolator());
        settling.addUpdateListener(a -> {
            position = (float) a.getAnimatedValue();
            invalidate();
        });
        settling.start();
    }

    // A very fast flick may finish before a MOVE event has been drawn.
    float remaining(boolean right) {
        return right ? Math.max(0, drawnPosition) - 1f : Math.min(0, drawnPosition) + 1f;
    }

    void cancelDrag() { settle(drawnPosition); }

    @Override protected void onDetachedFromWindow() {
        drag(0);
        super.onDetachedFromWindow();
    }
}
