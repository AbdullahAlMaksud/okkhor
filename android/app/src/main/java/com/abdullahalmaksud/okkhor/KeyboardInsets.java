package com.abdullahalmaksud.okkhor;

import android.graphics.Point;
import android.os.Build;
import android.view.View;
import android.view.WindowInsets;

// Shared by the letter rows, numbers, symbols, emoji and tools. Never use the
// IME inset here: that describes our own window to the app receiving text.
final class KeyboardInsets {
    private final Ui ui;
    private final View root;
    private final int margin;
    private final int[] location = new int[2];
    private final Point display = new Point();
    private int left, right, bottom, gestures, extra;
    private boolean sideNavigation;
    private final Runnable update = this::apply;

    KeyboardInsets(View root, Ui ui) {
        this.root = root;
        this.ui = ui;
        margin = ui.dp(3);
        root.setPadding(margin, 0, margin, margin);
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            WindowInsets raw = view.getRootWindowInsets();
            read(raw != null ? raw : insets);
            scheduleUpdate();
            return insets;
        });
        root.addOnLayoutChangeListener((v, l, t, r, b, oldL, oldT, oldR, oldB) -> {
            if (l != oldL || t != oldT || r != oldR || b != oldB) scheduleUpdate();
        });
    }

    void refresh() {
        extra = ui.dp(ui.prefs.getInt("bottomGap", 0));
        root.requestApplyInsets();
        scheduleUpdate();
    }

    // Changing padding inside onLayout can leave a wrap-content IME measured
    // at its old height and clip the bottom keys. Run once after traversal.
    private void scheduleUpdate() {
        root.removeCallbacks(update);
        root.post(update);
    }

    @SuppressWarnings("deprecation")
    private void read(WindowInsets insets) {
        if (Build.VERSION.SDK_INT >= 30) {
            var nav = insets.getInsetsIgnoringVisibility(WindowInsets.Type.navigationBars());
            var cutout = insets.getInsetsIgnoringVisibility(WindowInsets.Type.displayCutout());
            sideNavigation = nav.left > 0 || nav.right > 0;
            left = Math.max(nav.left, cutout.left);
            right = Math.max(nav.right, cutout.right);
            bottom = Math.max(nav.bottom, cutout.bottom);
            gestures = insets.getInsets(WindowInsets.Type.mandatorySystemGestures()).bottom;
        } else {
            left = insets.getSystemWindowInsetLeft();
            right = insets.getSystemWindowInsetRight();
            bottom = Math.max(insets.getSystemWindowInsetBottom(), insets.getStableInsetBottom());
            sideNavigation = left > 0 || right > 0;
            if (Build.VERSION.SDK_INT >= 29) gestures = insets.getMandatorySystemGestureInsets().bottom;
        }
    }

    @SuppressWarnings("deprecation")
    private void apply() {
        if (!root.isAttachedToWindow() || root.getWidth() == 0 || root.getHeight() == 0) return;
        // Parent decor can consume all insets, even on devices drawing a gesture
        // handle over the IME. Compare physical coordinates on the same display.
        root.getDisplay().getRealSize(display);
        root.getLocationOnScreen(location);
        int l = margin + KeyboardSpacing.remaining(left, location[0]);
        int r = margin + KeyboardSpacing.remaining(right, display.x - location[0] - root.getWidth());
        int reserved = display.y - location[1] - root.getHeight();
        int minimum = Build.VERSION.SDK_INT >= 29 && !sideNavigation ? ui.dp(24) : 0;
        int b = margin + KeyboardSpacing.bottom(bottom, gestures, minimum, reserved, extra);
        if (l != root.getPaddingLeft() || r != root.getPaddingRight() || b != root.getPaddingBottom())
            root.setPadding(l, 0, r, b);
    }
}
