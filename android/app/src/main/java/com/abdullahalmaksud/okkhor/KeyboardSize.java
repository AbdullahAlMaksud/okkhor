package com.abdullahalmaksud.okkhor;

final class KeyboardSize {
    static final int PORTRAIT_MAX = 84, LANDSCAPE_MAX = 60;

    // Reserve space for the editor and navigation on short screens.
    static int height(int requested, int screen, int extra, int rows, boolean landscape) {
        int editor = Math.max(landscape ? 72 : 122, screen / 5);
        int room = screen - editor - extra - 8;
        return Math.min(requested, Math.max(26, room / rows));
    }
}
