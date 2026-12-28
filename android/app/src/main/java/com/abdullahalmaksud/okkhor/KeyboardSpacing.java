package com.abdullahalmaksud.okkhor;

// Values are in pixels. The IME may already be inside the safe area on any edge.
final class KeyboardSpacing {
    static int remaining(int required, int reserved) {
        return Math.max(0, required - Math.max(0, reserved));
    }

    static int bottom(int navigation, int gestures, int minimum, int reserved, int extra) {
        return remaining(Math.max(Math.max(navigation, gestures), minimum), reserved) + extra;
    }
}
