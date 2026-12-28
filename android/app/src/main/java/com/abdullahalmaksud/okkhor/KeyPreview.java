package com.abdullahalmaksud.okkhor;

import android.graphics.Color;
import android.util.TypedValue;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

// One non-interactive overlay per input view. It never owns the touch stream.
final class KeyPreview implements View.OnTouchListener {
    private final Ui ui;
    private final int[] origin = new int[2];
    private final int[] point = new int[2];
    private final Runnable hide = this::dismiss;
    private TextView bubble;
    private ViewGroup host;
    private View pressed;

    KeyPreview(Ui ui) { this.ui = ui; }

    private void show(TextView key) {
        if (!(key.getRootView() instanceof ViewGroup decor)) return;
        if (host != null && host != decor) dismiss();
        if (bubble == null) {
            bubble = ui.text("", 30, Color.WHITE, true);
            bubble.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 30);
            bubble.setBackground(ui.rounded(ui.t.accent, 13));
            bubble.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            bubble.setElevation(ui.dp(5));
        }
        bubble.removeCallbacks(hide);
        pressed = key;
        bubble.setText(key.getText());
        key.getLocationInWindow(point);
        decor.getLocationInWindow(origin);
        int width = Math.max(ui.dp(48), Math.min(ui.dp(70), key.getWidth() + ui.dp(12)));
        int height = ui.dp(56);
        int x = point[0] - origin[0] + (key.getWidth() - width) / 2;
        x = Math.max(ui.dp(3), Math.min(x, decor.getWidth() - width - ui.dp(3)));
        int y = Math.max(0, point[1] - origin[1] - height - ui.dp(3));
        bubble.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        bubble.layout(x, y, x + width, y + height);
        if (host == null) {
            host = decor;
            host.getOverlay().add(bubble);
        }
        bubble.invalidate();
    }

    // Click handling stays with the TextView because we return false.
    @android.annotation.SuppressLint("ClickableViewAccessibility")
    @Override public boolean onTouch(View key, MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN -> show((TextView) key);
            case MotionEvent.ACTION_UP -> {
                if (pressed == key) bubble.postDelayed(hide, 90);
            }
            case MotionEvent.ACTION_CANCEL -> {
                if (pressed == key) dismiss();
            }
        }
        return false;
    }

    void dismiss() {
        if (host == null) return;
        bubble.removeCallbacks(hide);
        host.getOverlay().remove(bubble);
        bubble.setText("");
        host = null;
        pressed = null;
    }
}
